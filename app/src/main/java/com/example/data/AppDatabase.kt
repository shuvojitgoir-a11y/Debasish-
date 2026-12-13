package com.example.data

import android.content.Context
import android.os.Build
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.youtube.AutomationInteractionEntity
import com.example.data.youtube.YouTubeAutomationDao
import com.example.data.youtube.YouTubeAutomationSettingsEntity
import com.example.data.youtube.YouTubeChannelEntity
import com.example.data.youtube.YouTubeLogEntity
import com.example.data.youtube.YouTubeUserEntity
import com.example.data.youtube.YouTubeVideoEntity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val phoneNumber: String,
    val displayName: String,
    val isLoggedIn: Boolean,
    val loginTimestamp: Long,
    val isVerified: Boolean,
    val uniqueDeviceId: String = "DG-DEV-IND-9021"
)

@Entity(tableName = "device_details")
data class DeviceDetailEntity(
    @PrimaryKey val id: Int = 1,
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val apiLevel: Int,
    val securityPatch: String,
    val hardware: String,
    val board: String,
    val lastUpdated: Long,
    val uniqueDeviceId: String = "DG-DEV-IND-9021"
)

@Entity(tableName = "task_plans")
data class TaskPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val rawPrompt: String,
    val category: String, // "YOUTUBE", "VIDEO_GEN", "PHONE_CONTROL", "SCHEDULED", "DEVICE_SYNC"
    val stepsJson: String, // Multi-step execution plan steps
    val currentStepIndex: Int = 0,
    val status: String = "PENDING", // PENDING, IN_PROGRESS, COMPLETED, FAILED, PAUSED
    val progressPercent: Int = 0,
    val resultMessage: String? = null,
    val errorMessage: String? = null,
    val targetDeviceId: String = "THIS_DEVICE",
    val scheduledTimeEpoch: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "linked_devices")
data class LinkedDeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val deviceType: String, // "PC", "PHONE", "TABLET"
    val isAuthorized: Boolean = true,
    val isOnline: Boolean = true,
    val lastActiveTimestamp: Long = System.currentTimeMillis(),
    val batteryPercent: Int = 92,
    val supportsLockScreenCommands: Boolean = true
)

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profile SET isLoggedIn = 0 WHERE id = 1")
    suspend fun logout()

    @Query("SELECT * FROM device_details WHERE id = 1 LIMIT 1")
    fun getDeviceDetail(): Flow<DeviceDetailEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDeviceDetail(detail: DeviceDetailEntity)

    // Task Plans
    @Query("SELECT * FROM task_plans ORDER BY id DESC")
    fun getAllTasks(): Flow<List<TaskPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskPlanEntity): Long

    @Query("UPDATE task_plans SET status = :status, progressPercent = :progress, resultMessage = :result, errorMessage = :error WHERE id = :taskId")
    suspend fun updateTaskStatus(taskId: Long, status: String, progress: Int, result: String?, error: String?)

    @Query("DELETE FROM task_plans WHERE id = :taskId")
    suspend fun deleteTask(taskId: Long)

    // Linked Devices Ecosystem (PC + Registered Phones)
    @Query("SELECT * FROM linked_devices ORDER BY lastActiveTimestamp DESC")
    fun getLinkedDevices(): Flow<List<LinkedDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDevice(device: LinkedDeviceEntity)

    @Query("UPDATE linked_devices SET isAuthorized = :authorized WHERE deviceId = :deviceId")
    suspend fun setDeviceAuthorization(deviceId: String, authorized: Boolean)
}

@Database(
    entities = [
        UserProfileEntity::class,
        DeviceDetailEntity::class,
        TaskPlanEntity::class,
        LinkedDeviceEntity::class,
        YouTubeUserEntity::class,
        YouTubeChannelEntity::class,
        YouTubeAutomationSettingsEntity::class,
        YouTubeVideoEntity::class,
        AutomationInteractionEntity::class,
        YouTubeLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun youtubeDao(): YouTubeAutomationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "dg_ai_assistant.db"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }

        fun createDefaultDeviceDetail(): DeviceDetailEntity {
            return DeviceDetailEntity(
                id = 1,
                model = "${Build.MANUFACTURER} ${Build.MODEL}",
                manufacturer = Build.MANUFACTURER,
                androidVersion = Build.VERSION.RELEASE,
                apiLevel = Build.VERSION.SDK_INT,
                securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "N/A",
                hardware = Build.HARDWARE,
                board = Build.BOARD,
                lastUpdated = System.currentTimeMillis(),
                uniqueDeviceId = "DG-DEV-IND-9021"
            )
        }
    }
}
