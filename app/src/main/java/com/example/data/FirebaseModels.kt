package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "Creator",
    val photoUrl: String? = null,
    val planId: String = SubscriptionCatalog.FREE_TRIAL.id,
    val creditsRemaining: Long = SubscriptionCatalog.FREE_TRIAL.monthlyCredits.toLong(),
    val monthlyCreditsLimit: Long = SubscriptionCatalog.FREE_TRIAL.monthlyCredits.toLong(),
    val voiceUsedThisMonth: Long = 0L,
    val videoUsedThisMonth: Long = 0L,
    val imageUsedThisMonth: Long = 0L,
    val chatUsedThisMonth: Long = 0L,
    val voiceConsentAccepted: Boolean = false,
    val autoRenewEnabled: Boolean = false,
    val billingPeriodKey: String = SubscriptionCatalog.currentBillingPeriodKey(),
    val preferredVoiceId: String? = null,
    @ServerTimestamp val voiceConsentAt: Timestamp? = null,
    @ServerTimestamp val lastPlanConsentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceGenerationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val generatedScript: String = "",
    val persona: String = "",
    val tone: String = "",
    val pitch: Double = 1.0,
    val speed: Double = 1.0,
    val creditsUsed: Long = SubscriptionCatalog.COST_AI_VOICE.toLong(),
    val consentVerified: Boolean = true,
    val engine: String = "gemini-3.8-flash",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoGenerationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val title: String = "",
    val summary: String = "",
    val style: String = "",
    val aspectRatio: String = "",
    val durationSeconds: Long = 10L,
    val cameraMotion: String = "",
    val lighting: String = "",
    val status: String = "COMPLETED",
    val creditsUsed: Long = SubscriptionCatalog.COST_AI_VIDEO.toLong(),
    val sceneCount: Long = 3L,
    val scenesText: String = "",
    val engine: String = "gemini-3.8-flash",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ImageGenerationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val aspectRatio: String = "1:1",
    val status: String = "COMPLETED",
    val creditsUsed: Long = SubscriptionCatalog.COST_AI_IMAGE.toLong(),
    val engine: String = "gemini-nano-banana-2.1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreditTransactionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "VOICE_GEN",
    val amountDelta: Long = 0L,
    val balanceAfter: Long = 0L,
    val description: String = "",
    val planId: String = SubscriptionCatalog.FREE_TRIAL.id,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecordDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = SubscriptionCatalog.FREE_TRIAL.id,
    val planName: String = "",
    val priceInr: Long = 0L,
    val monthlyCredits: Long = 0L,
    val explicitConsentAccepted: Boolean = true,
    val autoRenewEnabled: Boolean = false,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
