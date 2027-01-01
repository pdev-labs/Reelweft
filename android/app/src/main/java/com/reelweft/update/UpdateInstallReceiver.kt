package com.reelweft.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import java.io.File

/** Receives PackageInstaller session status updates for in-app updates. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                        .onFailure { toast(context, "Could not open Android's package installer") }
                } else {
                    toast(context, "Android's package installer did not return a confirmation screen")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                File(context.cacheDir, "updates/reelweft-update.apk").delete()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> toast(context, "Update cancelled")
            else -> {
                val raw = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?.takeIf { it.isNotBlank() }
                val message = when (status) {
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> "Update was blocked by this device"
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "Update conflicts with the installed app's signature"
                    PackageInstaller.STATUS_FAILURE_INVALID -> "Android rejected the update package"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage to install the update"
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "This update is not compatible with this device"
                    else -> raw ?: "The update could not be installed"
                }
                toast(context, message)
            }
        }
    }

    private fun toast(context: Context, message: String) {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.reelweft.action.INSTALL_STATUS"
    }
}
