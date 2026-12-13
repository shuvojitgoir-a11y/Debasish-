package com.example.data.youtube

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "youtube_users")
data class YouTubeUserEntity(
    @PrimaryKey val id: String, // "boss_owner", "user_rahul", "user_priya"
    val name: String,
    val role: String, // "OWNER" or "REGULAR_USER"
    val email: String,
    val avatarColorHex: Long = 0xFF00F0FF,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "youtube_channels")
data class YouTubeChannelEntity(
    @PrimaryKey val channelId: String,
    val userId: String, // Isolated foreign reference: strictly belongs to this user
    val channelTitle: String,
    val channelHandle: String,
    val subscriberCount: String,
    val videoCount: Int,
    val isSelected: Boolean = false,
    val authStatus: String = "AUTHORIZED", // "AUTHORIZED", "PENDING_OAUTH", "REVOKED"
    val authMethod: String = "Google OAuth 2.0 (Official)",
    val authorizedEmail: String,
    val grantedScopes: String = "https://www.googleapis.com/auth/youtube.upload, https://www.googleapis.com/auth/youtube.readonly",
    val tokenExpiryEpoch: Long = System.currentTimeMillis() + (30L * 86400000L),
    val lastVerifiedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "youtube_automation_settings")
data class YouTubeAutomationSettingsEntity(
    @PrimaryKey val userId: String,
    val isAutomationEnabled: Boolean = false, // Master Automation ON/OFF
    val isYouTubeShortsEnabled: Boolean = true,
    val isYouTubeLongEnabled: Boolean = true, // 5-10 min video every 3 days
    val isInstagramEnabled: Boolean = true, // Instagram Reels + DM
    val isFacebookEnabled: Boolean = true, // Connected Facebook Page cross-post
    val selectedChannelId: String = "",
    val connectedInstagramHandle: String = "@dgai.official",
    val connectedFacebookPageTitle: String = "DG AI Official Creator Studio",
    val characterName: String = "Suvojit",
    val characterVoicePitch: Float = 1.0f,
    val characterVoiceSpeed: Float = 1.05f,
    val preferredCategory: String = "AI & Tech Innovations",
    val targetAudience: String = "Tech Creators & Young Adults",
    val targetRegion: String = "INDIA", // "INDIA" (Hindi voice & captions), "USA" (English), "JAPAN" (Japanese), "GLOBAL" (English default)
    val autoPublishMode: String = "SCHEDULE", // "SCHEDULE", "PUBLISH_IMMEDIATE", "UNLISTED_REVIEW"
    val preferredPublishTime: String = "18:30", // 6:30 PM optimal Shorts window
    val dailyVideosTarget: Int = 2,
    val longVideoIntervalDays: Int = 3,
    val nextLongVideoDueEpoch: Long = System.currentTimeMillis() + (3L * 86400000L),
    val bgMusicMood: String = "Inspiring Tech Lo-Fi & Synthwave",
    val subtitlesEnabled: Boolean = true, // Full captions throughout video
    val autoReplyInstagramDMs: Boolean = true, // Replies with official DG AI link when "DG AI" is sent
    val officialDgAiLink: String = "https://dgai.app/assistant",
    val zeroPaymentMode: Boolean = true, // Strict zero-payment rule: no paid ads, no automatic spending
    val lastRunTimestamp: Long = 0L
)

@Entity(tableName = "youtube_videos")
data class YouTubeVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String, // Strictly isolated to this user
    val platform: String = "YOUTUBE_SHORTS", // "YOUTUBE_SHORTS", "YOUTUBE_LONG", "INSTAGRAM_REEL", "FACEBOOK_POST"
    val channelId: String,
    val channelTitle: String,
    val topic: String,
    val category: String,
    val storyTitle: String,
    val storyPlot: String,
    val scriptText: String,
    val characterName: String = "Suvojit",
    val characterDescription: String = "Original 3D animated young Indian tech creator with stylish taper fade and blue bomber jacket",
    val environment3D: String,
    val cameraCinematics: String,
    val voiceDurationSec: Int = 42,
    val videoDurationSec: Int = 45, // 45s for Shorts/Reels, 360-600s for Long Video
    val videoFormat: String = "SHORTS_9_16", // "SHORTS_9_16" or "LONG_16_9"
    val languageVoice: String = "HINDI", // Hindi, English, Japanese, Global
    val languageCaptions: String = "HINDI", // Synchronized captions throughout
    val voiceSyncStatus: String = "SYNCHRONIZED",
    val bgMusicTrack: String,
    val sfxElements: String,
    val thumbnailTitle: String,
    val thumbnailPrompt: String,
    val videoTitle: String,
    val description: String,
    val hashtags: String,
    val hasDgAiPromotion: Boolean = false, // True for Instagram Reel with natural ending promotion
    val promotionText: String = "",
    val antiDuplicateScore: Float = 0.99f,
    val retryAttempts: Int = 0,
    val status: String = "QUEUED", // "QUEUED", "CREATING_STORY", "GENERATING_3D", "VOICE_SFX_SYNC", "EDITING", "UPLOADING", "SCHEDULED", "PUBLISHED", "FAILED"
    val progressPercent: Int = 0,
    val scheduledEpoch: Long = System.currentTimeMillis() + (4 * 3600000L),
    val youtubeVideoId: String? = null,
    val youtubeUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val publishedAt: Long? = null,
    val errorMessage: String? = null
)

@Entity(tableName = "automation_interactions")
data class AutomationInteractionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String, // Strictly isolated
    val platform: String, // "INSTAGRAM_DM", "INSTAGRAM_COMMENT", "YOUTUBE_COMMENT"
    val senderHandle: String,
    val incomingMessage: String,
    val autoReplySent: String,
    val keywordDetected: String = "DG AI",
    val officialLinkSent: String = "https://dgai.app/assistant",
    val status: String = "REPLIED", // "REPLIED", "FLAGGED"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "youtube_logs")
data class YouTubeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String, // Strictly isolated
    val channelId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val level: String = "INFO", // "INFO", "SUCCESS", "WARN", "ERROR"
    val action: String,
    val details: String
)

@Dao
interface YouTubeAutomationDao {
    // User Profile Queries
    @Query("SELECT * FROM youtube_users ORDER BY role ASC, name ASC")
    fun getAllUsersFlow(): Flow<List<YouTubeUserEntity>>

    @Query("SELECT * FROM youtube_users WHERE isActive = 1 LIMIT 1")
    fun getActiveUserFlow(): Flow<YouTubeUserEntity?>

    @Query("SELECT * FROM youtube_users WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveUser(): YouTubeUserEntity?

    @Query("SELECT * FROM youtube_users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): YouTubeUserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: YouTubeUserEntity)

    @Query("UPDATE youtube_users SET isActive = CASE WHEN id = :userId THEN 1 ELSE 0 END")
    suspend fun setActiveUser(userId: String)

    // Channel Queries (Strictly Isolated by userId)
    @Query("SELECT * FROM youtube_channels WHERE userId = :userId ORDER BY isSelected DESC, channelTitle ASC")
    fun getChannelsForUserFlow(userId: String): Flow<List<YouTubeChannelEntity>>

    @Query("SELECT * FROM youtube_channels WHERE userId = :userId AND isSelected = 1 LIMIT 1")
    suspend fun getSelectedChannelForUser(userId: String): YouTubeChannelEntity?

    @Query("SELECT * FROM youtube_channels WHERE userId = :userId AND isSelected = 1 LIMIT 1")
    fun getSelectedChannelForUserFlow(userId: String): Flow<YouTubeChannelEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannel(channel: YouTubeChannelEntity)

    @Query("UPDATE youtube_channels SET isSelected = CASE WHEN channelId = :channelId THEN 1 ELSE 0 END WHERE userId = :userId")
    suspend fun setSelectedChannel(userId: String, channelId: String)

    @Query("DELETE FROM youtube_channels WHERE channelId = :channelId AND userId = :userId")
    suspend fun deleteChannel(channelId: String, userId: String)

    // Settings Queries
    @Query("SELECT * FROM youtube_automation_settings WHERE userId = :userId LIMIT 1")
    fun getSettingsForUserFlow(userId: String): Flow<YouTubeAutomationSettingsEntity?>

    @Query("SELECT * FROM youtube_automation_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettingsForUser(userId: String): YouTubeAutomationSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: YouTubeAutomationSettingsEntity)

    @Query("UPDATE youtube_automation_settings SET isAutomationEnabled = :enabled WHERE userId = :userId")
    suspend fun setAutomationEnabled(userId: String, enabled: Boolean)

    @Query("UPDATE youtube_automation_settings SET isYouTubeShortsEnabled = :shorts, isYouTubeLongEnabled = :longs, isInstagramEnabled = :insta, isFacebookEnabled = :fb WHERE userId = :userId")
    suspend fun setPlatformToggles(userId: String, shorts: Boolean, longs: Boolean, insta: Boolean, fb: Boolean)

    // Video Queries (Strictly Isolated by userId)
    @Query("SELECT * FROM youtube_videos WHERE userId = :userId ORDER BY id DESC")
    fun getVideosForUserFlow(userId: String): Flow<List<YouTubeVideoEntity>>

    @Query("SELECT * FROM youtube_videos WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getVideoById(id: Long, userId: String): YouTubeVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: YouTubeVideoEntity): Long

    @Update
    suspend fun updateVideo(video: YouTubeVideoEntity)

    @Query("UPDATE youtube_videos SET status = :status, progressPercent = :progress, youtubeVideoId = :videoId, youtubeUrl = :url, publishedAt = :publishedAt, errorMessage = :error WHERE id = :id AND userId = :userId")
    suspend fun updateVideoStatus(
        id: Long,
        userId: String,
        status: String,
        progress: Int,
        videoId: String?,
        url: String?,
        publishedAt: Long?,
        error: String?
    )

    @Query("DELETE FROM youtube_videos WHERE id = :id AND userId = :userId")
    suspend fun deleteVideo(id: Long, userId: String)

    // Interactions Queries (DMs & Comments)
    @Query("SELECT * FROM automation_interactions WHERE userId = :userId ORDER BY id DESC LIMIT 50")
    fun getInteractionsFlow(userId: String): Flow<List<AutomationInteractionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInteraction(interaction: AutomationInteractionEntity)

    // Log Queries (Strictly Isolated by userId)
    @Query("SELECT * FROM youtube_logs WHERE userId = :userId ORDER BY id DESC LIMIT 100")
    fun getLogsForUserFlow(userId: String): Flow<List<YouTubeLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: YouTubeLogEntity)

    @Query("DELETE FROM youtube_logs WHERE userId = :userId")
    suspend fun clearLogs(userId: String)
}
