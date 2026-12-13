package com.example.controller

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

data class ActionVerificationResult(
    val isVerified: Boolean,
    val spokenResponse: String,
    val evidence: String,
    val fallbackApplied: Boolean = false,
    val errorReason: String? = null,
    val launchedPackage: String? = null,
    val toolId: String
)

class VerificationManager(
    private val context: Context,
    private val securityLogger: SecurityLogger
) {

    /**
     * Strictly verifies application existence and launch execution.
     * Never falsely claims an app was launched if it failed or fell back.
     */
    fun verifyAndLaunchApp(
        toolId: String,
        packageName: String,
        webFallback: String?,
        successSpokenResponse: String,
        fallbackSpokenResponse: String,
        unsupportedSpokenResponse: String
    ): ActionVerificationResult {
        val pm = context.packageManager

        // Step 1: Check if app package is installed and can be resolved
        val launchIntent = try {
            pm.getLaunchIntentForPackage(packageName)
        } catch (e: Exception) {
            null
        }

        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                // Real launch succeeded and verified!
                val evidence = "Package $packageName resolved by PackageManager and Activity started successfully."
                securityLogger.logActionVerification(
                    actionName = toolId,
                    verified = true,
                    evidence = evidence
                )
                ActionVerificationResult(
                    isVerified = true,
                    spokenResponse = successSpokenResponse,
                    evidence = evidence,
                    launchedPackage = packageName,
                    toolId = toolId
                )
            } catch (e: Exception) {
                // Activity failed to start
                handleAppFailure(toolId, packageName, webFallback, fallbackSpokenResponse, e.localizedMessage ?: "StartActivity failed")
            }
        } else {
            // App not installed on device
            return handleAppFailure(
                toolId = toolId,
                packageName = packageName,
                webFallback = webFallback,
                fallbackSpokenResponse = fallbackSpokenResponse,
                reason = "App not installed on device"
            )
        }
    }

    private fun handleAppFailure(
        toolId: String,
        packageName: String,
        webFallback: String?,
        fallbackSpokenResponse: String,
        reason: String
    ): ActionVerificationResult {
        if (webFallback != null) {
            val urlLaunched = launchBrowserUrl(webFallback)
            if (urlLaunched) {
                val evidence = "$packageName uninstalled ($reason). Fallback executed via Web Browser: $webFallback"
                securityLogger.logActionVerification(
                    actionName = toolId,
                    verified = false,
                    evidence = evidence,
                    fallbackUsed = true
                )
                return ActionVerificationResult(
                    isVerified = false,
                    spokenResponse = fallbackSpokenResponse,
                    evidence = evidence,
                    fallbackApplied = true,
                    errorReason = reason,
                    toolId = toolId
                )
            }
        }

        val failEvidence = "$packageName execution failed: $reason"
        securityLogger.logActionVerification(
            actionName = toolId,
            verified = false,
            evidence = failEvidence,
            fallbackUsed = false
        )
        return ActionVerificationResult(
            isVerified = false,
            spokenResponse = "यह ऐप आपके फोन पर उपलब्ध नहीं है और इसे खोला नहीं जा सका।",
            evidence = failEvidence,
            fallbackApplied = false,
            errorReason = reason,
            toolId = toolId
        )
    }

    /**
     * Strictly verifies Intent before execution.
     */
    fun verifyAndLaunchIntent(
        toolId: String,
        intent: Intent,
        successSpokenResponse: String,
        failureSpokenResponse: String
    ): ActionVerificationResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            val activities = context.packageManager.queryIntentActivities(intent, 0)
            if (activities.isEmpty()) {
                val evidence = "No Activity resolved to handle intent: ${intent.action}"
                securityLogger.logActionVerification(toolId, false, evidence)
                return ActionVerificationResult(
                    isVerified = false,
                    spokenResponse = failureSpokenResponse,
                    evidence = evidence,
                    errorReason = "No handler found",
                    toolId = toolId
                )
            }

            context.startActivity(intent)
            val handler = activities.firstOrNull()?.activityInfo?.packageName ?: "system"
            val evidence = "Intent ${intent.action} executed and handled by $handler"
            securityLogger.logActionVerification(toolId, true, evidence)

            ActionVerificationResult(
                isVerified = true,
                spokenResponse = successSpokenResponse,
                evidence = evidence,
                launchedPackage = handler,
                toolId = toolId
            )
        } catch (e: Exception) {
            val error = e.localizedMessage ?: "Unknown launch exception"
            val evidence = "Failed to launch intent: $error"
            securityLogger.logActionVerification(toolId, false, evidence)
            ActionVerificationResult(
                isVerified = false,
                spokenResponse = failureSpokenResponse,
                evidence = evidence,
                errorReason = error,
                toolId = toolId
            )
        }
    }

    /**
     * Checks runtime permission prior to executing sensitive action.
     */
    fun checkPermission(permission: String): Boolean {
        val status = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        securityLogger.logPermissionEvent(
            permission = permission,
            granted = status,
            explanation = if (status) "Permission granted by user" else "Permission missing or denied"
        )
        return status
    }

    private fun launchBrowserUrl(url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
