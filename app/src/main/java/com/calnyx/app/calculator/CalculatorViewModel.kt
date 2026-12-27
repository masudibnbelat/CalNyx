package com.calnyx.app.calculator

import java.util.Locale

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.calnyx.app.core.CalNyxApp
import com.calnyx.app.data.CalNyxRepository
import com.calnyx.app.data.HistoryEntity
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.objecthunter.exp4j.ExpressionBuilder
import net.objecthunter.exp4j.function.Function as Exp4jFunction

// ANS version, based on OPERATORFIX (2026-11-06). The "Ans" key is
// now a real scientific-calculator Answer:
//  - the display shows the literal token "Ans" (not the number);
//  - it evaluates to the exact value of the last "=" result,
//    stored as a Double (full precision, NOT the rounded display
//    string — formatResult trims to 8 decimals);
//  - "Ans+5", "Ans*2" etc. all calculate; implicit multiplication
//    is made explicit on insert (2Ans -> 2xAns) so it can never
//    silently become 242. Starts at 0, like a real calculator.
class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    // Lazy: only "=" saving a history entry needs the database,
    // so opening a calculator never touches it.
    private val repository: CalNyxRepository by lazy {
        val db = (application as CalNyxApp).database
        CalNyxRepository(db.worksheetDao(), db.historyDao())
    }

    // Which calculator is using this instance — history entries are
    // saved under this type ("normal", "scientific", ...).
    var calculatorType: String = "normal"

    private val _expression = MutableStateFlow("")
    val expression: StateFlow<String> = _expression.asStateFlow()

    // Editing caret inside the expression (a raw character index,
    // 0..expression.length). The user taps the expression on screen
    // to move it; typing inserts AT the caret and ⌫ deletes BEFORE
    // it, so a mistyped digit in the middle (30001+20000 — the "1"
    // is wrong) can be fixed in place instead of retyping all.
    private val _cursorPosition = MutableStateFlow(0)
    val cursorPosition: StateFlow<Int> = _cursorPosition.asStateFlow()

    private val _result = MutableStateFlow("0")
    val result: StateFlow<String> = _result.asStateFlow()

    // Set when "=" completes a calculation: the expression is cleared
    // from the display and only this answer shows, big.
    private val _finalResult = MutableStateFlow<String?>(null)
    val finalResult: StateFlow<String?> = _finalResult.asStateFlow()

    // Degree is the DEFAULT angle mode (chosen by the user); the
    // Scientific screen's ANGLE key can still switch to radians.
    private val _isDegrees = MutableStateFlow(true)
    val isDegrees: StateFlow<Boolean> = _isDegrees.asStateFlow()

    private var lastSavedKey: String? = null

    // ANS — the exact value of the last "=" result, full Double
    // precision. The display shows the literal token "Ans";
    // evaluate() hands it to exp4j as a variable. Only "=" may
    // change it, never the live preview. Starts at 0.
    private var ansValue: Double = 0.0

    // The raw Double of the last evaluate() call. calculate()
    // copies it into ansValue.
    private var lastRawResult: Double? = null

    // NTH ROOT (2026-11-08): the root degree the user picks on the
    // Normal screen (default 3 = cubic root). 2..99, saved in
    // SharedPreferences so the picked degree survives reopen.
    // exp4j function: nthroot(3,27) = 3, nthroot(4,16) = 2.
    // Odd root of a negative number is negative (-27 -> -3);
    // an even root of a negative number is not real -> NaN.
    private val rootPrefs =
            application.getSharedPreferences("calnyx_root", Context.MODE_PRIVATE)
    private val _rootDegree =
            MutableStateFlow(rootPrefs.getInt("root_degree", 3).coerceIn(2, 99))
    val rootDegree: StateFlow<Int> = _rootDegree.asStateFlow()

    fun setRootDegree(n: Int) {
        val clamped = n.coerceIn(2, 99)
        _rootDegree.value = clamped
        rootPrefs.edit().putInt("root_degree", clamped).apply()
    }

    // Edit the degree of ONE nthroot( already in the expression
    // (tap the small degree, e.g. the 3 in 3-root, on the Normal
    // screen). Only that occurrence changes; the root key's degree
    // follows it so the key and the expression agree.
    fun replaceRootDegreeAt(start: Int, degree: Int) {
        val current = _expression.value
        if (start < 0 || !current.startsWith("nthroot(", start)) return
        val comma = current.indexOf(',', start)
        if (comma < 0) return
        val clamped = degree.coerceIn(2, 99)
        val oldDegreeLength = comma - (start + 8)
        _finalResult.value = null
        _expression.value =
                current.substring(0, start + 8) + clamped + current.substring(comma)
        val cursor = _cursorPosition.value
        _cursorPosition.value =
                if (cursor > comma) cursor + (clamped.toString().length - oldDegreeLength)
                else cursor.coerceIn(0, _expression.value.length)
        setRootDegree(clamped)
        updatePreview()
    }

    private val nthRootFunction =
            object : Exp4jFunction("nthroot", 2) {
                override fun apply(vararg args: Double): Double {
                    val n = args[0]
                    val x = args[1]
                    if (n == 0.0) return Double.NaN
                    if (x < 0.0) {
                        return if (n % 2.0 == 1.0) -((-x).pow(1.0 / n)) else Double.NaN
                    }
                    return x.pow(1.0 / n)
                }
            }

    // Two-argument functions exp4j does not ship with: gcd(12,18), lcm(4,6)
    private val gcdFunction =
            object : Exp4jFunction("gcd", 2) {
                override fun apply(vararg args: Double): Double {
                    val a = abs(args[0].roundToLong())
                    val b = abs(args[1].roundToLong())
                    return gcdLong(a, b).toDouble()
                }
            }

    private val lcmFunction =
            object : Exp4jFunction("lcm", 2) {
                override fun apply(vararg args: Double): Double {
                    val a = abs(args[0].roundToLong())
                    val b = abs(args[1].roundToLong())
                    if (a == 0L || b == 0L) return 0.0
                    return (a / gcdLong(a, b) * b).toDouble()
                }
            }

    // Degree trig as real functions (2026-12-21 audit): the old
    // text rewrite asin( -> ((180/pi)*asin( opened a bracket that
    // only closed at the very end, so asin(1)+5 multiplied the
    // +5 by 180/pi too. tand(90) is undefined, not 1.6e16.
    private val sindFunction = object : Exp4jFunction("sind", 1) {
        override fun apply(vararg a: Double) = kotlin.math.sin(Math.toRadians(a[0]))
    }
    private val cosdFunction = object : Exp4jFunction("cosd", 1) {
        override fun apply(vararg a: Double) = kotlin.math.cos(Math.toRadians(a[0]))
    }
    private val tandFunction = object : Exp4jFunction("tand", 1) {
        override fun apply(vararg a: Double): Double {
            val norm = ((a[0] % 180.0) + 180.0) % 180.0
            return if (norm == 90.0) Double.NaN
            else kotlin.math.tan(Math.toRadians(a[0]))
        }
    }
    private val asindFunction = object : Exp4jFunction("asind", 1) {
        override fun apply(vararg a: Double) = Math.toDegrees(kotlin.math.asin(a[0]))
    }
    private val acosdFunction = object : Exp4jFunction("acosd", 1) {
        override fun apply(vararg a: Double) = Math.toDegrees(kotlin.math.acos(a[0]))
    }
    private val atandFunction = object : Exp4jFunction("atand", 1) {
        override fun apply(vararg a: Double) = Math.toDegrees(kotlin.math.atan(a[0]))
    }

    fun setCursorPosition(position: Int) {
        _cursorPosition.value = position.coerceIn(0, _expression.value.length)
    }

    // Insert text at the caret and move the caret past it.
    private fun insertAtCursor(text: String) {
        val current = _expression.value
        val pos = _cursorPosition.value.coerceIn(0, current.length)
        _expression.value = current.substring(0, pos) + text + current.substring(pos)
        _cursorPosition.value = pos + text.length
    }

    // Insert a binary operator (+ - * / ^) so that the result
    // can always be calculated: never two binary operators in a
    // row, except one unary minus after a binary operator.
    // Examples: 5 ×, ÷ -> 5/ ; 5 +, + -> 5+ ; 5 ×, − -> 5*- ;
    // 5*-, ÷ -> 5/ ; empty or (, then ×/÷/+ -> ignored, but
    // − is allowed (negative number: -5, (-5).
    private fun insertOperator(op: String) {
        val current = _expression.value
        val pos = _cursorPosition.value.coerceIn(0, current.length)
        val before = current.substring(0, pos)
        val after = current.substring(pos)
        val binaryOps = "+-*/^"

        // Caret in the middle, just before an operator, after a
        // number: replace THAT operator (5[|]+3, × -> 5×3).
        if (before.isNotEmpty() &&
                        before.last() !in binaryOps &&
                        before.last() != '(' &&
                        after.isNotEmpty() &&
                        after.first() in binaryOps
        ) {
            _expression.value = before + op + after.drop(1)
            _cursorPosition.value = pos + 1
            return
        }

        // Tail is "operator + minus sign", e.g. "5*-":
        // minus again -> ignore; any other operator replaces
        // both (5*-, ÷ -> 5/).
        if (before.length >= 2 &&
                        before.last() == '-' &&
                        before[before.length - 2] in binaryOps
        ) {
            if (op == "-") return
            _expression.value = before.dropLast(2) + op + after
            _cursorPosition.value = pos - 1
            return
        }

        // Tail is a single binary operator, e.g. "5*":
        if (before.isNotEmpty() && before.last() in binaryOps) {
            // Minus after an operator is a sign, not a second
            // operator: 5* -> 5*- (so 5*-3 can be typed).
            if (op == "-" && before.last() != '-') {
                insertAtCursor("-")
                return
            }
            // Any other case: replace the operator (5* -> 5/,
            // and 5- then - does NOT become 5--).
            if (op != "-") {
                _expression.value = before.dropLast(1) + op + after
                _cursorPosition.value = pos
            }
            return
        }

        // No left operand yet: only minus may start a number.
        if (before.isEmpty() || before.last() == '(') {
            if (op == "-") insertAtCursor("-")
            return
        }

        // Normal case: number, ')', '%', '!' etc. before it.
        insertAtCursor(op)
    }

    // Replace the whole expression and park the caret (default: end).
    private fun setExpression(text: String, cursor: Int = text.length) {
        _expression.value = text
        _cursorPosition.value = cursor.coerceIn(0, text.length)
    }

    // Delete the raw range [start, end) — used when a selection on
    // screen is cut, or replaced by the next key the user types.
    fun deleteRange(start: Int, end: Int) {
        val current = _expression.value
        val s = start.coerceIn(0, current.length)
        val e = end.coerceIn(s, current.length)
        if (s == e) return
        _finalResult.value = null
        _expression.value = current.removeRange(s, e)
        _cursorPosition.value = s
        updatePreview()
    }

    // Paste clipboard text at the caret. Anything calculator-shaped
    // survives (digits, operators, known functions); everything else
    // is dropped, so pasting "10,000−10%" from the display — or a
    // calculation copied from another app — lands clean.
    fun pasteText(text: String) {
        val clean = sanitizePaste(text)
        if (clean.isEmpty()) return
        if (_finalResult.value != null) {
            setExpression("")
            _finalResult.value = null
        }
        insertAtCursor(clean)
        updatePreview()
    }

    private fun sanitizePaste(text: String): String {
        // Commas: keep the separator inside gcd/lcm/nthroot,
        // read a decimal comma (3,9) as a dot, drop the rest
        // (thousands separators). The old blanket removal turned
        // gcd(12,18) into gcd(1218) and 3,9 into 39.
        var commaFixed = text
        commaFixed = Regex("(gcd|lcm|nthroot)\\(([^)]*)\\)").replace(commaFixed) {
            it.groupValues[1] + "(" + it.groupValues[2].replace(",", "\u0001") + ")"
        }
        commaFixed = Regex("(\\d),(\\d)").replace(commaFixed) {
            it.groupValues[1] + "." + it.groupValues[2]
        }
        val mapped =
                commaFixed.replace("×", "*")
                        .replace("÷", "/")
                        .replace("−", "-")
                        .replace("√", "sqrt(")
                        .replace("π", "pi")
                        .replace(",", "")
                        .replace("\u0001", ",")
                        .replace(" ", "")
                        .replace("\n", "")
        val knownWords =
                setOf(
                        "sqrt",
                        "log10",
                        "asin",
                        "acos",
                        "atan",
                        "sinh",
                        "cosh",
                        "tanh",
                        "log2",
                        "cbrt",
                        "nthroot",
                        "floor",
                        "ceil",
                        "gcd",
                        "lcm",
                        "sin",
                        "cos",
                        "tan",
                        "log",
                        "exp",
                        "abs",
                        "mod",
                        "pi"
                )
        val sb = StringBuilder()
        var i = 0
        while (i < mapped.length) {
            val c = mapped[i]
            when {
                c.isLetter() -> {
                    var j = i
                    while (j < mapped.length && (mapped[j].isLetter() || mapped[j].isDigit())) j++
                    val word = mapped.substring(i, j)
                    when {
                        word == "Ans" -> sb.append("Ans")
                        word == "ln" -> sb.append("log(")
                        word in knownWords -> {
                            sb.append(word)
                            if (word != "pi" && word != "mod") {
                                // Functions take their "(" along; if
                                // the pasted text already has it, it is
                                // consumed instead of doubled.
                                if (j < mapped.length && mapped[j] == '(') j++
                                sb.append('(')
                            }
                        }
                        else -> {
                            // Unknown word — dropped
                        }
                    }
                    i = j
                }
                c in "0123456789.+-*/%()^!," -> {
                    sb.append(c)
                    i++
                }
                else -> i++
            }
        }
        return sb.toString()
    }

    fun onButtonClick(label: String) {
        if (label == "Ans") {
            insertAnswer()
            return
        }

        // Behaviour right after a completed "=" calculation
        val final = _finalResult.value
        if (final != null && label != "=") {
            val startsFresh =
                    (label.length == 1 && (label[0].isDigit() || label == ".")) ||
                            label in
                                    listOf(
                                            "()",
                                            "sin",
                                            "cos",
                                            "tan",
                                            "asin",
                                            "acos",
                                            "atan",
                                            "sinh",
                                            "cosh",
                                            "tanh",
                                            "ln",
                                            "log",
                                            "exp",
                                            "10^",
                                            "√",
                                            "π",
                                            "e",
                                            "abs",
                                            "∛",
                                            "NROOT",
                                            "log2",
                                            "floor",
                                            "ceil",
                                            "gcd",
                                            "lcm",
                                            "Rand",
                                            "RanInt"
                                    )
            val chainsFromAnswer =
                    label in
                            listOf(
                                    "+",
                                    "−",
                                    "×",
                                    "÷",
                                    "%",
                                    "^",
                                    "!",
                                    "x²",
                                    "x⁻¹",
                                    "x³",
                                    "EXP",
                                    // E-UPDATE: "=" -এর পর E চাপলে আগের আনসার থেকে
                                    // chain হবে (যেমন: আনসার 5, তারপর E, 2 -> 500)।
                                    // এটা না থাকলে E চাপলে finalResult আটকে থাকত।
                                    "E",
                                    "ROOT",
                                    "mod",
                                    "nPr",
                                    "nCr"
                            )
            when {
                startsFresh -> {
                    setExpression("")
                    _finalResult.value = null
                }
                chainsFromAnswer -> {
                    // Exact Ans, not the rounded display text:
                    // 1/3 = then x3 must give 1, not 0.99999999.
                    setExpression("Ans")
                    _finalResult.value = null
                }
                label == "⌫" || label == "AC" || label == "C" -> {
                    _finalResult.value = null
                }
            }
        }

        when (label) {
            "C", "AC" -> {
                setExpression("")
                _result.value = "0"
                _finalResult.value = null
                lastSavedKey = null
            }
            "⌫" -> {
                // Delete BEFORE the caret — a whole function token
                // (sin(, log10(, ...) goes in one press, like before.
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                if (pos > 0) {
                    val before = current.substring(0, pos)
                    val token =
                            listOf(
                                            "asin(",
                                            "acos(",
                                            "atan(",
                                            "log10(",
                                            "sqrt(",
                                            "sinh(",
                                            "cosh(",
                                            "tanh(",
                                            "log2(",
                                            "cbrt(",
                                            "floor(",
                                            "ceil(",
                                            "gcd(",
                                            "lcm(",
                                            "sin(",
                                            "cos(",
                                            "tan(",
                                            "log(",
                                            "exp(",
                                            "10^(",
                                            "abs("
                                    )
                                    .firstOrNull { before.endsWith(it) }
                    val drop = token?.length ?: 1
                    _expression.value = current.removeRange(pos - drop, pos)
                    _cursorPosition.value = pos - drop
                }
            }
            "=" -> calculate()
            "ANGLE" -> {
                _isDegrees.value = !_isDegrees.value
            }
            "()" -> {
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                val opens = current.count { it == '(' }
                val closes = current.count { it == ')' }
                val last = if (pos > 0) current[pos - 1] else null
                val shouldClose =
                        opens > closes &&
                                (last?.isDigit() == true ||
                                        last == ')' ||
                                        last == '%' ||
                                        last == '!' ||
                                        last?.isLetter() == true)
                insertAtCursor(if (shouldClose) ")" else "(")
            }
            "sin" -> insertAtCursor("sin(")
            "cos" -> insertAtCursor("cos(")
            "tan" -> insertAtCursor("tan(")
            "asin" -> insertAtCursor("asin(")
            "acos" -> insertAtCursor("acos(")
            "atan" -> insertAtCursor("atan(")
            "sinh" -> insertAtCursor("sinh(")
            "cosh" -> insertAtCursor("cosh(")
            "tanh" -> insertAtCursor("tanh(")
            "ln" -> insertAtCursor("log(")
            "log" -> insertAtCursor("log10(")
            "log2" -> insertAtCursor("log2(")
            "exp" -> insertAtCursor("exp(")
            "10^" -> insertAtCursor("10^(")
            "√" -> insertAtCursor("sqrt(")
            "∛" -> insertAtCursor("cbrt(")
            // NROOT: nth root with the picked degree, e.g. degree 4
            // inserts nthroot(4,  - the user types the number, then
            // ")". After a number / ")" / "%" / "!" a "x" goes in
            // first, so 2 + root key = 2*nthroot(4,16) (like Ans).
            "NROOT" -> {
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                val before = if (pos > 0) current[pos - 1] else null
                val prefix =
                        if (before != null &&
                                        (before.isDigit() ||
                                                before == ')' ||
                                                before == '%' ||
                                                before == '!')
                        ) "*"
                        else ""
                insertAtCursor(prefix + "nthroot(" + _rootDegree.value + ",")
            }
            "floor" -> insertAtCursor("floor(")
            "ceil" -> insertAtCursor("ceil(")
            "gcd" -> insertAtCursor("gcd(")
            "lcm" -> insertAtCursor("lcm(")
            "mod" -> insertAtCursor("mod")
            "π" -> insertAtCursor("pi")
            "abs" -> insertAtCursor("abs(")
            "x²" -> insertAtCursor("^2")
            "x⁻¹" -> insertAtCursor("^(-1)")
            "x³" -> insertAtCursor("^3")
            "ROOT" -> insertAtCursor("^(1/")
            "EXP" -> {
                // Casio-style exponent entry: the digits typed next
                // become a power of ten. After a value it multiplies
                // (2 Exp 3 -> 2*10^(3 = 2000); standing alone it is
                // 1×10^ (Exp 5 -> 10^(5 = 100000).
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                val before = if (pos > 0) current[pos - 1] else null
                val hasOperandBefore =
                        before != null &&
                                (before.isDigit() ||
                                        before == ')' ||
                                        before == '%' ||
                                        before == '!')
                insertAtCursor(if (hasOperandBefore) "*10^(" else "10^(")
            }
            // OPERATOR FIX: only operators that can be calculated
            // may appear. Pressing an operator right after another
            // operator REPLACES the old one (5 ×, then ÷ -> 5 ÷),
            // it never appends a second one (never "5×÷").
            // The one exception is minus as a sign: 5 ×, then −
            // -> "5*-", because 5×-3 is a valid calculation.
            "+", "−", "×", "÷", "^" -> {
                val op =
                        when (label) {
                            "×" -> "*"
                            "÷" -> "/"
                            "−" -> "-"
                            else -> label
                        }
                insertOperator(op)
            }
            "%" -> {
                // % is a postfix value, not a binary operator:
                // it needs a number before it. 5%× works, but
                // ×% or %% can never be calculated, so ignore them.
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                val before = if (pos > 0) current[pos - 1] else null
                if (before != null && before !in "+-*/^(%") {
                    insertAtCursor("%")
                }
            }
            "." -> {
                // DECIMAL FIX (2026-11-07): one dot per number -
                // "5...6" must be impossible. Scan the number
                // being typed on BOTH sides of the caret: back
                // over digits/dots/an E-exponent, forward over
                // digits/dots. If it already has a dot, or the
                // dot would land inside an E-exponent (2E3.),
                // ignore the key. "5+6." works, "5.6" + "." does
                // not, and mid-number caret works too (5|.6).
                val current = _expression.value
                val pos = _cursorPosition.value.coerceIn(0, current.length)
                var hasDot = false
                var hasE = false
                var i = pos - 1
                while (i >= 0) {
                    val c = current[i]
                    if (c.isDigit() || c == '.') {
                        if (c == '.') hasDot = true
                        i--
                    } else if (c == 'E') {
                        hasE = true
                        i--
                    } else break
                }
                var j = pos
                while (j < current.length) {
                    val c = current[j]
                    if (c.isDigit() || c == '.') {
                        if (c == '.') hasDot = true
                        j++
                    } else break
                }
                if (!hasDot && !hasE) insertAtCursor(".")
            }
            "nPr" -> insertAtCursor("P")
            "nCr" -> insertAtCursor("C")
            "Rand" -> {
                val value = String.format(Locale.US, "%.6f", Random.nextDouble()).trimEnd('0').trimEnd('.')
                insertAtCursor(value)
            }
            "RanInt" -> insertAtCursor(Random.nextInt(0, 1000).toString())
            else -> {
                // E-UPDATE: "E" এখানে এসে else-তে insertAtCursor("E")
                // হবে — অর্থাৎ expression-এ "2E3" লেখা থাকবে, আর
                // evaluate()-এর E-UPDATE সেটাকে (2*10^3) বানাবে।
                insertAtCursor(
                        when (label) {
                            "×" -> "*"
                            "÷" -> "/"
                            "−" -> "-"
                            else -> label
                        }
                )
            }
        }
        if (label != "=") {
            updatePreview()
        }
    }

    // Insert the literal "Ans" token at the caret. After "=" it
    // starts a fresh expression with just "Ans". Implicit
    // multiplication is made explicit so "2Ans" can never
    // silently become 242: a "×" goes in when Ans touches a
    // number, ")", "%", "!" or a letter on either side
    // (2Ans -> 2×Ans, Ans2 -> Ans×2, Ans( -> Ans×(, pi Ans
    // -> pi×Ans). The value itself is NOT inserted — evaluate()
    // resolves the token to ansValue.
    private fun insertAnswer() {
        if (_finalResult.value != null) {
            setExpression("Ans")
            _finalResult.value = null
            updatePreview()
            return
        }
        val current = _expression.value
        val pos = _cursorPosition.value.coerceIn(0, current.length)
        val before = if (pos > 0) current[pos - 1] else null
        val after = if (pos < current.length) current[pos] else null
        val needsTimesBefore =
                before != null &&
                        (before.isDigit() ||
                                before == '.' ||
                                before == ')' ||
                                before == '%' ||
                                before == '!' ||
                                before.isLetter())
        val needsTimesAfter =
                after != null &&
                        (after.isDigit() || after == '.' || after == '(' || after.isLetter())
        val text = buildString {
            if (needsTimesBefore) append('×')
            append("Ans")
            if (needsTimesAfter) append('×')
        }
        insertAtCursor(text)
        updatePreview()
    }

    private fun calculate() {
        val finalValue = evaluate(_expression.value)
        if (finalValue == null) {
            _result.value = "Error"
        } else {
            _result.value = finalValue
            // The exact (unrounded) result becomes the new Answer.
            lastRawResult?.let { ansValue = it }
            saveCurrentToHistory()
            _finalResult.value = finalValue
            setExpression("")
        }
    }

    private fun updatePreview() {
        val current = _expression.value
        // E-UPDATE: 'E' যোগ করা হয়েছে, না হলে "2E3" লিখলেও
        // preview "0" দেখাত, কারণ E-কে operator ধরা হতো না।
        val hasOperator =
                current.any { it in "+-*/%^()PCE!" } ||
                        current.contains("mod") ||
                        current.contains("Ans") ||
                        current.contains("pi") ||
                        current == "e"
        _result.value =
                if (!hasOperator) {
                    "0"
                } else {
                    evaluate(current) ?: "0"
                }
    }

    private fun evaluate(raw: String): String? {
        var expr = raw.replace("×", "*").replace("÷", "/").replace("−", "-")

        // E-UPDATE: exp4j বড় হাতের "E" নিজে বোঝে না (ওটা unknown
        // variable হিসেবে fail করত, "=" -এ Error আসত)।
        // তাই exp4j-এর আগে E-notation বদলে নেওয়া হলো:
        //   a E b = a * 10^b, বামে সংখ্যা না থাকলে 1
        //   E2 -> (1*10^2) = 100
        //   2E3 -> (2*10^3) = 2000
        //   5E7 -> (5*10^7) = 50000000
        // "exp(" (ছোট হাতের eˣ) -এর সাথে এটা মিলবে না।
        expr =
                Regex("((?:Ans|pi|e|\\d+(?:\\.\\d*)?|\\.\\d+))?E([+-]?\\d+)").replace(expr) { match ->
                    val coeff = match.groupValues[1].ifEmpty { "1" }
                    val exp = match.groupValues[2].trimStart('+')
                    "($coeff*10^$exp)"
                }

        // Phone-calculator percent (see applyPercentRules): after a
        // + or − the % is a share of the base value, everywhere else
        // it is a plain hundredth. This replaces the old blanket
        // "% -> /100", which made 10000-10% come out as 9999.90.
        expr = applyPercentRules(expr)

        // Modulo / nPr / nCr / factorial with a real operand:
        // a number, Ans, pi, e or a (...) group - (3+2)! = 120,
        // (10)mod3 = 1, 10mod3mod2 = 1, 21! and 25C5 work.
        // (The old literal-only regexes Errored on all of those,
        // and on anything past 20.)
        val operandPat = "(?:Ans|pi|e|\\d+(?:\\.\\d+)?|\\([^()]*\\))"
        var guardOps = 0
        while (guardOps++ < 50) {
            val beforeOps = expr
            expr = Regex("($operandPat)mod($operandPat)").replace(expr) { match ->
                val a = operandValue(match.groupValues[1])
                val b = operandValue(match.groupValues[2])
                if (a == null || b == null || b == 0.0) match.value
                else "(" + plainNumber(a % b) + ")"
            }
            expr = Regex("($operandPat)P($operandPat)").replace(expr) { match ->
                val n = operandValue(match.groupValues[1])
                val r = operandValue(match.groupValues[2])
                val v = if (n != null && r != null) permutations(n, r) else null
                if (v == null) match.value else "(" + plainNumber(v) + ")"
            }
            expr = Regex("($operandPat)C($operandPat)").replace(expr) { match ->
                val n = operandValue(match.groupValues[1])
                val r = operandValue(match.groupValues[2])
                val v = if (n != null && r != null) combinations(n, r) else null
                if (v == null) match.value else "(" + plainNumber(v) + ")"
            }
            expr = Regex("($operandPat)!").replace(expr) { match ->
                val n = operandValue(match.groupValues[1])
                val v = if (n != null) factorialValue(n) else null
                if (v == null) match.value else "(" + plainNumber(v) + ")"
            }
            if (expr == beforeOps) break
        }

        // Degree mode: convert trig arguments at evaluation time only —
        // the stored/displayed expression is never changed.
        if (_isDegrees.value) {
            expr = Regex("(?<![a-zA-Z])asin\\(").replace(expr, "asind(")
            expr = Regex("(?<![a-zA-Z])acos\\(").replace(expr, "acosd(")
            expr = Regex("(?<![a-zA-Z])atan\\(").replace(expr, "atand(")
            expr = Regex("(?<![a-zA-Z])sin\\(").replace(expr, "sind(")
            expr = Regex("(?<![a-zA-Z])cos\\(").replace(expr, "cosd(")
            expr = Regex("(?<![a-zA-Z])tan\\(").replace(expr, "tand(")
        }

        while (expr.isNotEmpty() && expr.last() in "+-*/.(PC") {
            expr = expr.dropLast(1)
        }
        if (expr.isBlank()) return null

        val opens = expr.count { it == '(' }
        val closes = expr.count { it == ')' }
        if (closes > opens) return null
        if (opens > closes) {
            expr += ")".repeat(opens - closes)
        }

        return try {
            val built =
                    ExpressionBuilder(expr)
                            .variable("Ans")
                            .function(gcdFunction)
                            .function(lcmFunction)
                            .function(nthRootFunction)
                            .function(sindFunction)
                            .function(cosdFunction)
                            .function(tandFunction)
                            .function(asindFunction)
                            .function(acosdFunction)
                            .function(atandFunction)
                            .build()
            built.setVariable("Ans", ansValue)
            val value = built.evaluate()
            // Not a real number (e.g. even root of a negative
            // number) -> Error, never "NaN" / "Infinity" on screen.
            if (value.isNaN() || value.isInfinite()) return null
            lastRawResult = value
            formatResult(value)
        } catch (e: Exception) {
            null
        }
    }

    // Phone-calculator percent rules, applied as a text rewrite
    // before exp4j ever sees the expression:
    //   10000-10%  ->  10000-((10000)*10/100)  = 9000
    //   10000+10%  ->  11000
    //   200*10%    ->  200*(10/100)           = 20
    //   200/10%    ->  200/(10/100)           = 2000
    //   50%        ->  (50/100)               = 0.5
    // The percent operand is the number literal or (...) group
    // directly before the %. Chained percents compound on the
    // running left side: 100+10%+20% = 132. The same helper lives in
    // CalTapeViewModel for the tape's bracket expressions.
    private fun applyPercentRules(input: String): String {
        var expr = input
        var guard = 0
        while ('%' in expr && guard++ < 50) {
            val pct = expr.indexOf('%')

            // Find the operand directly before the %.
            var bStart = pct
            var hasOperand = false
            if (pct > 0) {
                val before = expr[pct - 1]
                if (before.isDigit() || before == '.') {
                    var s = pct - 1
                    while (s >= 0 && (expr[s].isDigit() || expr[s] == '.')) s--
                    bStart = s + 1
                    hasOperand = true
                } else if (before == ')' || before == '!' || before.isLetter()) {
                    // Operand ending in a group, a factorial or a
                    // word (Ans/pi/e). A group may carry a function
                    // name in front - sqrt(9)% is (sqrt(9)/100),
                    // not sqrt(9/100).
                    var end = pct - 1
                    if (expr[end] == '!') end--
                    if (end >= 0 && expr[end] == ')') {
                        var depth = 0
                        var s = end
                        while (s >= 0) {
                            if (expr[s] == ')') depth++
                            if (expr[s] == '(') {
                                depth--
                                if (depth == 0) break
                            }
                            s--
                        }
                        if (s >= 0) {
                            var nameStart = s
                            while (nameStart > 0 && expr[nameStart - 1].isLetter()) {
                                nameStart--
                            }
                            bStart = nameStart
                            hasOperand = true
                        }
                    } else if (end >= 0 && expr[end].isLetter()) {
                        var s = end
                        while (s >= 0 && expr[s].isLetter()) s--
                        bStart = s + 1
                        hasOperand = true
                    } else if (end >= 0 && (expr[end].isDigit() || expr[end] == '.')) {
                        var s = end
                        while (s >= 0 && (expr[s].isDigit() || expr[s] == '.')) s--
                        bStart = s + 1
                        hasOperand = true
                    }
                }
            }

            if (!hasOperand) {
                // Nothing the % can take (start of the expression,
                // after "(" or after a letter): plain hundredth.
                expr = expr.replaceRange(pct, pct + 1, "/100")
                continue
            }

            val operand = expr.substring(bStart, pct)
            val opIndex = bStart - 1
            val op = if (opIndex >= 0) expr[opIndex] else null
            val isBinaryPlusMinus =
                    (op == '+' || op == '-') &&
                            opIndex > 0 &&
                            (expr[opIndex - 1].isDigit() ||
                                    expr[opIndex - 1] == '.' ||
                                    expr[opIndex - 1] == ')' ||
                                    expr[opIndex - 1] == '%' ||
                                    expr[opIndex - 1] == '!' ||
                                    expr[opIndex - 1].isLetter())

            expr =
                    if (isBinaryPlusMinus) {
                        // % of the left side at the SAME bracket
                        // level: (100+10%)*2 = 220, not 120 - the
                        // base is the 100 inside the bracket, not
                        // everything left of the %.
                        var levelStart = 0
                        var depth = 0
                        var i = opIndex - 1
                        while (i >= 0) {
                            if (expr[i] == ')') depth++
                            if (expr[i] == '(') {
                                if (depth == 0) {
                                    levelStart = i + 1
                                    break
                                }
                                depth--
                            }
                            i--
                        }
                        val base = expr.substring(levelStart, opIndex)
                        expr.substring(0, levelStart) + base + op +
                                "((" + base + ")*" + operand + "/100)" +
                                expr.substring(pct + 1)
                    } else {
                        // Plain hundredth: B% -> (B/100)
                        expr.substring(0, bStart) +
                                "(" +
                                operand +
                                "/100)" +
                                expr.substring(pct + 1)
                    }
        }
        return expr
    }

    private fun gcdLong(a: Long, b: Long): Long {
        return if (b == 0L) a else gcdLong(b, a % b)
    }

    // Value of a mod/P/C/factorial operand token.
    private fun operandValue(token: String): Double? = when {
        token == "Ans" -> ansValue
        token == "pi" -> Math.PI
        token == "e" -> Math.E
        token.startsWith("(") && token.endsWith(")") ->
            evaluate(token.substring(1, token.length - 1))?.toDoubleOrNull()
        else -> token.toDoubleOrNull()
    }

    private fun plainNumber(v: Double): String =
            if (v % 1.0 == 0.0 && v.isFinite()) {
                java.math.BigDecimal.valueOf(v).toPlainString()
            } else {
                v.toString()
            }

    private fun factorialValue(n: Double): Double? {
        if (n % 1.0 != 0.0 || n < 0.0 || n > 170.0) return null
        var result = 1.0
        for (i in 2..n.toInt()) result *= i
        return result
    }

    private fun permutations(n: Double, r: Double): Double? {
        if (n % 1.0 != 0.0 || r % 1.0 != 0.0) return null
        if (n < 0.0 || r < 0.0 || r > n) return null
        var result = 1.0
        for (i in 0 until r.toInt()) {
            result *= (n - i)
            if (!result.isFinite()) return null
        }
        return result
    }

    private fun combinations(n: Double, r: Double): Double? {
        if (n % 1.0 != 0.0 || r % 1.0 != 0.0) return null
        if (n < 0.0 || r < 0.0 || r > n) return null
        val k = minOf(r, n - r).toInt()
        var result = 1.0
        for (i in 1..k) {
            result = result * (n - k + i) / i
            if (!result.isFinite()) return null
        }
        return result
    }

    private fun factorialLong(n: Int): Long {
        var factorial = 1L
        for (i in 2..n) factorial *= i
        return factorial
    }

    private fun formatResult(resultValue: Double): String {
        // Tiny non-zero results in scientific notation instead of
        // a lying 0 / -0 (1/300000000 = 3.333333e-09).
        if (resultValue != 0.0 && kotlin.math.abs(resultValue) < 0.000000005) {
            return String.format(Locale.US, "%.6e", resultValue)
        }
        return if (resultValue % 1.0 == 0.0) {
            // FIXED: toLong() saturates past ±9.2e18 and prints a
            // wrong number (Long.MIN/MAX) for big results.
            // BigInteger keeps every digit the Double actually has.
            java.math.BigDecimal.valueOf(resultValue).toBigInteger().toString()
        } else {
            String.format(Locale.US, "%.8f", resultValue).trimEnd('0').trimEnd('.')
        }
    }

    private fun saveCurrentToHistory() {
        val key = _expression.value + "=" + _result.value
        if (key == lastSavedKey) return
        lastSavedKey = key
        val savedExpression = _expression.value
        val savedResult = _result.value
        val savedType = calculatorType
        viewModelScope.launch {
            repository.insertHistory(
                    HistoryEntity(
                            expression = savedExpression,
                            result = savedResult,
                            calculatorType = savedType
                    )
            )
        }
    }

    fun onHistoryItemClick(resultValue: String) {
        setExpression(resultValue)
        _finalResult.value = null
        updatePreview()
    }

    fun saveToHistory(expression: String, result: String) {
        viewModelScope.launch {
            repository.insertHistory(
                    HistoryEntity(
                            expression = expression,
                            result = result,
                            calculatorType = calculatorType
                    )
            )
        }
    }
}
