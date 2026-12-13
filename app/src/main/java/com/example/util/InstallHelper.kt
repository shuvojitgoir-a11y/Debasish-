package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import java.io.File

object InstallHelper {

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun showToast(context: Context, message: String, length: Int = Toast.LENGTH_LONG) {
        mainHandler.post {
            try {
                Toast.makeText(context.applicationContext, message, length).show()
            } catch (_: Exception) {}
        }
    }

    /**
     * Pins DG Assistant shortcut directly to the Android user's Home Screen launcher.
     */
    fun pinToHomeScreen(context: Context): Boolean {
        return try {
            if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                }

                val pinShortcutInfo = ShortcutInfoCompat.Builder(context, "dg_assistant_home_pin")
                    .setShortLabel("DG")
                    .setLongLabel("DG AI Assistant")
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setIntent(launchIntent)
                    .build()

                ShortcutManagerCompat.requestPinShortcut(context, pinShortcutInfo, null)
                showToast(context, "Adding DG to Home Screen... Tap 'Add' to place icon on your phone.")
                true
            } else {
                showToast(context, "Pinned shortcuts not supported on this launcher. Use 'Save APK' to install.", Toast.LENGTH_SHORT)
                false
            }
        } catch (e: Exception) {
            showToast(context, "Could not pin shortcut: ${e.message}", Toast.LENGTH_SHORT)
            false
        }
    }

    /**
     * Extracts the running app's APK and saves it directly to the phone's public Downloads/DG/ directory,
     * then triggers Android's native package installer.
     */
    fun exportAndInstallApk(context: Context) {
        showToast(context, "Preparing DG Assistant APK for phone install...", Toast.LENGTH_SHORT)

        Thread {
            try {
                val sourceDir = context.applicationInfo.sourceDir
                val sourceFile = File(sourceDir)

                if (!sourceFile.exists()) {
                    showToast(context, "Base APK not found in current environment.", Toast.LENGTH_SHORT)
                    return@Thread
                }

                val apkFileName = "DG_AI_Assistant.apk"
                val cacheApk = File(context.cacheDir, apkFileName)
                sourceFile.copyTo(cacheApk, overwrite = true)

                // Save to public Downloads directory
                DownloadHelper.copyFileToDownloads(
                    context = context,
                    sourceFile = cacheApk,
                    fileName = apkFileName,
                    mimeType = "application/vnd.android.package-archive"
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val permIntent = Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    mainHandler.post {
                        try {
                            context.startActivity(permIntent)
                            Toast.makeText(
                                context,
                                "APK saved to Downloads/DG/$apkFileName. Allow 'Install unknown apps' then tap it to install!",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "APK saved to phone Downloads/DG/$apkFileName. Open it to install!",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    return@Thread
                }

                // Trigger Android Package Installer Intent
                val apkUri: Uri = try {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        cacheApk
                    )
                } catch (_: Exception) {
                    Uri.fromFile(cacheApk)
                }

                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                }

                mainHandler.post {
                    try {
                        context.startActivity(installIntent)
                        Toast.makeText(
                            context,
                            "APK saved to Downloads/DG/$apkFileName! Opening package installer...",
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (_: Exception) {
                        Toast.makeText(
                            context,
                            "APK saved to phone Downloads/DG/$apkFileName. Open it to install!",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                showToast(context, "Error saving APK: ${e.message}")
            }
        }.start()
    }

    /**
     * Shares the app's installable APK with other apps, devices, or messaging chats.
     */
    fun shareApk(context: Context) {
        Thread {
            try {
                val sourceDir = context.applicationInfo.sourceDir
                val sourceFile = File(sourceDir)
                if (!sourceFile.exists()) {
                    showToast(context, "APK not available to share.")
                    return@Thread
                }

                val apkFileName = "DG_AI_Assistant.apk"
                val cacheApk = File(context.cacheDir, apkFileName)
                sourceFile.copyTo(cacheApk, overwrite = true)

                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    cacheApk
                )

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, apkUri)
                    putExtra(Intent.EXTRA_SUBJECT, "Install DG AI Assistant")
                    putExtra(Intent.EXTRA_TEXT, "Here is DG AI Assistant app APK! Fast voice assistant with Hindi, Hinglish & English.")
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                }

                mainHandler.post {
                    context.startActivity(Intent.createChooser(shareIntent, "Share DG Assistant APK via"))
                }
            } catch (e: Exception) {
                showToast(context, "Could not share APK: ${e.message}")
            }
        }.start()
    }
}
