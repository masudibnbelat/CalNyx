package com.calnyx.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast

// Receives the result of a PackageInstaller session started by
// AppUpdateManager.installApk. When Android needs the user to
// confirm, it sends STATUS_PENDING_USER_ACTION with the
// confirmation intent - launch it. Failures are toasted with
// the real reason instead of a generic parse error.
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(
                    PackageInstaller.EXTRA_INTENT
                )
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (_: Exception) {
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(
                    context, "CalNyx updated", Toast.LENGTH_SHORT
                ).show()
            }
            else -> {
                val message = intent.getStringExtra(
                    PackageInstaller.EXTRA_STATUS_MESSAGE
                )
                Toast.makeText(
                    context,
                    "Update failed: ${message ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
