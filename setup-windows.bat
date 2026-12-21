@echo off
setlocal EnableDelayedExpansion
title CalNyx Windows Setup
cd /d "%~dp0"

echo ============================================
echo  CalNyx Windows one-time setup
echo  JDK 17 + GitHub CLI + Android SDK 35
echo ============================================
echo.

where winget >nul 2>nul
if errorlevel 1 (
  echo ERROR: winget not found. Update Windows / install App Installer from Microsoft Store, then run this file again.
  pause
  exit /b 1
)

rem ---------- JDK 17 ----------
where java >nul 2>nul
if errorlevel 1 (
  echo [1/4] Java not found. Installing JDK 17...
  winget install --id EclipseAdoptium.Temurin.17.JDK -e --accept-source-agreements --accept-package-agreements
) else (
  echo [1/4] Java already installed.
)
rem Make java visible in THIS window even right after install
for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-17*") do (
  set "JAVA_HOME=%%D"
  set "PATH=%%D\bin;%PATH%"
)
where java >nul 2>nul
if errorlevel 1 (
  echo ERROR: Java still not found. Close this window, run this file again.
  pause
  exit /b 1
)
java -version
echo.

rem ---------- GitHub CLI ----------
where gh >nul 2>nul
if errorlevel 1 (
  echo [2/4] GitHub CLI not found. Installing...
  winget install --id GitHub.cli -e --accept-source-agreements --accept-package-agreements
) else (
  echo [2/4] GitHub CLI already installed.
)
if exist "C:\Program Files\GitHub CLI\gh.exe" set "PATH=C:\Program Files\GitHub CLI;%PATH%"
where gh >nul 2>nul
if errorlevel 1 (
  echo ERROR: gh still not found. Close this window, run this file again.
  pause
  exit /b 1
)
gh --version
echo.

rem ---------- Android SDK ----------
set "SDK=%LOCALAPPDATA%\Android\Sdk"
if exist "%SDK%\platforms\android-37.2\android.jar" (
  echo [3/4] Android SDK platform 37.2 already installed.
) else (
  echo [3/4] Android SDK not found. Downloading command-line tools...
  set "ZIP=%TEMP%\commandlinetools-win.zip"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' -OutFile '%TEMP%\commandlinetools-win.zip'"
  if not exist "%TEMP%\commandlinetools-win.zip" (
    echo ERROR: Download failed. Check internet and run this file again.
    pause
    exit /b 1
  )
  if exist "%SDK%\cmdline-tools\latest" rmdir /s /q "%SDK%\cmdline-tools\latest"
  mkdir "%SDK%\cmdline-tools" 2>nul
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive '%TEMP%\commandlinetools-win.zip' -DestinationPath '%SDK%\cmdline-tools' -Force"
  ren "%SDK%\cmdline-tools\cmdline-tools" latest
  echo Installing SDK platform 37.2 + build-tools. This can take a few minutes...
  set "SDKMANAGER=%SDK%\cmdline-tools\latest\bin\sdkmanager.bat"
  (for /L %%i in (1,1,30) do @echo y) | call "!SDKMANAGER!" --sdk_root="%SDK%" --licenses >nul
  call "!SDKMANAGER!" --sdk_root="%SDK%" "platform-tools" "platforms;android-37.2" "build-tools;35.0.0"
  if not exist "%SDK%\platforms\android-37.2\android.jar" (
    echo ERROR: SDK install did not finish. Run this file again.
    pause
    exit /b 1
  )
)
setx ANDROID_HOME "%SDK%" >nul
set "ANDROID_HOME=%SDK%"
rem local.properties for Gradle, with escaped backslashes
powershell -NoProfile -ExecutionPolicy Bypass -Command "'sdk.dir=' + ($env:LOCALAPPDATA + '\Android\Sdk').Replace('\','\\').Replace(':','\:') | Set-Content -Encoding ascii 'local.properties'"
echo Android SDK ready: %SDK%
echo.

rem ---------- GitHub login ----------
echo [4/4] Checking GitHub login...
gh auth status >nul 2>nul
if errorlevel 1 (
  echo Not logged in. Browser login will open now.
  echo Select: GitHub.com, HTTPS, Login with a web browser
  gh auth login
)
gh auth status
echo.
echo ============================================
echo  Setup complete.
echo ============================================
echo.
set /p RUN="Now run release.sh (build + push + GitHub release)? [y/N] "
if /i "%RUN%"=="y" (
  if exist "C:\Program Files\Git\bin\bash.exe" (
    "C:\Program Files\Git\bin\bash.exe" --login -i -c "./release.sh; echo; read -p 'Press Enter to close...'"
  ) else (
    echo Git Bash not found. Install Git from https://git-scm.com then run ./release.sh in Git Bash.
    pause
  )
) else (
  echo Later, open Git Bash in this folder and run: ./release.sh
  pause
)
endlocal
