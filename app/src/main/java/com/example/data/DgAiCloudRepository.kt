package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class DgAiCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    fun observeUserAccount(userId: String): Flow<UserAccountDoc?> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(null)
            return@flow
        }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserAccountDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeVoiceGenerations(userId: String): Flow<List<VoiceGenerationDoc>> =
        observeUserSubcollection(userId, "voiceGenerations", VoiceGenerationDoc::class.java, 25)

    fun observeVideoGenerations(userId: String): Flow<List<VideoGenerationDoc>> =
        observeUserSubcollection(userId, "videoGenerations", VideoGenerationDoc::class.java, 25)

    fun observeImageGenerations(userId: String): Flow<List<ImageGenerationDoc>> =
        observeUserSubcollection(userId, "imageGenerations", ImageGenerationDoc::class.java, 25)

    fun observeCreditTransactions(userId: String): Flow<List<CreditTransactionDoc>> =
        observeUserSubcollection(userId, "creditTransactions", CreditTransactionDoc::class.java, 40)

    fun observeSubscriptions(userId: String): Flow<List<SubscriptionRecordDoc>> =
        observeUserSubcollection(userId, "subscriptions", SubscriptionRecordDoc::class.java, 15)

    private fun <T : Any> observeUserSubcollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>,
        limitCount: Long
    ): Flow<List<T>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/$subcollection"
        emitAll(
            db.collection("users").document(userId).collection(subcollection)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserAccountInitialized(firebaseUser: FirebaseUser): Result<UserAccountDoc> {
        val uid = firebaseUser.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            val currentPeriod = SubscriptionCatalog.currentBillingPeriodKey()

            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    UserAccountDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccountDoc(userId = uid)

                // Reset monthly counters & refresh monthly credits cleanly on new billing month
                if (existing.billingPeriodKey != currentPeriod) {
                    val plan = SubscriptionCatalog.findPlan(existing.planId)
                    docRef.update(
                        mapOf(
                            "creditsRemaining" to plan.monthlyCredits.toLong(),
                            "monthlyCreditsLimit" to plan.monthlyCredits.toLong(),
                            "voiceUsedThisMonth" to 0L,
                            "videoUsedThisMonth" to 0L,
                            "imageUsedThisMonth" to 0L,
                            "chatUsedThisMonth" to 0L,
                            "billingPeriodKey" to currentPeriod,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(
                        existing.copy(
                            creditsRemaining = plan.monthlyCredits.toLong(),
                            monthlyCreditsLimit = plan.monthlyCredits.toLong(),
                            voiceUsedThisMonth = 0L,
                            videoUsedThisMonth = 0L,
                            imageUsedThisMonth = 0L,
                            chatUsedThisMonth = 0L,
                            billingPeriodKey = currentPeriod
                        )
                    )
                }
                return Result.success(existing)
            }

            val displayName = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
                ?: firebaseUser.email?.substringBefore("@")?.take(100)
                ?: "DG AI Creator"
            val email = firebaseUser.email?.trim()?.take(200).orEmpty()
            val photoUrl = firebaseUser.photoUrl?.toString()?.take(500)
            val trial = SubscriptionCatalog.FREE_TRIAL

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("email", email)
                put("displayName", displayName)
                if (photoUrl != null) put("photoUrl", photoUrl)
                put("planId", trial.id)
                put("creditsRemaining", trial.monthlyCredits.toLong())
                put("monthlyCreditsLimit", trial.monthlyCredits.toLong())
                put("voiceUsedThisMonth", 0L)
                put("videoUsedThisMonth", 0L)
                put("imageUsedThisMonth", 0L)
                put("chatUsedThisMonth", 0L)
                put("voiceConsentAccepted", false)
                put("autoRenewEnabled", false)
                put("billingPeriodKey", currentPeriod)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(docRef, payload)
            val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val txRef = docRef.collection("creditTransactions").document(txId)
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to "PLAN_GRANT",
                    "amountDelta" to trial.monthlyCredits.toLong(),
                    "balanceAfter" to trial.monthlyCredits.toLong(),
                    "description" to "Welcome Free Trial credits granted",
                    "planId" to trial.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                UserAccountDoc(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = displayName,
                    photoUrl = photoUrl,
                    planId = trial.id,
                    creditsRemaining = trial.monthlyCredits.toLong(),
                    monthlyCreditsLimit = trial.monthlyCredits.toLong(),
                    billingPeriodKey = currentPeriod
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setVoiceConsent(userId: String, accepted: Boolean, preferredVoiceId: String? = null): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            val updateMap = mutableMapOf<String, Any>(
                "voiceConsentAccepted" to accepted,
                "voiceConsentAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!preferredVoiceId.isNullOrBlank()) {
                updateMap["preferredVoiceId"] = preferredVoiceId.take(64)
            }
            db.collection("users").document(uid).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun activateSubscriptionPlan(
        userId: String,
        plan: SubscriptionPlan,
        explicitConsentAccepted: Boolean,
        autoRenewEnabled: Boolean = false
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            require(explicitConsentAccepted) {
                "Explicit user confirmation is required before activating or billing any plan."
            }
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            val userRef = db.collection("users").document(uid)
            val subId = "sub_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val period = SubscriptionCatalog.currentBillingPeriodKey()

            db.runTransaction { transaction ->
                val snap = transaction.get(userRef)
                val currentCredits = (snap.getLong("creditsRemaining") ?: 0L).coerceAtLeast(0L)
                val newCredits = (currentCredits + plan.monthlyCredits.toLong()).coerceAtMost(100000L)

                transaction.update(
                    userRef,
                    mapOf(
                        "planId" to plan.id,
                        "creditsRemaining" to newCredits,
                        "monthlyCreditsLimit" to plan.monthlyCredits.toLong(),
                        "voiceUsedThisMonth" to 0L,
                        "videoUsedThisMonth" to 0L,
                        "imageUsedThisMonth" to 0L,
                        "chatUsedThisMonth" to 0L,
                        "autoRenewEnabled" to autoRenewEnabled,
                        "billingPeriodKey" to period,
                        "lastPlanConsentAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val subRef = userRef.collection("subscriptions").document(subId)
                transaction.set(
                    subRef,
                    mapOf(
                        "userId" to uid,
                        "planId" to plan.id,
                        "planName" to plan.name,
                        "priceInr" to plan.priceInr.toLong(),
                        "monthlyCredits" to plan.monthlyCredits.toLong(),
                        "explicitConsentAccepted" to true,
                        "autoRenewEnabled" to autoRenewEnabled,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txRef = userRef.collection("creditTransactions").document(txId)
                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "PLAN_GRANT",
                        "amountDelta" to plan.monthlyCredits.toLong(),
                        "balanceAfter" to newCredits,
                        "description" to "${plan.name} Plan (Rs ${plan.priceInr}/mo) confirmed by user",
                        "planId" to plan.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reserveCreditsForFeature(
        userId: String,
        feature: GenerationFeature
    ): Result<UserAccountDoc> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            val userRef = db.collection("users").document(uid)
            val cost = SubscriptionCatalog.costFor(feature).toLong()
            val period = SubscriptionCatalog.currentBillingPeriodKey()

            val updatedDoc = db.runTransaction { transaction ->
                val snap = transaction.get(userRef)
                if (!snap.exists()) {
                    throw IllegalStateException("Account profile is still initializing. Please try again.")
                }
                val doc = snap.toObject(
                    UserAccountDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Account unreadable.")
                val plan = SubscriptionCatalog.findPlan(doc.planId)

                val isSamePeriod = doc.billingPeriodKey == period
                val currentCredits = if (isSamePeriod) doc.creditsRemaining else plan.monthlyCredits.toLong()
                val voiceUsed = if (isSamePeriod) doc.voiceUsedThisMonth else 0L
                val videoUsed = if (isSamePeriod) doc.videoUsedThisMonth else 0L
                val imageUsed = if (isSamePeriod) doc.imageUsedThisMonth else 0L
                val chatUsed = if (isSamePeriod) doc.chatUsedThisMonth else 0L

                when (feature) {
                    GenerationFeature.AI_VOICE -> {
                        if (!doc.voiceConsentAccepted) {
                            throw IllegalStateException("Voice generation consent is required first.")
                        }
                        if (voiceUsed >= plan.voiceLimitPerMonth) {
                            throw IllegalStateException("Monthly Voice Generation limit (${plan.voiceLimitPerMonth}) reached for ${plan.name} plan. Upgrade plan for more.")
                        }
                    }
                    GenerationFeature.AI_VIDEO -> {
                        if (videoUsed >= plan.videoLimitPerMonth) {
                            throw IllegalStateException("Monthly AI Video limit (${plan.videoLimitPerMonth}) reached for ${plan.name} plan. Upgrade plan for more.")
                        }
                    }
                    GenerationFeature.AI_IMAGE -> {
                        if (imageUsed >= plan.imageLimitPerMonth) {
                            throw IllegalStateException("Monthly AI Image limit (${plan.imageLimitPerMonth}) reached for ${plan.name} plan. Upgrade plan for more.")
                        }
                    }
                    GenerationFeature.AI_CHAT -> {
                        if (chatUsed >= plan.chatLimitPerMonth) {
                            throw IllegalStateException("Monthly AI Chat limit (${plan.chatLimitPerMonth}) reached for ${plan.name} plan. Upgrade plan for more.")
                        }
                    }
                }

                if (currentCredits < cost) {
                    throw IllegalStateException("Insufficient credits ($currentCredits available, $cost needed). Upgrade a monthly plan on Subscription Plans.")
                }

                val newBalance = currentCredits - cost
                val newVoice = voiceUsed + if (feature == GenerationFeature.AI_VOICE) 1L else 0L
                val newVideo = videoUsed + if (feature == GenerationFeature.AI_VIDEO) 1L else 0L
                val newImage = imageUsed + if (feature == GenerationFeature.AI_IMAGE) 1L else 0L
                val newChat = chatUsed + if (feature == GenerationFeature.AI_CHAT) 1L else 0L

                transaction.update(
                    userRef,
                    mapOf(
                        "creditsRemaining" to newBalance,
                        "voiceUsedThisMonth" to newVoice,
                        "videoUsedThisMonth" to newVideo,
                        "imageUsedThisMonth" to newImage,
                        "chatUsedThisMonth" to newChat,
                        "billingPeriodKey" to period,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txType = when (feature) {
                    GenerationFeature.AI_CHAT -> "AI_CHAT"
                    GenerationFeature.AI_VOICE -> "VOICE_GEN"
                    GenerationFeature.AI_IMAGE -> "IMAGE_GEN"
                    GenerationFeature.AI_VIDEO -> "VIDEO_GEN"
                }
                val txDesc = when (feature) {
                    GenerationFeature.AI_CHAT -> "AI Chat response"
                    GenerationFeature.AI_VOICE -> "AI Voice generation"
                    GenerationFeature.AI_IMAGE -> "AI Image generation"
                    GenerationFeature.AI_VIDEO -> "AI Video generation"
                }
                val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                transaction.set(
                    userRef.collection("creditTransactions").document(txId),
                    mapOf(
                        "userId" to uid,
                        "type" to txType,
                        "amountDelta" to -cost,
                        "balanceAfter" to newBalance,
                        "description" to txDesc,
                        "planId" to doc.planId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                doc.copy(
                    creditsRemaining = newBalance,
                    voiceUsedThisMonth = newVoice,
                    videoUsedThisMonth = newVideo,
                    imageUsedThisMonth = newImage,
                    chatUsedThisMonth = newChat,
                    billingPeriodKey = period
                )
            }.await()

            Result.success(updatedDoc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun refundCreditsOnFailure(
        userId: String,
        feature: GenerationFeature,
        reason: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            if (uid != userId) return Result.success(Unit)
            val userRef = db.collection("users").document(uid)
            val cost = SubscriptionCatalog.costFor(feature).toLong()

            db.runTransaction { transaction ->
                val snap = transaction.get(userRef)
                if (!snap.exists()) return@runTransaction
                val currentCredits = snap.getLong("creditsRemaining") ?: 0L
                val voiceUsed = snap.getLong("voiceUsedThisMonth") ?: 0L
                val videoUsed = snap.getLong("videoUsedThisMonth") ?: 0L
                val imageUsed = snap.getLong("imageUsedThisMonth") ?: 0L
                val chatUsed = snap.getLong("chatUsedThisMonth") ?: 0L
                val planId = snap.getString("planId") ?: SubscriptionCatalog.FREE_TRIAL.id

                val newBalance = (currentCredits + cost).coerceAtMost(100000L)
                transaction.update(
                    userRef,
                    mapOf(
                        "creditsRemaining" to newBalance,
                        "voiceUsedThisMonth" to (voiceUsed - if (feature == GenerationFeature.AI_VOICE) 1L else 0L).coerceAtLeast(0L),
                        "videoUsedThisMonth" to (videoUsed - if (feature == GenerationFeature.AI_VIDEO) 1L else 0L).coerceAtLeast(0L),
                        "imageUsedThisMonth" to (imageUsed - if (feature == GenerationFeature.AI_IMAGE) 1L else 0L).coerceAtLeast(0L),
                        "chatUsedThisMonth" to (chatUsed - if (feature == GenerationFeature.AI_CHAT) 1L else 0L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                transaction.set(
                    userRef.collection("creditTransactions").document(txId),
                    mapOf(
                        "userId" to uid,
                        "type" to "REFUND",
                        "amountDelta" to cost,
                        "balanceAfter" to newBalance,
                        "description" to "Refund: ${reason.take(150)}",
                        "planId" to planId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVoiceGenerationRecord(
        userId: String,
        prompt: String,
        generatedScript: String,
        persona: String,
        tone: String,
        pitch: Float,
        speed: Float,
        creditsUsed: Int,
        engine: String
    ): Result<Unit> {
        val genId = "vg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/voiceGenerations/$genId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            db.collection("users").document(uid)
                .collection("voiceGenerations").document(genId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "prompt" to prompt.trim().take(500).ifBlank { "Voice prompt" },
                        "generatedScript" to generatedScript.trim().take(4000).ifBlank { "Speech generated" },
                        "persona" to persona.trim().take(80).ifBlank { "Aarti India" },
                        "tone" to tone.trim().take(60).ifBlank { "Warm" },
                        "pitch" to pitch.toDouble().coerceIn(0.4, 2.5),
                        "speed" to speed.toDouble().coerceIn(0.4, 2.5),
                        "creditsUsed" to creditsUsed.toLong().coerceIn(0L, 100L),
                        "consentVerified" to true,
                        "engine" to engine.take(64).ifBlank { "gemini-3.8-flash" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveVideoGenerationRecord(
        userId: String,
        prompt: String,
        result: VideoGenerationResult,
        durationSeconds: Int,
        creditsUsed: Int,
        engine: String
    ): Result<Unit> {
        val genId = "vid_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/videoGenerations/$genId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            val scenesFormatted = result.scenes.joinToString("\n") {
                "[${it.timecode}] ${it.visual} (Audio: ${it.audioCue})"
            }.take(6000).ifBlank { "Scene 1" }

            db.collection("users").document(uid)
                .collection("videoGenerations").document(genId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "prompt" to prompt.trim().take(600).ifBlank { "Video prompt" },
                        "title" to result.title.trim().take(150).ifBlank { "DG AI Video" },
                        "summary" to result.summary.trim().take(500).ifBlank { "AI generated video" },
                        "style" to result.style.trim().take(80).ifBlank { "Cinematic" },
                        "aspectRatio" to result.aspectRatio.trim().take(40).ifBlank { "16:9 Landscape" },
                        "durationSeconds" to durationSeconds.toLong().coerceIn(5L, 120L),
                        "cameraMotion" to result.cameraMotion.trim().take(200).ifBlank { "Smooth orbital pan" },
                        "lighting" to result.lighting.trim().take(200).ifBlank { "Volumetric neon" },
                        "status" to "COMPLETED",
                        "creditsUsed" to creditsUsed.toLong().coerceIn(0L, 200L),
                        "sceneCount" to result.scenes.size.toLong().coerceIn(1L, 10L),
                        "scenesText" to scenesFormatted,
                        "engine" to engine.take(64).ifBlank { "gemini-3.8-flash" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveImageGenerationRecord(
        userId: String,
        prompt: String,
        aspectRatio: String,
        creditsUsed: Int,
        engine: String
    ): Result<Unit> {
        val genId = "img_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/imageGenerations/$genId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed." }
            db.collection("users").document(uid)
                .collection("imageGenerations").document(genId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "prompt" to prompt.trim().take(600).ifBlank { "AI image prompt" },
                        "aspectRatio" to aspectRatio.trim().take(30).ifBlank { "1:1" },
                        "status" to "COMPLETED",
                        "creditsUsed" to creditsUsed.toLong().coerceIn(0L, 100L),
                        "engine" to engine.take(64).ifBlank { "gemini-nano-banana-2.1" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
