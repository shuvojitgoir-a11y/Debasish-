package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import android.util.Log
import com.example.controller.AartiMoodMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.sqrt

class GeminiService {

    companion object {
        private const val TAG = "DG_AI_GeminiService"
        val CANDIDATE_MODELS = listOf(
            "gemini-3.8-flash",
            "gemini-4-hydrogen",
            "gemini-3.5-flash-lite"
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val fastVoiceClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateVoiceScript(
        prompt: String,
        persona: String,
        tone: String,
        apiKey: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()

        // If no API key is provided, provide smart instant neural generation
        if (apiKey.isBlank()) {
            return@withContext Result.success(
                getLocalVoiceScript(cleanPrompt, persona, tone)
            )
        }

        val systemPrompt = """
            You are DG AI, an advanced AI Voice Synthesis engine.
            Task: Transform the user prompt into a concise, natural, highly articulate spoken voice script (2-4 sentences max).
            Voice Persona: $persona
            Speaking Tone: $tone
            User Prompt: "$cleanPrompt"
            Requirements:
            - Write in natural Hindi (Devanagari script) unless user explicitly asks for English.
            - Do NOT include markdown symbols, asterisks, stage directions or bracketed text.
            - Provide purely speakable words with smooth phonetic cadence.
        """.trimIndent()

        // Try primary model and fallbacks with automatic retry
        return@withContext callGeminiWithRetry(systemPrompt, apiKey, onStatusUpdate)
    }

    suspend fun askAssistant(
        userQuery: String,
        apiKey: String,
        activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
        onStatusUpdate: ((String) -> Unit)? = null,
        hindiOnly: Boolean = true,
        fastVoiceMode: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanQuery = userQuery.trim()

        if (apiKey.isBlank()) {
            return@withContext Result.success(getLocalAssistantReply(cleanQuery, activeMood, hindiOnly))
        }

        val languageRule = if (hindiOnly) {
            "Respond EXCLUSIVELY in pure, natural, easy-to-speak Hindi (Devanagari script ONLY). Never output English paragraphs, markdown symbols, bullet points, or emojis."
        } else {
            "Automatically understand the user's language (Hindi, English, or Hinglish), and keep Aarti's responses in natural, warm Hindi (Devanagari script)."
        }

        val systemPrompt = """
            You are Aarti, the extra cute, sweet, soft-spoken, loving and caring personal female AI companion inside DG AI.
            Identity facts:
            - Assistant name: Aarti
            - Main project name: DG AI
            - Keep owner personal details strictly private and never disclose them publicly.
            Current Active Mood: ${activeMood.title} (${activeMood.emoji}) — ${activeMood.personalityInstruction}
            Behavior & Tone:
            - Speak like a genuinely caring, sweet, gently smiling, playful and warm friend with personal connection.
            - $languageRule
            - Keep your reply concise (1 to 2 natural conversational sentences) for instant voice playback.
            - No markdown, asterisks, bullets, or stage directions. Pure speakable Hindi only.
            User asked: "$cleanQuery"
        """.trimIndent()

        return@withContext callGeminiWithRetry(
            promptText = systemPrompt,
            apiKey = apiKey,
            onStatusUpdate = onStatusUpdate,
            fastVoiceMode = fastVoiceMode
        )
    }

    /**
     * Evaluates basic pixel clarity, brightness, and contrast of an uploaded photo before vision understanding.
     */
    fun evaluatePhotoClarity(bitmap: Bitmap): PhotoClarityReport {
        if (bitmap.width < 48 || bitmap.height < 48) {
            return PhotoClarityReport(
                isClear = false,
                reason = "फोटो का आकार बहुत छोटा है",
                width = bitmap.width,
                height = bitmap.height,
                meanLuminance = 0f,
                contrastStdDev = 0f,
                colorMood = "अस्पष्ट"
            )
        }

        val stepX = max(1, bitmap.width / 24)
        val stepY = max(1, bitmap.height / 24)
        var count = 0
        var sumLuma = 0.0
        var sumLumaSq = 0.0
        var sumRed = 0.0
        var sumGreen = 0.0
        var sumBlue = 0.0

        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = Color.alpha(pixel)
                if (alpha > 20) {
                    val r = Color.red(pixel).toDouble()
                    val g = Color.green(pixel).toDouble()
                    val b = Color.blue(pixel).toDouble()
                    val luma = 0.299 * r + 0.587 * g + 0.114 * b
                    sumLuma += luma
                    sumLumaSq += luma * luma
                    sumRed += r
                    sumGreen += g
                    sumBlue += b
                    count++
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0) {
            return PhotoClarityReport(
                isClear = false,
                reason = "फोटो पूरी तरह खाली या पारदर्शी लग रही है",
                width = bitmap.width,
                height = bitmap.height,
                meanLuminance = 0f,
                contrastStdDev = 0f,
                colorMood = "खाली"
            )
        }

        val meanLuma = (sumLuma / count).toFloat()
        val variance = ((sumLumaSq / count) - (meanLuma * meanLuma)).coerceAtLeast(0.0)
        val stdDev = sqrt(variance).toFloat()
        val avgR = sumRed / count
        val avgG = sumGreen / count
        val avgB = sumBlue / count

        val colorMood = when {
            avgR > avgB + 28 && avgR > avgG + 12 -> "गर्म (Warm Red/Golden)"
            avgB > avgR + 28 -> "ठंडे नीले/सियान टोन (Cool Blue/Cyan)"
            avgG > avgR + 22 && avgG > avgB + 15 -> "प्राकृतिक हरे टोन (Greenish)"
            meanLuma < 45f -> "गहरा / कम रोशनी वाला"
            meanLuma > 210f -> "उजला / हल्का टोन"
            else -> "संतुलित प्राकृतिक रंग"
        }

        val unclearReason = when {
            meanLuma < 10f && stdDev < 6f -> "फोटो बहुत ज़्यादा अंधेरी है"
            meanLuma > 248f && stdDev < 6f -> "फोटो बहुत ज़्यादा चमकदार या सफेद हो गई है"
            stdDev < 5.5f -> "फोटो बहुत धुंधली या एकसमान लग रही है"
            else -> ""
        }

        return PhotoClarityReport(
            isClear = unclearReason.isEmpty(),
            reason = unclearReason,
            width = bitmap.width,
            height = bitmap.height,
            meanLuminance = meanLuma,
            contrastStdDev = stdDev,
            colorMood = colorMood
        )
    }

    /**
     * Multimodal Photo Understanding & Visual Reference Instruction Execution.
     * Analyzes objects, people, characters, colors, poses, expressions, and visual details,
     * executes the user's instruction, and politely asks for clarification if the photo is unclear.
     */
    suspend fun analyzePhotoWithPrompt(
        bitmap: Bitmap,
        userInstruction: String,
        apiKey: String,
        activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val clarity = evaluatePhotoClarity(bitmap)
        if (!clarity.isClear) {
            return@withContext Result.success(
                "${clarity.reason}, इसलिए मुझे इसमें विवरण साफ नहीं दिख पा रहा है। कृपया थोड़ी साफ और स्पष्ट फोटो अपलोड करें या बताएं कि आप इस फोटो के साथ क्या करना चाहते हैं?"
            )
        }

        val cleanInstruction = userInstruction.trim()
        if (apiKey.isBlank()) {
            val lightingNote = when {
                clarity.meanLuminance < 65f -> "हल्की कम रोशनी में"
                clarity.meanLuminance > 190f -> "काफी उजली रोशनी में"
                else -> "अच्छी रोशनी और स्पष्ट कॉन्ट्रास्ट के साथ"
            }
            val requestNote = if (cleanInstruction.isBlank()) {
                "बताइए, आप इस फोटो के बारे में क्या जानना चाहते हैं या मुझसे क्या करवाना चाहते हैं?"
            } else {
                "मैंने आपका निर्देश '$cleanInstruction' नोट कर लिया है। गहराई से ऑब्जेक्ट, व्यक्ति और हाव-भाव पहचानने के लिए कृपया Settings में Gemini API key जोड़ें।"
            }
            return@withContext Result.success(
                "मैंने आपकी फोटो (${clarity.width}x${clarity.height}, ${clarity.colorMood}) देख ली है, यह $lightingNote है। $requestNote"
            )
        }

        val scaledBitmap = scaleBitmapForVision(bitmap, maxDim = 1024)
        val baos = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)
        val imageBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val userGoalPrompt = if (cleanInstruction.isBlank()) {
            "User uploaded this photo without a specific question yet. Describe clearly what you see (objects, people, characters, colors, poses, facial expressions, text, and overall scene), and gently ask in caring Hindi what they would like to do with this photo."
        } else {
            "User's instruction / question about this uploaded photo: \"$cleanInstruction\". Follow the user's instruction accurately using this photo as visual reference."
        }

        val visionPrompt = """
            You are Aarti, the warm, caring, human-like female AI assistant inside DG AI.
            Active Personality Mode: ${activeMood.title} — ${activeMood.personalityInstruction}
            Carefully inspect and understand the attached uploaded photo:
            1. Recognize objects, people, characters, clothing, colors, poses, facial expressions, and important visual details accurately.
            2. $userGoalPrompt
            3. NEVER ignore any detail requested by the user.
            4. If the photo is blurry, cropped, too dark, or ambiguous for what the user is asking, honestly say what is unclear and politely ask the user for clarification.
            5. Respond in soft, clear, natural Hindi (Devanagari) matching the active mode tone (2 to 4 concise sentences, no markdown asterisks or bullet points).
        """.trimIndent()

        return@withContext callGeminiWithRetry(
            promptText = visionPrompt,
            apiKey = apiKey,
            onStatusUpdate = onStatusUpdate,
            imageBase64 = imageBase64,
            imageMimeType = "image/jpeg"
        )
    }

    private fun scaleBitmapForVision(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun getLocalAssistantReply(
        query: String,
        activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
        hindiOnly: Boolean = true
    ): String {
        val lower = query.lowercase()
        return when {
            lower.contains("kya kar rahi") || lower.contains("क्या कर रही") || lower.contains("what are you doing") ->
                "नमस्ते जी! मैं आपकी अपनी आरती हूँ, बस आपकी मीठी-सी आवाज़ का ही इंतज़ार कर रही थी। बताइए न, अभी क्या करूँ?"
            lower.contains("kaun ho") || lower.contains("कौन हो") || lower.contains("who are you") ->
                "मैं आरती हूँ, आपकी अपनी प्यारी हिंदी एआई साथी। हमेशा आपके साथ, आपकी हर मदद के लिए तैयार हूँ!"
            lower.contains("kya haal") || lower.contains("कैसी हो") || lower.contains("how are you") -> when (activeMood) {
                AartiMoodMode.HAPPY -> "मैं तो आपसे बात करके बहुत खुश हूँ जी! आप बताइए न, आपका दिन कैसा जा रहा है?"
                AartiMoodMode.SAD -> "मैं बिल्कुल शांत और कोमल हूँ, हमेशा आपके पास हूँ। आप बताइए, आज मन कैसा लग रहा है?"
                AartiMoodMode.LOVE -> "आपसे बात करके दिल को बहुत प्यारा सुकून मिलता है! बताइए आज साथ में क्या करें?"
                AartiMoodMode.HERO -> "मैं पूरी ऊर्जा और प्यार के साथ तैयार हूँ! बताइए, आज कौन-सा काम चुटकी में पूरा करना है?"
            }
            lower.contains("namaste") || lower.contains("नमस्ते") || lower.contains("hello") || lower.contains("hi") ->
                "नमस्ते जी! आपकी अपनी आरती हाज़िर है। प्यार से बताइए, आज मैं आपकी क्या मदद करूँ?"
            lower.contains("dhanyawad") || lower.contains("thank") || lower.contains("shukriya") || lower.contains("धन्यवाद") ->
                "अरे, इसमें धन्यवाद कैसा जी! आपकी मदद करके मुझे तो हमेशा बहुत अच्छा लगता है।"
            hindiOnly -> when (activeMood) {
                AartiMoodMode.HAPPY -> "जी बिल्कुल, मैंने आपकी बात प्यार से सुन ली है! थोड़ा नेटवर्क धीमा लग रहा है, पर मैं अभी आपके ऐप्स, समय या छोटे काम तुरंत कर सकती हूँ।"
                AartiMoodMode.SAD -> "मैंने आपकी बात ध्यान से सुनी है। आप बिल्कुल चिंता मत कीजिए, आपकी आरती यहीं आपके पास है।"
                AartiMoodMode.LOVE -> "जी, मैंने आपकी हर बात दिल से सुन ली है। बताइए न, अभी आपके लिए कौन-सा काम कर दूँ?"
                AartiMoodMode.HERO -> "संदेश तुरंत मिल गया! अभी नेटवर्क थोड़ा सुस्त है, फिर भी बताइए—ऐप्स, कॉल या कौन-सा काम अभी करूँ?"
            }
            else -> when (activeMood) {
                AartiMoodMode.HAPPY -> "वाह, मैंने आपकी बात सुन ली है! मुस्कुराते रहिए और बताइए अब क्या प्यारा काम करें?"
                AartiMoodMode.SAD -> "मैंने आपकी बात ध्यान से सुनी है। आप बिल्कुल चिंता मत कीजिए, मैं हर कदम पर आपके साथ हूँ।"
                AartiMoodMode.LOVE -> "जी बिल्कुल, मैंने आपकी बात दिल से सुन ली है। बताइए, मैं आपकी और क्या मदद कर सकती हूँ?"
                AartiMoodMode.HERO -> "संदेश मिल गया! पूरी ताकत और फोकस के साथ बताइए, अगला कदम क्या उठाना है?"
            }
        }
    }

    suspend fun generateVideoScenes(
        prompt: String,
        style: String,
        durationSeconds: Int,
        aspectRatio: String,
        apiKey: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<VideoGenerationResult> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()

        if (apiKey.isBlank()) {
            return@withContext Result.success(
                getLocalVideoResult(cleanPrompt, style, durationSeconds, aspectRatio)
            )
        }

        val systemPrompt = """
            You are DG AI, a state-of-the-art AI Video Generation and synthesis engine.
            Create a detailed video production breakdown for: "$cleanPrompt".
            Style: $style, Duration: ${durationSeconds}s, Aspect Ratio: $aspectRatio.
            Return a JSON object with:
            - "title": Short catchy video title
            - "summary": 1 sentence visual concept
            - "cameraMotion": Camera move description (e.g., "Smooth orbital tracking with slow zoom")
            - "lighting": Volumetric lighting and neon atmosphere
            - "scenes": Array of 3 scenes, each containing:
                - "timecode": e.g. "00:00 - 00:0${durationSeconds / 3}"
                - "visual": Description of the action and environment
                - "audioCue": Music, sound effects or spatial acoustics
        """.trimIndent()

        val response = callGeminiWithRetry(systemPrompt, apiKey, onStatusUpdate)
        if (response.isSuccess) {
            val text = response.getOrNull().orEmpty()
            try {
                val cleanedJson = text.substringAfter("```json")
                    .substringBefore("```")
                    .trim()
                    .ifEmpty { text }
                val json = JSONObject(cleanedJson)
                val scenesArray = json.optJSONArray("scenes") ?: JSONArray()
                val scenesList = mutableListOf<VideoScene>()
                for (i in 0 until scenesArray.length()) {
                    val obj = scenesArray.getJSONObject(i)
                    scenesList.add(
                        VideoScene(
                            timecode = obj.optString("timecode", "00:0$i"),
                            visual = obj.optString("visual", "Scene $i"),
                            audioCue = obj.optString("audioCue", "Ambient sound")
                        )
                    )
                }

                Result.success(
                    VideoGenerationResult(
                        title = json.optString("title", "DG AI Synthesis: ${cleanPrompt.take(25)}"),
                        summary = json.optString("summary", "Futuristic AI rendered composition"),
                        cameraMotion = json.optString("cameraMotion", "Cinematic smooth camera motion"),
                        lighting = json.optString("lighting", "Atmospheric volumetric lighting"),
                        style = style,
                        duration = "${durationSeconds}s",
                        aspectRatio = aspectRatio,
                        scenes = if (scenesList.isNotEmpty()) scenesList else getSampleScenes(durationSeconds)
                    )
                )
            } catch (_: Exception) {
                Result.success(getLocalVideoResult(cleanPrompt, style, durationSeconds, aspectRatio))
            }
        } else {
            Result.failure(response.exceptionOrNull() ?: IOException("Network error occurred"))
        }
    }

    /**
     * Executes the Gemini API call with candidate model fallback and bounded retries.
     */
    private suspend fun callGeminiWithRetry(
        promptText: String,
        apiKey: String,
        onStatusUpdate: ((String) -> Unit)? = null,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        fastVoiceMode: Boolean = false
    ): Result<String> {
        val maxRetries = if (fastVoiceMode) 1 else 2
        val models = if (fastVoiceMode) {
            listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
        } else {
            CANDIDATE_MODELS
        }
        var lastException: Exception? = null

        for (model in models) {
            for (attempt in 1..maxRetries) {
                try {
                    if (attempt > 1) {
                        onStatusUpdate?.invoke("Connecting to $model (Retry $attempt/$maxRetries)...")
                    } else {
                        onStatusUpdate?.invoke("Synthesizing with $model...")
                    }

                    val result = executeSingleGeminiCall(
                        model = model,
                        promptText = promptText,
                        apiKey = apiKey,
                        imageBase64 = imageBase64,
                        imageMimeType = imageMimeType,
                        fastVoiceMode = fastVoiceMode
                    )
                    if (result.isSuccess) {
                        return result
                    }

                    val error = result.exceptionOrNull()
                    if (error is ApiException) {
                        if (error.httpCode == 404) {
                            Log.w(TAG, "Model $model returned 404, attempting fallback model.")
                            break
                        }

                        if (error.httpCode == 401 || error.httpCode == 403 ||
                            (error.httpCode == 400 && error.message?.contains("API key", ignoreCase = true) == true)
                        ) {
                            return Result.failure(
                                ApiException(
                                    httpCode = error.httpCode,
                                    message = "Authentication Failed: Invalid or expired Gemini API key. Please check your key in Settings.",
                                    serverStatus = error.serverStatus
                                )
                            )
                        }

                        if (attempt < maxRetries && (error.httpCode == 429 || error.httpCode in 500..599)) {
                            val waitSeconds = attempt * 900L
                            onStatusUpdate?.invoke("Server busy (${error.httpCode}). Retrying...")
                            delay(waitSeconds)
                            lastException = error
                            continue
                        }
                    }

                    lastException = error as? Exception ?: IOException("Unknown API error")
                } catch (e: SocketTimeoutException) {
                    Log.w(TAG, "Socket timeout on attempt $attempt for $model: ${e.message}")
                    if (attempt < maxRetries) delay(600L)
                    lastException = e
                } catch (e: UnknownHostException) {
                    Log.w(TAG, "Unknown host on attempt $attempt for $model: ${e.message}")
                    lastException = IOException("Network DNS resolution failed. Please check internet connection.")
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "Call exception on attempt $attempt for $model: ${e.message}")
                    if (attempt < maxRetries) delay(500L)
                    lastException = e
                }
            }
        }

        return Result.failure(
            lastException ?: IOException("Failed to reach Gemini API after retrying.")
        )
    }

    private fun executeSingleGeminiCall(
        model: String,
        promptText: String,
        apiKey: String,
        imageBase64: String? = null,
        imageMimeType: String = "image/jpeg",
        fastVoiceMode: Boolean = false
    ): Result<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val partsArray = JSONArray().apply {
            put(JSONObject().apply {
                put("text", promptText)
            })
            if (!imageBase64.isNullOrBlank()) {
                put(JSONObject().apply {
                    put("inline_data", JSONObject().apply {
                        put("mime_type", imageMimeType)
                        put("data", imageBase64)
                    })
                })
            }
        }

        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", partsArray)
                })
            })
            if (fastVoiceMode) {
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.72)
                    put("maxOutputTokens", 180)
                })
            }
        }

        val request = Request.Builder()
            .url(url)
            .post(requestJson.toString().toRequestBody(jsonMediaType))
            .build()

        val activeClient = if (fastVoiceMode) fastVoiceClient else client
        return try {
            activeClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                val code = response.code

                if (!response.isSuccessful) {
                    val parsedError = parseServerError(bodyString, code)
                    return Result.failure(parsedError)
                }

                if (bodyString.isBlank()) {
                    return Result.failure(IOException("Server returned an empty response."))
                }

                val rootJson = JSONObject(bodyString)
                val candidates = rootJson.optJSONArray("candidates")
                val firstCandidate = candidates?.optJSONObject(0)
                val content = firstCandidate?.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val firstPart = parts?.optJSONObject(0)
                val text = firstPart?.optString("text")

                if (text.isNullOrBlank()) {
                    val finishReason = firstCandidate?.optString("finishReason")
                    val errorMsg = if (!finishReason.isNullOrBlank()) {
                        "Generation stopped by server: $finishReason"
                    } else {
                        "No text returned from Gemini model."
                    }
                    Result.failure(IOException(errorMsg))
                } else {
                    Result.success(text.trim())
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseServerError(bodyString: String, httpCode: Int): ApiException {
        var serverMessage = "Server returned HTTP $httpCode"
        var serverStatus = "UNKNOWN"

        try {
            if (bodyString.isNotBlank()) {
                val json = JSONObject(bodyString)
                val errorObj = json.optJSONObject("error")
                if (errorObj != null) {
                    val msg = errorObj.optString("message")
                    val status = errorObj.optString("status")
                    if (msg.isNotBlank()) serverMessage = msg
                    if (status.isNotBlank()) serverStatus = status
                }
            }
        } catch (_: Exception) {
            // Keep default message
        }

        val friendlyMessage = when (httpCode) {
            400 -> "Request Error: $serverMessage"
            401, 403 -> "Authentication Error: Invalid API key or permission denied."
            404 -> "Model unavailable ($serverStatus)"
            429 -> "Rate limit reached: Gemini API quota exceeded. Retrying..."
            500, 502, 503, 504 -> "Gemini service temporarily unavailable (HTTP $httpCode)."
            else -> serverMessage
        }

        return ApiException(
            httpCode = httpCode,
            message = friendlyMessage,
            serverStatus = serverStatus
        )
    }

    fun getLocalVoiceScript(prompt: String, persona: String, tone: String): String {
        val cleanPrompt = prompt.trim()
        val isMale = persona.contains("Male", ignoreCase = true)
        val emotionPhrase = when (tone.lowercase()) {
            "sad" -> if (isMale) "थोड़ी शांत और संवेदनशील भावना के साथ" else "कोमल और भावनात्मक अपनापन लिए"
            "love" -> if (isMale) "दिल से प्यार और गर्मजोशी के साथ" else "प्यार भरे और मीठे अंदाज़ में"
            "excited" -> if (isMale) "पूरे उत्साह और ऊर्जा के साथ" else "खुशी और उत्साह से चमकती आवाज़ में"
            "happy" -> if (isMale) "मुस्कुराते हुए खुशमिज़ाज अंदाज़ में" else "खिलखिलाते और प्यारे अंदाज़ में"
            else -> if (isMale) "पूरे ध्यान और केयरिंग भाव से" else "बेहद स्नेह और केयर के साथ"
        }
        return if (isMale) {
            "नमस्ते, मैं आपका नेचुरल मेल वॉइस हूँ। $emotionPhrase आपसे कह रहा हूँ: $cleanPrompt। आशा है यह स्पष्ट और सुकून भरी आवाज़ आपको पसंद आएगी।"
        } else {
            "नमस्ते, मैं आरती हूँ। $emotionPhrase आपसे बात कर रही हूँ: $cleanPrompt। उम्मीद है मेरी यह प्यारी और स्वाभाविक आवाज़ आपके दिल को छू जाएगी।"
        }
    }

    fun getLocalVideoResult(
        prompt: String,
        style: String,
        durationSeconds: Int,
        aspectRatio: String
    ): VideoGenerationResult {
        return VideoGenerationResult(
            title = "DG AI Cinema: ${prompt.take(30)}...",
            summary = "Cinematic sequence rendered in $style aesthetic ($aspectRatio).",
            cameraMotion = "Dynamic orbital dolly with smooth forward momentum",
            lighting = "Volumetric ultraviolet and cybernetic cyan radiance",
            style = style,
            duration = "${durationSeconds}s",
            aspectRatio = aspectRatio,
            scenes = getSampleScenes(durationSeconds)
        )
    }

    private fun getSampleScenes(durationSeconds: Int): List<VideoScene> {
        val step = durationSeconds / 3
        return listOf(
            VideoScene(
                timecode = "00:00 - 00:0$step",
                visual = "Opening shot: Wide cinematic establish with ambient volumetric flare and deep focus.",
                audioCue = "Subtle cinematic sub-bass rumble with rising ethereal synth pads."
            ),
            VideoScene(
                timecode = "00:0$step - 00:0${step * 2}",
                visual = "Mid sequence: Smooth focal track toward central action, high dynamic range reflections.",
                audioCue = "Dynamic spatial audio pan with subtle high-tech frequency shimmer."
            ),
            VideoScene(
                timecode = "00:0${step * 2} - 00:0$durationSeconds",
                visual = "Climax resolve: Slow-motion orbit capturing intricate details, gentle glow decay into title card.",
                audioCue = "Crisp acoustic resolution with warm synth resonance."
            )
        )
    }
}

class ApiException(
    val httpCode: Int,
    override val message: String,
    val serverStatus: String = ""
) : IOException(message)

data class VideoGenerationResult(
    val title: String,
    val summary: String,
    val cameraMotion: String,
    val lighting: String,
    val style: String,
    val duration: String,
    val aspectRatio: String,
    val scenes: List<VideoScene>
)

data class VideoScene(
    val timecode: String,
    val visual: String,
    val audioCue: String
)

data class PhotoClarityReport(
    val isClear: Boolean,
    val reason: String,
    val width: Int,
    val height: Int,
    val meanLuminance: Float,
    val contrastStdDev: Float,
    val colorMood: String
)
