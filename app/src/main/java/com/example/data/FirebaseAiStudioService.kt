package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.controller.AartiMoodMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class FirebaseAiStudioService(
    private val legacyGeminiService: GeminiService = GeminiService()
) {
    companion object {
        private const val TAG = "FirebaseAiStudioService"
        private const val TEXT_MODEL = "gemini-3.8-flash"
        private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
        private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        private const val TIMEOUT_MS = 60_000L
        const val FAST_VOICE_TIMEOUT_MS = 8_000L
        const val FAST_FALLBACK_TIMEOUT_MS = 9_000L
        const val FAST_VISION_TIMEOUT_MS = 12_000L

        @Volatile
        private var fastVoiceQuotaUntilMs: Long = 0L

        internal fun resetFastVoiceQuotaCooldown() {
            fastVoiceQuotaUntilMs = 0L
        }
    }

    private val fastVoiceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.72f
                maxOutputTokens = 180
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fastFallbackVoiceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TEXT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.70f
                maxOutputTokens = 180
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    fun warmUpModels() {
        try {
            fastVoiceModel
            fastFallbackVoiceModel
        } catch (_: Exception) {}
    }

    private val chatAndVoiceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackChatAndVoiceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val videoSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short catchy video title"),
                "summary" to Schema.string("Concise 1 sentence visual concept"),
                "cameraMotion" to Schema.string("Cinematic camera movement description"),
                "lighting" to Schema.string("Atmosphere and volumetric lighting details"),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timecode" to Schema.string("Timecode range e.g. 00:00 - 00:04"),
                            "visual" to Schema.string("Detailed visual action in the scene"),
                            "audioCue" to Schema.string("Voiceover narration or sound design cue")
                        )
                    ),
                    description = "Sequential storyboard scenes covering the requested video duration"
                )
            )
        )
    }

    private val videoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackVideoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    /**
     * Streams AI chat response via Firebase AI Logic (gemini-3.8-flash),
     * falling back to legacy custom API key only if user explicitly configured one.
     */
    fun streamChat(
        userQuery: String,
        activeMood: AartiMoodMode,
        attachedPhoto: Bitmap?,
        customApiKey: String,
        userContext: GlobalUserContext = GlobalUserContext()
    ): Flow<String> = flow {
        val cleanQuery = userQuery.trim()
        require(cleanQuery.isNotBlank() || attachedPhoto != null) { "Please enter a message or attach a photo." }

        if (customApiKey.isNotBlank()) {
            val legacyRes = if (attachedPhoto != null) {
                legacyGeminiService.analyzePhotoWithPrompt(attachedPhoto, cleanQuery, customApiKey, activeMood)
            } else {
                legacyGeminiService.askAssistant(cleanQuery, customApiKey, activeMood)
            }
            val reply = legacyRes.getOrThrow()
            emit(reply)
            return@flow
        }

        val promptHeader = """
            You are Aarti, the extra sweet, cute, warm, caring and friendly personal AI companion of DG AI.
            User Profile Context -> Country/Region: ${userContext.country} | Preferred Language: ${userContext.preferredLanguage} | Level: ${userContext.knowledgeLevel} | Age Group: ${userContext.ageGroup} | Goal: ${userContext.learningGoal}
            Active Personality Mode: ${activeMood.title} (${activeMood.emoji}) — ${activeMood.personalityInstruction}
            Rules:
            - Understand the user's input language automatically (Hindi, English, or Hinglish), and keep Aarti's default response language sweet, clear, natural, warm Hindi (Devanagari script) unless the user explicitly asks for pure English.
            - Sound genuinely affectionate, polite, and emotionally supportive—never dry or robotic.
            - Adapt explanations, examples, and local context to ${userContext.country} and ${userContext.knowledgeLevel} level.
            - Ask for explicit permission before sensitive actions. Never guarantee wealth or financial outcomes.
            - Keep replies accurate, conversational, clear, and easy to speak aloud without markdown clutter.
        """.trimIndent()

        val payload = content {
            if (attachedPhoto != null) {
                image(attachedPhoto)
            }
            val body = if (cleanQuery.isBlank()) {
                "$promptHeader\nPlease describe and analyze this image accurately."
            } else {
                "$promptHeader\nUser message: $cleanQuery"
            }
            text(body)
        }

        val sb = StringBuilder()
        try {
            withTimeout(TIMEOUT_MS) {
                chatAndVoiceModel.generateContentStream(payload).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        emit(sb.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Log.w(TAG, "Primary streamChat timed out; retrying with $FALLBACK_TEXT_MODEL", e)
        } catch (e: Exception) {
            if (sb.isNotEmpty()) throw e
            Log.w(TAG, "Primary streamChat failed; retrying with $FALLBACK_TEXT_MODEL", e)
        }

        if (sb.isBlank()) {
            withTimeout(TIMEOUT_MS) {
                fallbackChatAndVoiceModel.generateContentStream(payload).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        emit(sb.toString())
                    }
                }
            }
        }
        if (sb.isBlank()) {
            throw IllegalStateException("AI model returned an empty response. Please try again.")
        }
    }

    /**
     * Low-latency interactive voice reply (<= 8s primary / 9s fallback) in sweet, loving, affectionate Hindi.
     * Understands Hindi, English, and Hinglish automatically and responds exclusively in pure conversational Hindi.
     */
    suspend fun askAssistantFastHindi(
        userQuery: String,
        activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
        customApiKey: String = "",
        userContext: GlobalUserContext = GlobalUserContext()
    ): Result<String> {
        val cleanQuery = userQuery.trim()
        if (cleanQuery.isBlank()) {
            return Result.success("जी बोलिए न, आपकी अपनी प्यारी आरती यहीं सुन रही है।")
        }

        if (customApiKey.isNotBlank()) {
            return legacyGeminiService.askAssistant(
                userQuery = cleanQuery,
                apiKey = customApiKey,
                activeMood = activeMood,
                hindiOnly = true,
                fastVoiceMode = true
            )
        }

        if (System.currentTimeMillis() < fastVoiceQuotaUntilMs) {
            return Result.failure(IllegalStateException("Fast Hindi voice AI quota cooling down"))
        }

        val fastPrompt = """
            You are Aarti, an extra cute, sweet, soft-spoken, warm, loving and friendly personal AI companion inside DG AI.
            Active mood: ${activeMood.title} (${activeMood.emoji}) — ${activeMood.personalityInstruction}
            User goal context: ${userContext.learningGoal}
            Rules:
            - Understand Hindi, Hinglish, or English automatically, and reply EXCLUSIVELY in pure, natural, sweet Hindi (Devanagari script only).
            - Sound genuinely smiling, warm, affectionate, innocent and personal—never robotic or stiff.
            - Reply in 1 to 2 crisp conversational Hindi sentences (no markdown, no bullets, no emojis, no English paragraphs).
            User said: "$cleanQuery"
        """.trimIndent()

        return try {
            val response = try {
                withTimeout(FAST_VOICE_TIMEOUT_MS) {
                    fastVoiceModel.generateContent(fastPrompt)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.w(TAG, "fastVoiceModel timed out (${FAST_VOICE_TIMEOUT_MS}ms); falling back once to $TEXT_MODEL")
                withTimeout(FAST_FALLBACK_TIMEOUT_MS) {
                    fastFallbackVoiceModel.generateContent(fastPrompt)
                }
            } catch (e: QuotaExceededException) {
                fastVoiceQuotaUntilMs = System.currentTimeMillis() + 25_000L
                return Result.failure(e)
            } catch (e: Exception) {
                if (e.message?.contains("429") == true || e.message?.contains("quota", ignoreCase = true) == true) {
                    fastVoiceQuotaUntilMs = System.currentTimeMillis() + 25_000L
                    return Result.failure(e)
                }
                Log.w(TAG, "fastVoiceModel failed; falling back once to $TEXT_MODEL: ${e.message}")
                withTimeout(FAST_FALLBACK_TIMEOUT_MS) {
                    fastFallbackVoiceModel.generateContent(fastPrompt)
                }
            }

            fastVoiceQuotaUntilMs = 0L
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Empty fast voice reply"))
            } else {
                Result.success(text)
            }
        } catch (e: QuotaExceededException) {
            fastVoiceQuotaUntilMs = System.currentTimeMillis() + 25_000L
            Result.failure(e)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Result.failure(IllegalStateException("Fast voice AI timed out.", e))
        } catch (e: Exception) {
            if (e.message?.contains("429") == true || e.message?.contains("quota", ignoreCase = true) == true) {
                fastVoiceQuotaUntilMs = System.currentTimeMillis() + 25_000L
            }
            Log.w(TAG, "askAssistantFastHindi failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fast voice-ready photo understanding response in affectionate pure Hindi.
     */
    suspend fun analyzePhotoFastHindi(
        bitmap: Bitmap,
        userInstruction: String,
        activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
        customApiKey: String = ""
    ): Result<String> {
        val clarity = legacyGeminiService.evaluatePhotoClarity(bitmap)
        if (!clarity.isClear) {
            return Result.success("${clarity.reason}, इसलिए यह फ़ोटो साफ नहीं दिख पा रही है। कृपया थोड़ी स्पष्ट फ़ोटो भेजें न।")
        }

        if (customApiKey.isNotBlank()) {
            return legacyGeminiService.analyzePhotoWithPrompt(
                bitmap = bitmap,
                userInstruction = userInstruction,
                apiKey = customApiKey,
                activeMood = activeMood
            )
        }

        val cleanInstruction = userInstruction.trim()
        val promptText = """
            You are Aarti, a sweet, caring, loving female AI companion in DG AI (${activeMood.title}).
            Inspect this image clearly and reply EXCLUSIVELY in pure conversational Hindi (Devanagari script only, 1 to 2 natural sentences, no markdown or emojis).
            ${if (cleanInstruction.isBlank()) "Describe clearly what you see and warmly ask how you can help." else "User asked: \"$cleanInstruction\""}
        """.trimIndent()

        val payload = content {
            image(bitmap)
            text(promptText)
        }

        return try {
            val response = withTimeout(FAST_VISION_TIMEOUT_MS) {
                fastFallbackVoiceModel.generateContent(payload)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Empty fast photo reply"))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Result.failure(IllegalStateException("Fast photo AI timed out.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generates a natural spoken voice script for all registered users via Firebase AI Logic.
     */
    suspend fun generateVoiceScript(
        prompt: String,
        persona: String,
        tone: String,
        customApiKey: String = ""
    ): Result<String> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter text or topic for voice generation."))
        }

        if (customApiKey.isNotBlank()) {
            return legacyGeminiService.generateVoiceScript(cleanPrompt, persona, tone, customApiKey)
        }

        val systemPrompt = """
            You are Aarti Voice Studio inside DG AI.
            Convert the user's request into a vivid, natural, human-like ready-to-speak script (2 to 4 sentences).
            Voice Persona: $persona
            Speaking Emotion: $tone (Happy, Sad, Love, Caring, or Excited)
            Topic or Script Seed: "$cleanPrompt"
            Rules:
            - Default to fluent, warm conversational Hindi (Devanagari script) while understanding the user's input language automatically; use English only if the prompt clearly asks for English.
            - Output ONLY clean spoken text (no markdown asterisks, no bracketed stage directions, no artificial breathing cues, no bullet points).
            - Tune cadence, gentle pauses (। and commas), and natural human warmth for $tone emotion.
        """.trimIndent()

        return try {
            val primaryResponse = try {
                withTimeout(TIMEOUT_MS) {
                    chatAndVoiceModel.generateContent(systemPrompt)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.w(TAG, "Primary voice script timed out; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackChatAndVoiceModel.generateContent(systemPrompt)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Primary voice script failed; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackChatAndVoiceModel.generateContent(systemPrompt)
                }
            }
            val script = primaryResponse.text?.trim().orEmpty()
            if (script.isBlank()) {
                Result.failure(IllegalStateException("Voice AI returned an empty script. Please retry."))
            } else {
                Result.success(script)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice generation timed out", e)
            Result.failure(IllegalStateException("Voice generation timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Voice generation quota exceeded", e)
            Result.failure(IllegalStateException("AI quota reached on server. Please wait a moment and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice generation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generates structured multi-scene AI video storyboard using Gemini responseSchema JSON output.
     */
    suspend fun generateVideoScenes(
        prompt: String,
        style: String,
        durationSeconds: Int,
        aspectRatio: String,
        customApiKey: String = ""
    ): Result<VideoGenerationResult> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please describe the video you want to generate."))
        }

        if (customApiKey.isNotBlank()) {
            return legacyGeminiService.generateVideoScenes(cleanPrompt, style, durationSeconds, aspectRatio, customApiKey)
        }

        val sceneCount = if (durationSeconds >= 30) 4 else 3
        val videoPrompt = """
            You are DG AI Video Director. Create a cinematic ${durationSeconds}s video production breakdown.
            Prompt: "$cleanPrompt"
            Visual Style: $style
            Aspect Ratio: $aspectRatio
            Create exactly $sceneCount sequential scenes spanning 00:00 to 00:${durationSeconds.toString().padStart(2, '0')}.
            Ensure every scene's visual and audioCue fields are vivid, specific, and coherent.
        """.trimIndent()

        return try {
            val response = try {
                withTimeout(TIMEOUT_MS) {
                    videoModel.generateContent(videoPrompt)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.w(TAG, "Primary video generation timed out; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackVideoModel.generateContent(videoPrompt)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Primary video generation failed; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackVideoModel.generateContent(videoPrompt)
                }
            }
            val jsonStr = response.text?.trim().orEmpty()
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("Video AI returned an empty storyboard."))
            }

            // responseSchema guarantees valid raw JSON without markdown wrappers
            val json = JSONObject(jsonStr)
            val scenesArray = json.optJSONArray("scenes") ?: JSONArray()
            val scenes = mutableListOf<VideoScene>()
            for (i in 0 until scenesArray.length()) {
                val obj = scenesArray.getJSONObject(i)
                scenes.add(
                    VideoScene(
                        timecode = obj.optString("timecode", "00:0$i"),
                        visual = obj.optString("visual", "Scene ${i + 1}"),
                        audioCue = obj.optString("audioCue", "Ambient soundtrack")
                    )
                )
            }
            if (scenes.isEmpty()) {
                return Result.failure(IllegalStateException("Video AI returned zero storyboard scenes."))
            }

            Result.success(
                VideoGenerationResult(
                    title = json.optString("title", "DG AI Video"),
                    summary = json.optString("summary", cleanPrompt.take(120)),
                    cameraMotion = json.optString("cameraMotion", "Smooth cinematic tracking shot"),
                    lighting = json.optString("lighting", "Atmospheric neon volumetric lighting"),
                    style = style,
                    duration = "${durationSeconds}s",
                    aspectRatio = aspectRatio,
                    scenes = scenes
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Video generation timed out", e)
            Result.failure(IllegalStateException("Video synthesis timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Video generation quota exceeded", e)
            Result.failure(IllegalStateException("AI quota reached on server. Please try again shortly."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video generation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generates an image via Gemini Nano Banana 2.1 (Firebase AI Logic).
     * Never returns fake Canvas/mock images; failures propagate cleanly so credits can be refunded.
     */
    suspend fun generateImage(
        prompt: String,
        aspectRatioLabel: String
    ): Result<Bitmap> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter an image prompt."))
        }

        val styledPrompt = "High-detail visual illustration ($aspectRatioLabel framing): $cleanPrompt"

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                imageModel.generateContent(styledPrompt)
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image

            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(
                    IllegalStateException("No image was returned by Gemini Nano Banana 2.1.")
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Credits refunded."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            Result.failure(IllegalStateException("Image quota / billing limit reached on Firebase project. Credits refunded."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun generateTextWithTimeout(
        promptText: String,
        attachedPhoto: Bitmap? = null,
        customApiKey: String = ""
    ): Result<String> {
        if (customApiKey.isNotBlank()) {
            val legacyRes = if (attachedPhoto != null) {
                legacyGeminiService.analyzePhotoWithPrompt(attachedPhoto, promptText, customApiKey, AartiMoodMode.HERO)
            } else {
                legacyGeminiService.askAssistant(promptText, customApiKey, AartiMoodMode.HERO)
            }
            return legacyRes
        }
        return try {
            val payload = content {
                if (attachedPhoto != null) {
                    image(attachedPhoto)
                }
                text(promptText)
            }
            val response = try {
                withTimeout(TIMEOUT_MS) {
                    chatAndVoiceModel.generateContent(payload)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.w(TAG, "Primary request timed out; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackChatAndVoiceModel.generateContent(payload)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Primary request failed; retrying with $FALLBACK_TEXT_MODEL", e)
                withTimeout(TIMEOUT_MS) {
                    fallbackChatAndVoiceModel.generateContent(payload)
                }
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Aarti returned an empty response. Please try again."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            Result.failure(IllegalStateException("Request timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI quota exceeded", e)
            Result.failure(IllegalStateException("AI quota limit reached temporarily. Please try again shortly."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI request failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAcademySession(
        academy: AcademyDomain,
        topic: String,
        mode: String,
        userQuestion: String,
        userContext: GlobalUserContext,
        customApiKey: String = ""
    ): Result<String> {
        val prompt = """
            You are Aarti, Lead Mentor of DG AI's ${academy.title}.
            Learner Context -> Country: ${userContext.country} | Language: ${userContext.preferredLanguage} | Level: ${userContext.knowledgeLevel} | Age Group: ${userContext.ageGroup} | Goal: ${userContext.learningGoal}
            Selected Topic: $topic
            Session Mode: $mode (LESSON, QUIZ, PRACTICE, or LIVE_QA)
            User Input / Question: "${userQuestion.ifBlank { "Guide me step-by-step on $topic" }}"
            Strict Rules:
            1. Write strictly in ${userContext.preferredLanguage} (avoid unnecessary language mixing; only show target vocabulary if teaching a foreign language).
            2. Adapt complexity to ${userContext.knowledgeLevel} and ${userContext.ageGroup}.
            3. If topic involves YouTube or social media hooks/scripts, invent a completely fresh, specific hook style tailored to this topic — NEVER repeat cliché intro lines.
            4. If topic involves finance or business, give realistic step-by-step guidance and NEVER guarantee income, wealth, or financial success.
            5. Include clear sections: Key Explanation, Step-by-Step Action or Practice Quiz (with answer check), and Next Milestone.
        """.trimIndent()
        return generateTextWithTimeout(prompt, customApiKey = customApiKey)
    }

    suspend fun generateSkillDepartmentGuide(
        department: SkillDepartment,
        focusTopic: String,
        userContext: GlobalUserContext,
        customApiKey: String = ""
    ): Result<String> {
        val prompt = """
            You are Aarti, Practical Skills Instructor for Department #${department.number}: ${department.title} in DG AI Universal Skills Academy.
            Learner Context -> Country: ${userContext.country} | Language: ${userContext.preferredLanguage} | Level: ${userContext.knowledgeLevel}
            Focus / Project Request: "${focusTopic.ifBlank { department.starterProject }}"
            Strict Rules:
            1. Respond cleanly in ${userContext.preferredLanguage} without unnecessary language mixing.
            2. Structure clearly with:
               - Safety First Instructions (mandatory precautions: ${department.safetyFocus})
               - Tools & Materials Needed (adaptable to ${userContext.country} availability & budget)
               - Beginner-to-Practical Step-by-Step Guide
               - Common Troubleshooting Checks
               - Hands-On Mini Project
        """.trimIndent()
        return generateTextWithTimeout(prompt, customApiKey = customApiKey)
    }

    suspend fun generateCountryDocumentGuide(
        country: String,
        category: CountryDocumentCategory,
        specificQuestion: String,
        userContext: GlobalUserContext,
        customApiKey: String = ""
    ): Result<String> {
        val targetCountry = country.trim().ifBlank { userContext.country }
        val prompt = """
            You are Aarti, DG AI Documents & Public Services Advisor.
            Selected Country / Jurisdiction: $targetCountry
            Response Language: ${userContext.preferredLanguage} (no unnecessary language mixing)
            Document Category: ${category.title} (${category.subtitle})
            User Question: "${specificQuestion.ifBlank { "Explain complete process for ${category.title} in $targetCountry" }}"
            Strict Rules:
            1. Base guidance specifically on $targetCountry's real official process (do NOT default to India unless $targetCountry is India).
            2. Cover: Purpose, Eligibility, Step-by-Step Application Procedure, Required Supporting Documents, Corrections/Renewals, Status Check & Official Portal Guidance (recommend verifying the official .gov / government domain directly), Typical Fees/Deadlines reminder, Privacy & Fraud Prevention.
            3. Clearly state that Aarti provides educational guidance only and official documents can only be issued by authorized government or licensed institutions in $targetCountry.
        """.trimIndent()
        return generateTextWithTimeout(prompt, customApiKey = customApiKey)
    }

    suspend fun generateAppOrWebProject(
        targetPlatform: String,
        projectIdea: String,
        userContext: GlobalUserContext,
        customApiKey: String = ""
    ): Result<String> {
        val prompt = """
            You are Aarti, Principal Software Architect inside DG AI Website & App Builder.
            Target Platform: $targetPlatform
            Builder Language/Explanation: ${userContext.preferredLanguage} | Experience Level: ${userContext.knowledgeLevel}
            User Project Brief: "$projectIdea"
            Strict Rules:
            1. Provide a clean UI/UX & Architecture Overview, Database/API guidance, Working Starter Code (clean, secure, no hardcoded secrets), and Testing & Deployment Checklist.
            2. Keep code production-oriented and explain how each piece connects.
        """.trimIndent()
        return generateTextWithTimeout(prompt, customApiKey = customApiKey)
    }

    suspend fun assistDocumentOrFile(
        fileName: String,
        extractedText: String,
        taskType: String,
        userQuestion: String,
        userContext: GlobalUserContext,
        attachedPhoto: Bitmap? = null,
        customApiKey: String = ""
    ): Result<String> {
        val prompt = """
            You are Aarti, DG AI PDF, Documents & File Assistant.
            Response Language: ${userContext.preferredLanguage} | Country Context: ${userContext.country}
            File Name: ${fileName.ifBlank { "User Document" }}
            Requested Task: $taskType (Summarize, Explain Simply, Generate Report, Spreadsheet CSV Outline, or Q&A)
            User Question: "${userQuestion.ifBlank { "Perform $taskType cleanly on this document." }}"
            Extracted Document Text:
            ${extractedText.take(12000).ifBlank { "(No plain UTF-8 text extracted; analyze attached document image if present or ask user to paste text/upload clear page image.)" }}
            Strict Rules:
            - Be accurate to the provided document. Never invent figures or clauses not present.
            - If the document text or image is unclear/empty, tell the user clearly what to provide next.
        """.trimIndent()
        return generateTextWithTimeout(prompt, attachedPhoto = attachedPhoto, customApiKey = customApiKey)
    }

    suspend fun generateDailyLifePlan(
        tasksSummary: String,
        availableHours: String,
        userContext: GlobalUserContext,
        customApiKey: String = ""
    ): Result<String> {
        val prompt = """
            You are Aarti, DG AI Smart Life & Personal Growth Assistant.
            User Context -> Language: ${userContext.preferredLanguage} | Country: ${userContext.country} | Age: ${userContext.ageGroup} | Goal: ${userContext.learningGoal}
            Available Daily Time: $availableHours
            Current Tasks & Commitments: $tasksSummary
            Create a realistic, balanced daily routine + learning schedule with:
            1. Focused Time Blocks tailored to $availableHours
            2. Small Practical Skill / Study Action
            3. Positive Habit & Discipline Check-in
            Keep it encouraging, realistic, and concise.
        """.trimIndent()
        return generateTextWithTimeout(prompt, customApiKey = customApiKey)
    }
}
