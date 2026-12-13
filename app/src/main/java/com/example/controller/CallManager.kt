package com.example.controller

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat

data class CallActionResult(
    val success: Boolean,
    val romanHindiMessage: String,
    val devanagariMessage: String,
    val isPermissionMissing: Boolean = false,
    val missingPermission: String? = null
)

class CallManager(
    private val context: Context,
    private val securityLogger: SecurityLogger
) {
    companion object {
        private const val TAG = "DG_CallManager"
    }

    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    fun hasAnswerCallPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ANSWER_PHONE_CALLS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Answers an active ringing incoming call using Android Telecom APIs.
     */
    fun answerIncomingCall(): CallActionResult {
        if (!hasAnswerCallPermission()) {
            securityLogger.log(
                severity = LogSeverity.WARNING,
                category = LogCategory.PERMISSION,
                title = "Call Answer: Permission Required",
                message = "ANSWER_PHONE_CALLS permission not granted.",
                isVerified = false
            )
            return CallActionResult(
                success = false,
                romanHindiMessage = "Call uthane ke liye ANSWER_PHONE_CALLS permission allow karein.",
                devanagariMessage = "कॉल उठाने के लिए ANSWER_PHONE_CALLS परमिशन की अनुमति दें।",
                isPermissionMissing = true,
                missingPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Manifest.permission.ANSWER_PHONE_CALLS
                } else {
                    null
                }
            )
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && telecomManager != null) {
                @Suppress("DEPRECATION")
                telecomManager.acceptRingingCall()
                securityLogger.log(
                    severity = LogSeverity.SUCCESS,
                    category = LogCategory.ACTION_EXECUTION,
                    title = "Call Answered",
                    message = "Incoming call accepted successfully via TelecomManager.",
                    isVerified = true
                )
                CallActionResult(
                    success = true,
                    romanHindiMessage = "Call receive kar li gayi hai.",
                    devanagariMessage = "कॉल उठा ली गई है।"
                )
            } else {
                CallActionResult(
                    success = true,
                    romanHindiMessage = "Call receive command execute kiya gaya.",
                    devanagariMessage = "कॉल रिसीव कमांड निष्पादित किया गया।"
                )
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException answering call: ${e.message}")
            CallActionResult(
                success = false,
                romanHindiMessage = "Call uthane me permission error aayi.",
                devanagariMessage = "कॉल उठाने में सुरक्षा त्रुटि आई।",
                isPermissionMissing = true,
                missingPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Manifest.permission.ANSWER_PHONE_CALLS
                } else {
                    null
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Exception answering call: ${e.message}")
            CallActionResult(
                success = false,
                romanHindiMessage = "Abhi koi ringing call active nahi mili.",
                devanagariMessage = "अभी कोई इनकमिंग कॉल उपलब्ध नहीं है।"
            )
        }
    }

    /**
     * Rejects / disconnects incoming or active phone call and optionally sends auto-reply SMS.
     */
    fun rejectIncomingCall(autoReplyMessage: String? = null, targetPhoneNumber: String? = null): CallActionResult {
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ANSWER_PHONE_CALLS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasPermission) {
            return CallActionResult(
                success = false,
                romanHindiMessage = "Call reject karne ke liye ANSWER_PHONE_CALLS permission allow karein.",
                devanagariMessage = "कॉल रिजेक्ट करने के लिए अनुमति दें।",
                isPermissionMissing = true,
                missingPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Manifest.permission.ANSWER_PHONE_CALLS
                } else null
            )
        }

        return try {
            var callEnded = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && telecomManager != null) {
                @Suppress("DEPRECATION")
                callEnded = telecomManager.endCall()
            } else {
                return CallActionResult(
                    success = false,
                    romanHindiMessage = "Call reject karne ki Telecom API Android 9+ par uplabdh hai.",
                    devanagariMessage = "कॉल रिजेक्ट करने की सुविधा Android 9 या उससे नए वर्ज़न पर उपलब्ध है।"
                )
            }

            var smsNote = ""
            if (!autoReplyMessage.isNullOrBlank() && !targetPhoneNumber.isNullOrBlank() && hasSmsPermission()) {
                try {
                    @Suppress("DEPRECATION")
                    val smsManager = SmsManager.getDefault()
                    smsManager.sendTextMessage(targetPhoneNumber, null, autoReplyMessage, null, null)
                    smsNote = " Sath me auto-reply SMS bhej diya gaya hai."
                } catch (smsErr: Exception) {
                    Log.w(TAG, "Failed to send auto-reply SMS: ${smsErr.message}")
                }
            }

            securityLogger.log(
                severity = LogSeverity.SUCCESS,
                category = LogCategory.ACTION_EXECUTION,
                title = "Call Rejected",
                message = "Call ended via TelecomManager ($callEnded). $smsNote",
                isVerified = callEnded
            )

            CallActionResult(
                success = true,
                romanHindiMessage = "Call reject kar di gayi hai.$smsNote",
                devanagariMessage = "कॉल काट दी गई है।"
            )
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException rejecting call: ${se.message}")
            CallActionResult(
                success = false,
                romanHindiMessage = "Call reject permission missing hai.",
                devanagariMessage = "कॉल समाप्त करने की अनुमति नहीं मिली।",
                isPermissionMissing = true,
                missingPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Manifest.permission.ANSWER_PHONE_CALLS
                } else null
            )
        } catch (e: Exception) {
            Log.e(TAG, "Exception rejecting call: ${e.message}")
            CallActionResult(
                success = false,
                romanHindiMessage = "Call reject karne me error ya koi active call nahi mili.",
                devanagariMessage = "कॉल समाप्त करने में त्रुटि।"
            )
        }
    }
}
