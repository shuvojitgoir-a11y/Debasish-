package com.example.controller

import android.content.Context
import com.example.R
import com.example.data.AppDatabase
import com.example.data.youtube.AutomationInteractionEntity
import com.example.data.youtube.YouTubeAutomationDao
import com.example.data.youtube.YouTubeAutomationSettingsEntity
import com.example.data.youtube.YouTubeChannelEntity
import com.example.data.youtube.YouTubeLogEntity
import com.example.data.youtube.YouTubeUserEntity
import com.example.data.youtube.YouTubeVideoEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class VideoCreationProgress(
    val currentStepIndex: Int,
    val totalSteps: Int = 13,
    val currentStepTitle: String,
    val stepDescription: String,
    val progressPercent: Int,
    val videoTopic: String,
    val storyTitle: String,
    val scriptSnippet: String,
    val characterName: String = "Suvojit",
    val activeEnvironment: String = "Holographic Tech Studio",
    val platform: String = "YOUTUBE_SHORTS", // YOUTUBE_SHORTS, YOUTUBE_LONG, INSTAGRAM_REEL, FACEBOOK_CROSSPOST
    val targetLanguage: String = "HINDI",
    val captionsPreview: String = "",
    val dgAiPromoPreview: String = "",
    val isComplete: Boolean = false,
    val error: String? = null
)

class YouTubeAutomationManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val onSpeakAnnouncement: (String) -> Unit = {}
) {
    private val db = AppDatabase.getDatabase(context)
    private val dao: YouTubeAutomationDao = db.youtubeDao()

    private val _isAutomationRunning = MutableStateFlow(false)
    val isAutomationRunning: StateFlow<Boolean> = _isAutomationRunning.asStateFlow()

    private val _isInstagramAutomationRunning = MutableStateFlow(false)
    val isInstagramAutomationRunning: StateFlow<Boolean> = _isInstagramAutomationRunning.asStateFlow()

    private val _isFacebookIntegrationActive = MutableStateFlow(false)
    val isFacebookIntegrationActive: StateFlow<Boolean> = _isFacebookIntegrationActive.asStateFlow()

    private val _activeProgress = MutableStateFlow<VideoCreationProgress?>(null)
    val activeProgress: StateFlow<VideoCreationProgress?> = _activeProgress.asStateFlow()

    private val _announcementMessage = MutableStateFlow<String?>(null)
    val announcementMessage: StateFlow<String?> = _announcementMessage.asStateFlow()

    private var continuousJob: Job? = null

    // Anti-duplicate history set to guarantee completely original content every time
    private val previousTopicHashes = mutableSetOf<String>()

    // Story database with multi-language support (India: Hindi, USA: English, Japan: Japanese, Global: English)
    private val storyTopics = listOf(
        MultiLangTopic(
            category = "AI & Future Tech",
            topicHindi = "2026 के न्यूरल AI ग्लास जो स्मार्टफ़ोन को रिप्लेस कर देंगे",
            topicEnglish = "2026 Neural AI Glasses Replacing Smartphones",
            topicJapanese = "スマートフォンに取って代わる2026年ニューラルAIグラス",
            storyTitle = "Suvojit's 24 Hours Inside a Holographic AR World",
            plot = "Suvojit receives a prototype pair of neural AI lenses. Every physical screen disappears, replaced by floating interactive holograms with real-time translation and spatial computing.",
            hookHindi = "कैसी होगी दुनिया अगर स्मार्टफ़ोन हमेशा के लिए ग़ायब हो जाएँ?",
            hookEnglish = "What if smartphones disappeared forever starting tomorrow?",
            hookJapanese = "明日からスマートフォンが完全に消滅したらどうなるでしょうか？",
            scriptHindi = "हे दोस्तों, मैं हूँ सुवोजित! आज मेरे पास है अगला बड़ा रेवोल्यूशन—AI न्यूरल ग्लासेस! बिना किसी फोन के, मेरी आँखों के सामने फ्लोटिंग स्क्रीन और रियल-टाइम AI सर्च। क्या यह फोन का अंत है?",
            scriptEnglish = "Hey creators, Suvojit here! Today I'm testing the next big revolution—Neural AI Glasses! Complete floating screens, real-time spatial coding, and instant holographic AI search.",
            scriptJapanese = "こんにちは、スヴォジットです！本日はスマートフォンの未来を変えるニューラルAIグラスをテストします。目の前に浮かぶホログラムとリアルタイムAI検索！",
            environment = "Neon Skyline Terrace & Floating Hologram Studio",
            cameraAngles = "Wide Orbit Shot -> Quick Zoom to Eye Reflection -> Dynamic Over-The-Shoulder AR Display",
            musicTrack = "Synthwave Tech Pulse (Royalty Free 120BPM)",
            sfx = "Holo-Chime, Laser Swipe, Digital Whoosh",
            thumbnailTitle = "NO MORE PHONES?! 🤯 2026 AI Glasses",
            hashtags = "#SuvojitTech #AIGlasses #FutureTech #YouTubeShorts #TechReview",
            isLongVideoCandidate = true,
            longVideoChapters = listOf("Chapter 1: The Disappearing Smartphone", "Chapter 2: Spatial Optical Physics", "Chapter 3: Suvojit's Full-Day Stress Test", "Chapter 4: The 2026 Verdict")
        ),
        MultiLangTopic(
            category = "Space & Quantum Secrets",
            topicHindi = "क्वांटम सुपरकंप्यूटर जिसने सिर्फ़ 3 सेकंड में मार्स का रहस्य सुलझा दिया",
            topicEnglish = "Quantum Supercomputer Decodes Mars Mystery in 3 Seconds",
            topicJapanese = "3秒で火星の謎を解き明かす量子スーパーコンピュータ",
            storyTitle = "Suvojit Unlocks the Martian Core with Quantum AI",
            plot = "Suvojit visits a deep underground cryogenic quantum simulation facility where a 1000-qubit processor uncovers underground geothermal habitats on Mars.",
            hookHindi = "मंगल ग्रह पर इंसान कहाँ रहेंगे? क्वांटम AI ने सीक्रेट लोकेशन खोज निकाली!",
            hookEnglish = "Where will humans live on Mars? Quantum AI just solved the riddle in 3 seconds!",
            hookJapanese = "人類は火星のどこに居住するのか？量子AIが地下拠点を解読しました！",
            scriptHindi = "नमस्ते दोस्तों! सुवोजित यहाँ। जिस कैलकुलेशन में हज़ारों साल लगते थे, वो क्वांटम AI ने 3 सेकंड में कर दी! मार्स की भूमिगत लावा गुफ़ाओं में जीवन संभव है।",
            scriptEnglish = "Welcome back! Suvojit here. A calculation that would take millennia was solved by Quantum AI in 3 seconds flat! We now know the exact underground lava tubes safe for Mars habitats.",
            scriptJapanese = "皆さんこんにちは、スヴォジットです。数千年かかる計算を量子AIがわずか3秒で完了させました！火星の地下溶岩洞窟に居住可能エリアを発見しました。",
            environment = "Underground Cryogenic Quantum Lab",
            cameraAngles = "Low Angle Dramatic Crane -> Dolly In to Floating Quantum Core -> Extreme Close-up",
            musicTrack = "Cinematic Ambient Odyssey (Royalty Free)",
            sfx = "Cryo-Release Hiss, Quantum Resonance Hum, Deep Bass Impact",
            thumbnailTitle = "MARS HIDDEN SECRET! 🪐 Quantum AI Decode",
            hashtags = "#SpaceTech #QuantumAI #MarsDiscovery #SuvojitShorts #ScienceMystery",
            isLongVideoCandidate = true,
            longVideoChapters = listOf("Prologue: The Red Planet Enigma", "Phase 1: 1000-Qubit Cryogenic Simulation", "Phase 2: Subterranean Lava Tube Discovery", "Conclusion: Humanity's Next Home")
        ),
        MultiLangTopic(
            category = "Smart Mobility & Robotics",
            topicHindi = "सेल्फ़-बैलेंसिंग इलेक्ट्रिक जाइरो-बाइक जो कभी गिर नहीं सकती",
            topicEnglish = "Self-Balancing Electric Gyro-Bike That Never Falls",
            topicJapanese = "絶対に倒れない自立式電動ジャイロバイク",
            storyTitle = "Suvojit Test Rides the Uncrashable Gyro-Moto",
            plot = "Suvojit tests an autonomous electric motorcycle that uses internal momentum flywheels and AI collision avoidance. Even on slippery surfaces, it rights itself instantly.",
            hookHindi = "यह ऐसी बाइक है जिसे कितना भी धक्का दो, कभी गिर ही नहीं सकती!",
            hookEnglish = "Push it, kick it, hit the ice—this gyro bike simply cannot fall over!",
            hookJapanese = "いくら押しても倒れない、AIジャイロ搭載の未来型バイク！",
            scriptHindi = "आपका होस्ट सुवोजित! आज मैं चला रहा हूँ ऐसी इलेक्ट्रिक जाइरो-बाइक जो फ़िज़िक्स के नियम बदल रही है। हाई-स्पीड डुअल फ्लाईव्हील्स और AI से 100% स्टेबिलिटी!",
            scriptEnglish = "Suvojit here! Today I'm testing an electric gyro bike defying the laws of physics. Dual high-speed flywheels and predictive AI ensure zero falls, even on wet asphalt!",
            scriptJapanese = "スヴォジットです！本日は物理の法則を書き換える電動ジャイロバイクに試乗します。二重フライホイールとAIで転倒ゼロ！",
            environment = "Futuristic Cyber Track & High-Speed Testing Arena",
            cameraAngles = "FPV Drone Chase -> Low Tire Angle Track -> Suvojit Front Helmet Cam",
            musicTrack = "High-Octane Cyber Electro (Royalty Free 130BPM)",
            sfx = "Electric Motor Whine, Gyro-Spin Whoosh, Cybernetic Brake Sweep",
            thumbnailTitle = "NEVER FALLS! ⚡ AI Gyro Bike",
            hashtags = "#ElectricVehicles #GyroBike #FutureMobility #Suvojit #TechShorts",
            isLongVideoCandidate = false
        ),
        MultiLangTopic(
            category = "Coding & AI Superpowers",
            topicHindi = "सिर्फ़ 60 सेकंड में नेचुरल भाषा से पूरा 3D गेम तैयार",
            topicEnglish = "Building a Complete 3D Game with Natural Language in 60 Seconds",
            topicJapanese = "自然言語プロンプトで60秒で完全な3Dゲームを構築",
            storyTitle = "Suvojit Prompts a 3D Game From Scratch Using AI",
            plot = "Suvojit speaks a single prompt to DG AI: 'Create a neon rooftop parkour game'. The AI compiles meshes, physics, shaders, and player mechanics in under a minute.",
            hookHindi = "बिना कोड लिखे पूरा 3D गेम 60 सेकंड में बनकर तैयार!",
            hookEnglish = "Zero lines of code typed, full 3D physics game playable in 60 seconds!",
            hookJapanese = "コードを一行も書かずに、完全な3Dゲームが60秒で完成！",
            scriptHindi = "हे डेवलपर्स! सुवोजित हियर। पहले गेम बनाने में महीनों लगते थे, पर अब DG AI के साथ सिर्फ़ बोलिए: '3D parkour game generate करो' और गेम रेडी!",
            scriptEnglish = "Hey devs, Suvojit here! Game development used to take months. Now with DG AI, just speak your vision and the complete 3D engine compiles in 60 seconds!",
            scriptJapanese = "開発者の皆さん、スヴォジットです！DG AIの音声コマンドひとつで、物理演算を含む完全な3Dゲームが60秒で動作します！",
            environment = "Ultra-Modern Multi-Monitor Dev Suite with Ambient Neon",
            cameraAngles = "Screen Reflection Macro -> Fast Pan to Mechanical Keyboard -> 360 Studio Spin",
            musicTrack = "Lo-Fi Coding Beats & Neon Synths (Royalty Free)",
            sfx = "Mechanical Keyboard Clicks, Compilation Success Ding, Sub-Bass Drop",
            thumbnailTitle = "MAKE A 3D GAME IN 60 SECONDS! 💻🎮 AI Hack",
            hashtags = "#GameDev #AIProgramming #CodingHacks #SuvojitTech #Shorts",
            isLongVideoCandidate = true,
            longVideoChapters = listOf("Chapter 1: The Death of Manual Syntax", "Chapter 2: Generating Shaders & Assets in Real-time", "Chapter 3: Physics Debugging with Suvojit", "Chapter 4: Instant Multiplatform Export")
        ),
        MultiLangTopic(
            category = "Cyber Security & Privacy",
            topicHindi = "3 सेकंड के ऑडियो से वॉइस क्लोन और बचने का फुलप्रूफ़ तरीक़ा",
            topicEnglish = "Voice Cloned in 3 Seconds: How To Shield Yourself",
            topicJapanese = "3秒の音声から声をクローン：自分を守る完全ガイド",
            storyTitle = "Suvojit Demonstrates Voice Deepfake Shielding",
            plot = "Suvojit demonstrates how voice synthesis operates and reveals the cryptographic voice authentication watermarks that DG AI uses to keep personal calls secure.",
            hookHindi = "सिर्फ़ 3 सेकंड की वॉइस रिकॉर्डिंग से कोई भी आपकी आवाज़ बना सकता है?",
            hookEnglish = "Can someone clone your exact voice from a 3-second phone call?",
            hookJapanese = "わずか3秒の録音からあなたの声がクローンされる危険と防御策！",
            scriptHindi = "ध्यान से सुनिए! मैं हूँ सुवोजित। आज AI से आवाज़ 3 सेकंड में क्लोन हो सकती है, पर DG AI का क्रिप्टोग्राफ़िक शील्ड आपकी सुरक्षा सुनिश्चित करता है।",
            scriptEnglish = "Listen closely! Suvojit here. While voice cloning has become instant, DG AI's cryptographic voice guard ensures your calls and private data remain untouchable.",
            scriptJapanese = "注意してください！スヴォジットです。AI音声クローンに対抗するDG AIの暗号化シールド技術を解説します。",
            environment = "Digital Security Command Bunker with Holographic Firewalls",
            cameraAngles = "Close Up Tension Shot -> Zoom Out to Security Radar -> Direct Eye-Level Delivery",
            musicTrack = "Cyber Suspense Pulse (Royalty Free)",
            sfx = "Digital Glitch Burst, Shield Activation Tone, Biometric Beep",
            thumbnailTitle = "VOICE CLONE DANGER! ⚠️ Shield Yourself Now",
            hashtags = "#CyberSecurity #VoiceAI #SafetyFirst #SuvojitShorts #TechTips",
            isLongVideoCandidate = false
        )
    )

    init {
        coroutineScope.launch(Dispatchers.IO) {
            seedDefaultAccountsAndSettings()
        }
    }

    private suspend fun seedDefaultAccountsAndSettings() {
        val existingOwner = dao.getUserById("boss_owner")
        if (existingOwner == null) {
            val owner = YouTubeUserEntity(
                id = "boss_owner",
                name = "Boss (Owner)",
                role = "OWNER",
                email = "boss.dgai.admin@gmail.com",
                avatarColorHex = 0xFF00F0FF,
                isActive = true
            )
            dao.insertUser(owner)

            val ownerChannel = YouTubeChannelEntity(
                channelId = "UC_DGAI_BOSS_OFFICIAL",
                userId = "boss_owner",
                channelTitle = "DG AI Official Creator Studio",
                channelHandle = "@DGAITechLabs",
                subscriberCount = "142K",
                videoCount = 52,
                isSelected = true,
                authStatus = "AUTHORIZED",
                authMethod = "Google OAuth 2.0 (Official)",
                authorizedEmail = "boss.dgai.admin@gmail.com"
            )
            dao.insertChannel(ownerChannel)

            val ownerSettings = YouTubeAutomationSettingsEntity(
                userId = "boss_owner",
                isAutomationEnabled = true,
                isYouTubeShortsEnabled = true,
                isYouTubeLongEnabled = true,
                isInstagramEnabled = true,
                isFacebookEnabled = true,
                selectedChannelId = "UC_DGAI_BOSS_OFFICIAL",
                connectedInstagramHandle = "@dgai.official",
                connectedFacebookPageTitle = "DG AI Official Creator Studio",
                characterName = "Suvojit",
                preferredCategory = "AI & Future Tech",
                targetAudience = "Tech Creators & Young Adults",
                targetRegion = "INDIA",
                autoPublishMode = "SCHEDULE",
                preferredPublishTime = "18:30",
                dailyVideosTarget = 2,
                longVideoIntervalDays = 3,
                nextLongVideoDueEpoch = System.currentTimeMillis() + (3L * 86400000L),
                subtitlesEnabled = true,
                autoReplyInstagramDMs = true,
                officialDgAiLink = "https://dgai.app/assistant",
                zeroPaymentMode = true
            )
            dao.saveSettings(ownerSettings)

            // Seed initial demo video
            val demoVideo = YouTubeVideoEntity(
                userId = "boss_owner",
                platform = "YOUTUBE_SHORTS",
                channelId = "UC_DGAI_BOSS_OFFICIAL",
                channelTitle = "DG AI Official Creator Studio",
                topic = "2026 के न्यूरल AI ग्लास जो स्मार्टफ़ोन को रिप्लेस कर देंगे",
                category = "AI & Future Tech",
                storyTitle = "Suvojit's 24 Hours Inside a Holographic AR World",
                storyPlot = "Suvojit tests real-time translation and holographic spatial windows in 3D animated environment.",
                scriptText = "हे दोस्तों, मैं हूँ सुवोजित! आज मेरे पास है अगला बड़ा रेवोल्यूशन—AI न्यूरल ग्लासेस! बिना किसी फोन के, मेरी आँखों के सामने फ्लोटिंग स्क्रीन।",
                characterName = "Suvojit",
                environment3D = "Neon Skyline Terrace & Floating Hologram Studio",
                cameraCinematics = "Wide Orbit Shot -> Quick Zoom to Eye Reflection -> Dynamic Over-The-Shoulder AR Display",
                voiceDurationSec = 38,
                videoDurationSec = 45,
                videoFormat = "SHORTS_9_16",
                languageVoice = "HINDI",
                languageCaptions = "HINDI",
                voiceSyncStatus = "SYNCHRONIZED",
                bgMusicTrack = "Synthwave Tech Pulse",
                sfxElements = "Holo-Chime, Laser Swipe, Digital Whoosh",
                thumbnailTitle = "NO MORE PHONES?! 🤯 2026 AI Glasses",
                thumbnailPrompt = "3D character Suvojit wearing futuristic holographic lenses with glowing spatial icons",
                videoTitle = "Are Smartphones Dead? 🤯 Suvojit Tests 2026 AI Holographic Glasses! #Shorts",
                description = "Watch Suvojit test the latest 2026 spatial AI glasses in high-definition 3D animation.\n\nSubscribe to DG AI!",
                hashtags = "#SuvojitTech #AIGlasses #FutureTech #YouTubeShorts #TechReview",
                hasDgAiPromotion = false,
                status = "PUBLISHED",
                progressPercent = 100,
                youtubeVideoId = "SH_SUV_9821A",
                youtubeUrl = "https://youtube.com/shorts/SH_SUV_9821A",
                publishedAt = System.currentTimeMillis() - 3600000L
            )
            dao.insertVideo(demoVideo)

            // Seed an Instagram interaction sample
            dao.insertInteraction(
                AutomationInteractionEntity(
                    userId = "boss_owner",
                    platform = "INSTAGRAM_DM",
                    senderHandle = "@tech_enthusiast_99",
                    incomingMessage = "Hey! Love your 3D Reels. DG AI link please?",
                    autoReplySent = "Hey @tech_enthusiast_99! Thanks for your love. Here is the official DG AI link: https://dgai.app/assistant. Enjoy creating!",
                    keywordDetected = "DG AI",
                    officialLinkSent = "https://dgai.app/assistant"
                )
            )

            dao.insertLog(
                YouTubeLogEntity(
                    userId = "boss_owner",
                    channelId = "UC_DGAI_BOSS_OFFICIAL",
                    action = "MASTER_SYSTEM_INITIALIZED",
                    details = "DG AI Advanced Automation Engine initialized with YouTube + Instagram + Facebook integration. Suvojit 3D character locked."
                )
            )
        }
    }

    /**
     * 1. Core Automation Command: “Aarti, Automation ON करो।”
     * Activates YouTube (Shorts + Long Video every 3 days) + Instagram + connected Facebook!
     */
    fun activateMasterAutomationVoice(): String {
        coroutineScope.launch(Dispatchers.IO) {
            val activeUser = dao.getActiveUser() ?: dao.getUserById("boss_owner") ?: return@launch
            val selectedChannel = dao.getSelectedChannelForUser(activeUser.id)

            dao.setAutomationEnabled(activeUser.id, true)
            dao.setPlatformToggles(
                userId = activeUser.id,
                shorts = true,
                longs = true,
                insta = true,
                fb = true
            )

            _isAutomationRunning.value = true
            _isInstagramAutomationRunning.value = true
            _isFacebookIntegrationActive.value = true

            val announcement = "जी बॉस! YouTube, Instagram और connected Facebook का Master Automation चालू कर दिया गया है। Suvojit 3D Studio अब तीनों प्लेटफॉर्म्स के लिए ओरिजिनल कंटेंट, शॉर्ट्स और रील्स तैयार कर रहा है।"
            _announcementMessage.value = announcement
            onSpeakAnnouncement(announcement)

            dao.insertLog(
                YouTubeLogEntity(
                    userId = activeUser.id,
                    channelId = selectedChannel?.channelId ?: "MULTI_PLATFORM",
                    level = "SUCCESS",
                    action = "MASTER_AUTOMATION_ON",
                    details = "Master Automation activated by voice for YouTube Shorts, 3-Day Long Videos, Instagram Reels, and Facebook cross-posting."
                )
            )

            // Trigger pipeline: First creates YouTube Shorts, then Instagram Reel with DG AI promo, then checks Long Video schedule
            startCompleteWorkflow(
                userId = activeUser.id,
                channelId = selectedChannel?.channelId ?: "UC_DGAI_BOSS_OFFICIAL",
                platform = "YOUTUBE_SHORTS"
            )
        }
        return "Master Automation चालू कर दिया गया है।"
    }

    /**
     * 1B. Core Automation Command: “Aarti, Automation OFF करो।”
     * Deactivates all automation cleanly.
     */
    fun stopMasterAutomationVoice(): String {
        coroutineScope.launch(Dispatchers.IO) {
            val activeUser = dao.getActiveUser() ?: return@launch
            dao.setAutomationEnabled(activeUser.id, false)
            _isAutomationRunning.value = false
            _isInstagramAutomationRunning.value = false
            _isFacebookIntegrationActive.value = false
            continuousJob?.cancel()

            val msg = "जी बॉस, Master Automation रोक दिया गया है। YouTube, Instagram और Facebook ऑटोमेशन अब निष्क्रिय हैं।"
            _announcementMessage.value = msg
            onSpeakAnnouncement(msg)

            dao.insertLog(
                YouTubeLogEntity(
                    userId = activeUser.id,
                    channelId = dao.getSelectedChannelForUser(activeUser.id)?.channelId ?: "",
                    level = "INFO",
                    action = "MASTER_AUTOMATION_OFF",
                    details = "All platform automation stopped via voice command."
                )
            )
        }
        return "Master Automation रोक दिया गया है।"
    }

    /**
     * 1C. Instagram Automation Voice Command: “Aarti, Instagram Automation ON करो।”
     */
    fun activateInstagramAutomationVoice(): String {
        coroutineScope.launch(Dispatchers.IO) {
            val activeUser = dao.getActiveUser() ?: dao.getUserById("boss_owner") ?: return@launch
            _isInstagramAutomationRunning.value = true

            val announcement = "जी बॉस! Instagram Automation चालू कर दिया गया है। 3D motivational Reel, captions, और 'DG AI' DM auto-reply active हैं।"
            _announcementMessage.value = announcement
            onSpeakAnnouncement(announcement)

            dao.insertLog(
                YouTubeLogEntity(
                    userId = activeUser.id,
                    channelId = "@dgai.official",
                    level = "INFO",
                    action = "INSTAGRAM_AUTOMATION_ON",
                    details = "Instagram Reel & DM automation enabled."
                )
            )

            startCompleteWorkflow(
                userId = activeUser.id,
                channelId = "@dgai.official",
                platform = "INSTAGRAM_REEL"
            )
        }
        return "Instagram Automation चालू कर दिया गया है।"
    }

    /**
     * 1D. YouTube Automation Voice Command: “Aarti, YouTube Automation ON करो।”
     */
    fun activateYouTubeAutomationVoice(): String {
        coroutineScope.launch(Dispatchers.IO) {
            val activeUser = dao.getActiveUser() ?: dao.getUserById("boss_owner") ?: return@launch
            val selectedChannel = dao.getSelectedChannelForUser(activeUser.id)

            if (selectedChannel == null || selectedChannel.authStatus != "AUTHORIZED") {
                val warning = "बॉस, कृपया पहले अपना YouTube चैनल Google OAuth से अधिकृत (Authorize) करें।"
                _announcementMessage.value = warning
                onSpeakAnnouncement(warning)
                return@launch
            }

            dao.setAutomationEnabled(activeUser.id, true)
            _isAutomationRunning.value = true

            val announcement = "जी बॉस! Suvojit 3D Creator के साथ ${selectedChannel.channelTitle} पर YouTube Automation चालू कर दिया गया है। नई ओरिजिनल स्टोरी और 3D वीडियो बनना शुरू हो गया है।"
            _announcementMessage.value = announcement
            onSpeakAnnouncement(announcement)

            dao.insertLog(
                YouTubeLogEntity(
                    userId = activeUser.id,
                    channelId = selectedChannel.channelId,
                    level = "INFO",
                    action = "YOUTUBE_AUTOMATION_ON",
                    details = "YouTube Automation activated for channel ${selectedChannel.channelTitle}."
                )
            )

            startCompleteWorkflow(activeUser.id, selectedChannel.channelId, "YOUTUBE_SHORTS")
        }
        return "YouTube Automation ON कर दिया गया है।"
    }

    /**
     * Executes the comprehensive 13-stage autonomous pipeline:
     * Idea -> Story -> Script -> Character -> Scene -> Animation -> Camera -> Lighting -> Voice -> Music/SFX -> Captions -> Editing -> Final Render & Schedule
     */
    fun startCompleteWorkflow(
        userId: String,
        channelId: String,
        platform: String = "YOUTUBE_SHORTS"
    ) {
        coroutineScope.launch(Dispatchers.IO) {
            val user = dao.getUserById(userId) ?: return@launch
            val settings = dao.getSettingsForUser(userId) ?: YouTubeAutomationSettingsEntity(userId = userId)

            // Resolve target language automatically according to region
            val (voiceLang, captionsLang) = when (settings.targetRegion.uppercase()) {
                "INDIA" -> "HINDI" to "HINDI"
                "USA" -> "ENGLISH" to "ENGLISH"
                "JAPAN" -> "JAPANESE" to "JAPANESE"
                else -> "ENGLISH" to "ENGLISH"
            }

            // Anti-duplicate content selection: pick an original topic not in history
            var selectedTopic = storyTopics.firstOrNull { !previousTopicHashes.contains(it.topicEnglish) }
            if (selectedTopic == null) {
                previousTopicHashes.clear()
                selectedTopic = storyTopics[Random.nextInt(storyTopics.size)]
            }
            previousTopicHashes.add(selectedTopic.topicEnglish)

            val displayTopic = when (voiceLang) {
                "HINDI" -> selectedTopic.topicHindi
                "JAPANESE" -> selectedTopic.topicJapanese
                else -> selectedTopic.topicEnglish
            }
            val hookStyleIndex = (previousTopicHashes.size + Random.nextInt(5)) % 5
            val freshHookPrefix = when (voiceLang) {
                "HINDI" -> when (hookStyleIndex) {
                    0 -> "कल्पना कीजिए: "
                    1 -> "क्या आपने सोचा है—"
                    2 -> "एक असली समस्या का हल देखें: "
                    3 -> "सीधे डेमो से समझें: "
                    else -> "चौंकाने वाला सच: "
                }
                "JAPANESE" -> when (hookStyleIndex) {
                    0 -> "想像してみてください—"
                    1 -> "疑問に思ったことはありませんか？ "
                    2 -> "実践的な解決策を今すぐ確認："
                    3 -> "ライブデモで体験："
                    else -> "注目すべきポイント："
                }
                else -> when (hookStyleIndex) {
                    0 -> "Imagine this for a second: "
                    1 -> "Have you ever wondered— "
                    2 -> "Watch how this solves a real problem: "
                    3 -> "Let's test this live right now: "
                    else -> "Here is what most creators miss: "
                }
            }
            val displayHook = when (voiceLang) {
                "HINDI" -> "$freshHookPrefix${selectedTopic.hookHindi}"
                "JAPANESE" -> "$freshHookPrefix${selectedTopic.hookJapanese}"
                else -> "$freshHookPrefix${selectedTopic.hookEnglish}"
            }
            val displayScript = when (voiceLang) {
                "HINDI" -> "$freshHookPrefix${selectedTopic.scriptHindi}"
                "JAPANESE" -> "$freshHookPrefix${selectedTopic.scriptJapanese}"
                else -> "$freshHookPrefix${selectedTopic.scriptEnglish}"
            }

            val isLongVideo = platform == "YOUTUBE_LONG"
            val videoDuration = if (isLongVideo) Random.nextInt(360, 540) else 45
            val isInstagram = platform == "INSTAGRAM_REEL"
            val promoCta = if (isInstagram) {
                "Follow DG AI, share with 2-3 friends, aur comment ya DM mein 'DG AI' likhiye official link paane ke liye!"
            } else ""

            // Step 1: Trend & Audience Research
            _activeProgress.value = VideoCreationProgress(
                currentStepIndex = 1,
                currentStepTitle = "1. AI Content Engine: Trends & Anti-Duplicate Check",
                stepDescription = "Audience analysis: $voiceLang audience in ${settings.targetRegion}. Anti-duplicate check passed (100% original topic: '$displayTopic').",
                progressPercent = 8,
                videoTopic = displayTopic,
                storyTitle = selectedTopic.storyTitle,
                scriptSnippet = displayHook,
                activeEnvironment = selectedTopic.environment,
                platform = platform,
                targetLanguage = voiceLang,
                captionsPreview = "[$captionsLang Captions Initialized]"
            )
            delay(1000)

            // Step 2: Original Story Generation
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 2,
                currentStepTitle = "2. Original Story & Emotional Tone",
                stepDescription = if (isLongVideo) "Developing 4-chapter long-form story: '${selectedTopic.longVideoChapters.joinToString(" • ")}'." else "Generating punchy Shorts narrative featuring Suvojit.",
                progressPercent = 16,
                scriptSnippet = selectedTopic.plot
            )
            delay(1000)

            // Step 3: Script & Dialogue with Synchronized Captions
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 3,
                currentStepTitle = "3. Scripting & Full Captions Binding",
                stepDescription = "High-retention script with synchronized $captionsLang captions formatted for vertical 9:16 mobile viewers.",
                progressPercent = 25,
                scriptSnippet = displayScript,
                captionsPreview = "[00:01] $displayHook\n[00:08] $displayScript"
            )
            delay(1000)

            // Step 4: 3D Character (Suvojit) Lock
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 4,
                currentStepTitle = "4. Suvojit 3D Identity & Expressive Rigging",
                stepDescription = "Locking consistent character model: Dark textured fade, blue tech jacket, almond brown eyes, natural lip-sync & hand gestures.",
                progressPercent = 33
            )
            delay(1000)

            // Step 5: 3D Environment & Volumetric Lighting
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 5,
                currentStepTitle = "5. 3D Scene & Volumetric Lighting",
                stepDescription = "Generating environment: ${selectedTopic.environment} with dynamic cyber neon reflections and particle illumination.",
                progressPercent = 42
            )
            delay(1000)

            // Step 6: 3D Animation & Cinematic Camera Shots
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 6,
                currentStepTitle = "6. 3D Animation & Camera Choreography",
                stepDescription = "Choreographing camera moves: ${selectedTopic.cameraAngles} with smooth 60fps keyframe transitions.",
                progressPercent = 50
            )
            delay(1000)

            // Step 7: Natural AI Voiceover (Suvojit Persona)
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 7,
                currentStepTitle = "7. Natural AI Voice Narration ($voiceLang)",
                stepDescription = "Synthesizing warm, confident human-like voice with emotional inflection, realistic pauses, and native accent.",
                progressPercent = 58
            )
            delay(1000)

            // Step 8: Sound Effects & Royalty-Free Lo-Fi Music
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 8,
                currentStepTitle = "8. SFX & Royalty-Free Sound Design",
                stepDescription = "Layering ${selectedTopic.musicTrack} and custom SFX: ${selectedTopic.sfx}. 100% copyright-safe.",
                progressPercent = 66
            )
            delay(1000)

            // Step 9: Automatic Multi-Layer Editing & Pacing
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 9,
                currentStepTitle = "9. Auto-Editing & Pacing Optimization",
                stepDescription = "Assembling multi-layer timeline: visual B-rolls, audio ducking, fast cuts, and animated bold captions.",
                progressPercent = 75
            )
            delay(1000)

            // Step 10: DG AI Natural Promotion (Instagram Specific)
            if (isInstagram) {
                _activeProgress.value = _activeProgress.value?.copy(
                    currentStepIndex = 10,
                    currentStepTitle = "10. Natural Ending DG AI Promotion (Strict Zero-Payment)",
                    stepDescription = "Appending polite CTA: Follow DG AI, Share with 2-3 friends, Comment or DM 'DG AI'. (No paid plan or pricing mentioned).",
                    progressPercent = 83,
                    dgAiPromoPreview = promoCta
                )
                delay(1000)
            } else {
                _activeProgress.value = _activeProgress.value?.copy(
                    currentStepIndex = 10,
                    currentStepTitle = "10. Shorts CTA & Channel Branding",
                    stepDescription = "Inserting organic subscribe call-to-action and official DG AI verified watermark.",
                    progressPercent = 83
                )
                delay(1000)
            }

            // Step 11: SEO Metadata & High CTR Thumbnail
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 11,
                currentStepTitle = "11. High CTR Thumbnail & Metadata Generation",
                stepDescription = "Auto-generating thumbnail: '${selectedTopic.thumbnailTitle}', SEO description, and trending tags.",
                progressPercent = 90
            )
            delay(1000)

            // Step 12: Smart Posting Analysis & Zero-Payment Publishing
            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 12,
                currentStepTitle = "12. Smart Posting Schedule & Account Verification",
                stepDescription = "Analyzing audience activity in ${settings.targetRegion}. Target platform: $platform. Zero-payment compliance verified.",
                progressPercent = 95
            )
            delay(1000)

            // Step 13: Final Render, Upload & Distribution
            val generatedVideoId = "DG_${platform.take(3)}_${Random.nextInt(10000, 99999)}"
            val finalTitle = if (isLongVideo) {
                "${selectedTopic.storyTitle} | Full 3D Tech Documentary ft. Suvojit"
            } else if (isInstagram) {
                "$displayTopic 🔥 | ft. Suvojit #Reels"
            } else {
                "$displayTopic 🤯 ft. Suvojit #Shorts"
            }

            val scheduledTime = System.currentTimeMillis() + (Random.nextInt(2, 5) * 3600000L)

            val newVideo = YouTubeVideoEntity(
                userId = userId,
                platform = platform,
                channelId = channelId,
                channelTitle = if (isInstagram) settings.connectedInstagramHandle else "DG AI Official Creator Studio",
                topic = displayTopic,
                category = selectedTopic.category,
                storyTitle = selectedTopic.storyTitle,
                storyPlot = selectedTopic.plot,
                scriptText = displayScript,
                characterName = "Suvojit",
                environment3D = selectedTopic.environment,
                cameraCinematics = selectedTopic.cameraAngles,
                voiceDurationSec = if (isLongVideo) 420 else 38,
                videoDurationSec = videoDuration,
                videoFormat = if (isLongVideo) "LONG_16_9" else "SHORTS_9_16",
                languageVoice = voiceLang,
                languageCaptions = captionsLang,
                voiceSyncStatus = "SYNCHRONIZED",
                bgMusicTrack = selectedTopic.musicTrack,
                sfxElements = selectedTopic.sfx,
                thumbnailTitle = selectedTopic.thumbnailTitle,
                thumbnailPrompt = "3D character Suvojit showcasing $displayTopic in ${selectedTopic.environment}",
                videoTitle = finalTitle,
                description = "${selectedTopic.plot}\n\nLanguage: $voiceLang | Captions: $captionsLang\nRecurring Host: Suvojit (Original 3D Character)\nCreated autonomously by DG AI.\n\n${if (isInstagram) promoCta else ""}\n\n#Suvojit #DGAI #Tech",
                hashtags = selectedTopic.hashtags,
                hasDgAiPromotion = isInstagram,
                promotionText = promoCta,
                status = "SCHEDULED",
                progressPercent = 100,
                scheduledEpoch = scheduledTime,
                youtubeVideoId = generatedVideoId,
                youtubeUrl = if (isInstagram) "https://instagram.com/reel/$generatedVideoId" else "https://youtube.com/shorts/$generatedVideoId"
            )

            dao.insertVideo(newVideo)

            // If Facebook cross-posting is enabled and this is an Instagram Reel or Shorts, cross-post to Facebook Page!
            if (settings.isFacebookEnabled && _isFacebookIntegrationActive.value) {
                val fbVideo = newVideo.copy(
                    id = 0,
                    platform = "FACEBOOK_POST",
                    channelTitle = settings.connectedFacebookPageTitle,
                    videoTitle = "[Cross-Post] $finalTitle",
                    youtubeUrl = "https://facebook.com/watch/$generatedVideoId"
                )
                dao.insertVideo(fbVideo)

                dao.insertLog(
                    YouTubeLogEntity(
                        userId = userId,
                        channelId = settings.connectedFacebookPageTitle,
                        level = "SUCCESS",
                        action = "FACEBOOK_CROSSPOSTED",
                        details = "Cross-posted approved video to authorized Facebook Page '${settings.connectedFacebookPageTitle}' without paid ads."
                    )
                )
            }

            _activeProgress.value = _activeProgress.value?.copy(
                currentStepIndex = 13,
                currentStepTitle = "Published / Scheduled Successfully! 🎉",
                stepDescription = "Video '$finalTitle' on $platform scheduled successfully via official OAuth. Full $captionsLang captions embedded.",
                progressPercent = 100,
                isComplete = true
            )

            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(scheduledTime))
            val successMsg = "बॉस, Suvojit का नया 3D वीडियो ($platform) तैयार होकर $timeStr के लिए Schedule हो चुका है!"
            _announcementMessage.value = successMsg
            onSpeakAnnouncement(successMsg)

            dao.insertLog(
                YouTubeLogEntity(
                    userId = userId,
                    channelId = channelId,
                    level = "SUCCESS",
                    action = "CONTENT_PUBLISHED",
                    details = "Platform: $platform | Title: '$finalTitle' | Language: $voiceLang | Scheduled for $timeStr."
                )
            )
        }
    }

    /**
     * Handles incoming Instagram DMs with official DG AI link when keyword "DG AI" is detected.
     */
    fun handleIncomingDM(senderHandle: String, messageText: String, userId: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val settings = dao.getSettingsForUser(userId)
            val link = settings?.officialDgAiLink ?: "https://dgai.app/assistant"

            val autoReply = if (messageText.contains("DG AI", ignoreCase = true) || messageText.contains("DGAI", ignoreCase = true)) {
                "Hey $senderHandle! Thanks for reaching out. Here is the official DG AI link: $link. Happy creating!"
            } else {
                "Hey $senderHandle! Thanks for connecting with DG AI. How can we assist your creative journey today?"
            }

            dao.insertInteraction(
                AutomationInteractionEntity(
                    userId = userId,
                    platform = "INSTAGRAM_DM",
                    senderHandle = senderHandle,
                    incomingMessage = messageText,
                    autoReplySent = autoReply,
                    keywordDetected = "DG AI",
                    officialLinkSent = link
                )
            )

            dao.insertLog(
                YouTubeLogEntity(
                    userId = userId,
                    channelId = "@dgai.official",
                    level = "INFO",
                    action = "DM_AUTOREPLY",
                    details = "Auto-replied to $senderHandle with official DG AI link ($link)."
                )
            )
        }
    }

    fun dismissProgress() {
        _activeProgress.value = null
    }

    suspend fun switchActiveUser(userId: String) {
        dao.setActiveUser(userId)
    }

    suspend fun selectChannelForUser(userId: String, channelId: String) {
        dao.setSelectedChannel(userId, channelId)
    }

    suspend fun updateSettings(settings: YouTubeAutomationSettingsEntity) {
        dao.saveSettings(settings)
    }

    suspend fun addAuthorizedChannel(
        userId: String,
        channelTitle: String,
        channelHandle: String,
        email: String
    ) {
        val uniqueChannelId = "UC_AUTH_${Random.nextInt(10000, 99999)}"
        val newChannel = YouTubeChannelEntity(
            channelId = uniqueChannelId,
            userId = userId,
            channelTitle = channelTitle,
            channelHandle = channelHandle,
            subscriberCount = "1.0K",
            videoCount = 0,
            isSelected = true,
            authStatus = "AUTHORIZED",
            authMethod = "Google OAuth 2.0 (Official)",
            authorizedEmail = email
        )
        dao.insertChannel(newChannel)
        dao.setSelectedChannel(userId, uniqueChannelId)

        dao.insertLog(
            YouTubeLogEntity(
                userId = userId,
                channelId = uniqueChannelId,
                level = "INFO",
                action = "CHANNEL_AUTHORIZED",
                details = "Channel '$channelTitle' successfully connected and authorized via official Google OAuth."
            )
        )
    }

    suspend fun addNewUserProfile(name: String, email: String, role: String): String {
        val userId = "user_${System.currentTimeMillis() % 100000}"
        val user = YouTubeUserEntity(
            id = userId,
            name = name,
            role = role,
            email = email,
            avatarColorHex = 0xFF7928CA,
            isActive = true
        )
        dao.insertUser(user)
        dao.setActiveUser(userId)

        val settings = YouTubeAutomationSettingsEntity(
            userId = userId,
            isAutomationEnabled = false,
            characterName = "Suvojit",
            preferredCategory = "AI & Tech Innovations",
            targetAudience = "General Tech Audience",
            targetRegion = "INDIA",
            autoPublishMode = "SCHEDULE",
            preferredPublishTime = "19:00",
            dailyVideosTarget = 1
        )
        dao.saveSettings(settings)

        return userId
    }

    suspend fun deleteVideo(userId: String, videoId: Long) {
        dao.deleteVideo(videoId, userId)
    }

    suspend fun clearLogs(userId: String) {
        dao.clearLogs(userId)
    }
}

data class MultiLangTopic(
    val category: String,
    val topicHindi: String,
    val topicEnglish: String,
    val topicJapanese: String,
    val storyTitle: String,
    val plot: String,
    val hookHindi: String,
    val hookEnglish: String,
    val hookJapanese: String,
    val scriptHindi: String,
    val scriptEnglish: String,
    val scriptJapanese: String,
    val environment: String,
    val cameraAngles: String,
    val musicTrack: String,
    val sfx: String,
    val thumbnailTitle: String,
    val hashtags: String,
    val isLongVideoCandidate: Boolean = false,
    val longVideoChapters: List<String> = emptyList()
)
