package com.example.controller

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PhoneControlsManager(
    private val context: Context,
    private val securityLogger: SecurityLogger
) {
    companion object {
        private const val TAG = "DG_PhoneControls"
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _isSilentModeOn = MutableStateFlow(
        audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT ||
        audioManager?.ringerMode == AudioManager.RINGER_MODE_VIBRATE
    )
    val isSilentModeOn: StateFlow<Boolean> = _isSilentModeOn.asStateFlow()

    /**
     * Toggles device flashlight / torch on/off using Camera2 API.
     */
    fun toggleFlashlight(forceState: Boolean? = null): Boolean {
        return try {
            if (cameraManager == null) return false
            val targetState = forceState ?: !_isFlashlightOn.value

            var torchToggled = false
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false
                if (hasFlash) {
                    cameraManager.setTorchMode(id, targetState)
                    torchToggled = true
                    break
                }
            }

            if (torchToggled) {
                _isFlashlightOn.value = targetState
                securityLogger.log(
                    severity = LogSeverity.SUCCESS,
                    category = LogCategory.ACTION_EXECUTION,
                    title = "Flashlight ${if (targetState) "ON" else "OFF"}",
                    message = "Device torch state updated successfully.",
                    isVerified = true
                )
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle flashlight: ${e.message}")
            false
        }
    }

    /**
     * Toggles silent / normal ringer mode.
     */
    fun toggleSilentMode(): Boolean {
        return try {
            if (audioManager == null) return false
            val currentMode = audioManager.ringerMode
            val newMode = if (currentMode == AudioManager.RINGER_MODE_NORMAL) {
                AudioManager.RINGER_MODE_SILENT
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
            audioManager.ringerMode = newMode
            val isNowSilent = newMode != AudioManager.RINGER_MODE_NORMAL
            _isSilentModeOn.value = isNowSilent

            securityLogger.log(
                severity = LogSeverity.SUCCESS,
                category = LogCategory.ACTION_EXECUTION,
                title = "Silent Mode ${if (isNowSilent) "Enabled" else "Disabled"}",
                message = "Ringer mode updated.",
                isVerified = true
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot update ringer mode (DND permission needed): ${e.message}")
            openSoundSettings()
            false
        }
    }

    fun adjustMediaVolume(direction: Int, actionLabel: String): Boolean {
        return try {
            val manager = audioManager ?: return false
            manager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            securityLogger.log(
                severity = LogSeverity.SUCCESS,
                category = LogCategory.ACTION_EXECUTION,
                title = actionLabel,
                message = "Media volume adjusted via AudioManager.",
                isVerified = true
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to adjust volume: ${e.message}")
            false
        }
    }

    fun volumeUp(): Boolean = adjustMediaVolume(AudioManager.ADJUST_RAISE, "Volume Increased")

    fun volumeDown(): Boolean = adjustMediaVolume(AudioManager.ADJUST_LOWER, "Volume Decreased")

    fun muteMedia(): Boolean = adjustMediaVolume(AudioManager.ADJUST_MUTE, "Media Muted")

    fun openWifiSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            openGeneralSettings()
        }
    }

    fun openHotspotSettings(): Boolean {
        return try {
            val intent = Intent().apply {
                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            try {
                val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                openGeneralSettings()
            }
        }
    }

    fun openAirplaneSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            openGeneralSettings()
        }
    }

    fun openDataSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            openGeneralSettings()
        }
    }

    fun openBluetoothSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            openGeneralSettings()
        }
    }

    fun openSoundSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            openGeneralSettings()
        }
    }

    fun openGeneralSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun dialNumber(number: String): Boolean {
        return try {
            val clean = number.filter { it.isDigit() || it == '+' }
            val intent = if (clean.isNotBlank()) {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            } else {
                Intent(Intent.ACTION_DIAL)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Dial number failed: ${e.message}")
            false
        }
    }

    fun saveContact(name: String, phone: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                if (name.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, name)
                if (phone.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Save contact failed: ${e.message}")
            false
        }
    }

    fun searchContact(name: String? = null): Boolean {
        return try {
            val intent = if (!name.isNullOrBlank()) {
                Intent(Intent.ACTION_SEARCH).apply {
                    putExtra(SearchManager.QUERY, name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun shareLiveLocation(): Boolean {
        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Live Location Share")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Meri Live Location: https://maps.google.com/?q=My+Current+Location (Shared via DG AI Aarti)"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Live Location Share Karein").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun searchGoogle(query: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            try {
                val browserIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
