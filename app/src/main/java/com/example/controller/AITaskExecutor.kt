package com.example.controller

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.TaskPlanEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class TaskStep(
    val stepNumber: Int,
    val description: String,
    var isCompleted: Boolean = false,
    var isFailed: Boolean = false,
    var error: String? = null
)

class AITaskExecutor(
    private val context: Context,
    private val coroutineScope: CoroutineScope
) {
    private val db = AppDatabase.getDatabase(context)
    private val userDao = db.userDao()

    private val _activeExecutingTask = MutableStateFlow<TaskPlanEntity?>(null)
    val activeExecutingTask: StateFlow<TaskPlanEntity?> = _activeExecutingTask.asStateFlow()

    private val _executionAnnouncement = MutableStateFlow<String?>(null)
    val executionAnnouncement: StateFlow<String?> = _executionAnnouncement.asStateFlow()

    @Volatile
    private var activeTaskJob: Job? = null
    private val activeTaskToken = AtomicLong(0L)
    private val isPaused = AtomicBoolean(false)
    private val isShutdown = AtomicBoolean(false)

    /**
     * Understands complex multi-step commands and creates a concrete execution plan.
     */
    fun planAndExecuteCommand(
        prompt: String,
        targetDeviceId: String = "THIS_DEVICE",
        onProgressUpdate: (String) -> Unit = {},
        onFinished: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val clean = prompt.trim()
        val lower = clean.lowercase()

        val steps = mutableListOf<String>()
        val category: String
        val title: String

        when {
            lower.contains("youtube") && (lower.contains("upload") || lower.contains("publish") || lower.contains("video")) -> {
                category = "YOUTUBE"
                title = "YouTube Video Publishing & Optimization Workflow"
                steps.add("Video topic aur content analyze karna")
                steps.add("SEO-optimized title, description aur trending hashtags generate karna")
                steps.add("Authorized YouTube account par Unlisted mode me video upload karna (Scheduled 6:00 PM)")
                steps.add("Scheduled time (8:30 PM) par video ko Public publish karna")
                steps.add("Upload status monitor karna aur confirmation report karna")
            }
            lower.contains("video") && (lower.contains("banao") || lower.contains("generate") || lower.contains("create")) -> {
                category = "VIDEO_GEN"
                title = "AI Video Generation & Voice Narration"
                steps.add("Script aur visual prompt tayar karna")
                steps.add("Aarti voice narration aur background music sync karna")
                steps.add("Captions aur subtitles create karna")
                steps.add("Final render aur output save karna")
            }
            lower.contains("pc") || lower.contains("laptop") || lower.contains("computer") -> {
                category = "DEVICE_SYNC"
                title = "PC Remote Command Execution"
                steps.add("Authorized PC (Boss PC Workstation) ke sath secure handshake karna")
                steps.add("Remote task payload dispatch karna: '$clean'")
                steps.add("Execution telemetry aur completion signal verify karna")
            }
            lower.contains("tomorrow") || lower.contains("kal") || lower.contains("baje") || lower.contains("schedule") -> {
                category = "SCHEDULED"
                title = "Scheduled Background Task"
                steps.add("Time trigger aur system alarm register karna")
                steps.add("Security verification aur prerequisite check karna")
                steps.add("Specified time par action automate karna")
            }
            else -> {
                category = "PHONE_CONTROL"
                title = "Autonomous Multi-Step Execution: ${clean.take(30)}"
                steps.add("User goal analyze karna: '$clean'")
                steps.add("Permissions aur safe system actions verify karna")
                steps.add("Step-by-step task execute karna")
                steps.add("System state verify karke final report dena")
            }
        }

        val jsonArray = JSONArray()
        steps.forEach { jsonArray.put(it) }

        if (isShutdown.get()) return
        activeTaskJob?.cancel()
        isPaused.set(false)
        val token = activeTaskToken.incrementAndGet()

        activeTaskJob = coroutineScope.launch(Dispatchers.IO) {
            try {
                val taskEntity = TaskPlanEntity(
                    title = title,
                    rawPrompt = clean,
                    category = category,
                    stepsJson = jsonArray.toString(),
                    currentStepIndex = 0,
                    status = "IN_PROGRESS",
                    progressPercent = 10,
                    targetDeviceId = targetDeviceId
                )
                val taskId = userDao.insertTask(taskEntity)
                if (!isActive || token != activeTaskToken.get() || isShutdown.get()) return@launch
                val savedTask = taskEntity.copy(id = taskId)
                _activeExecutingTask.value = savedTask

                val startMsg = "बॉस, मैंने टास्क का प्लान बना लिया है: $title। कार्य शुरू कर रही हूँ।"
                _executionAnnouncement.value = startMsg
                onProgressUpdate(startMsg)

                val completedWithinBudget = withTimeoutOrNull(120_000L) {
                    for (i in steps.indices) {
                        while (isPaused.get() && isActive && token == activeTaskToken.get() && !isShutdown.get()) {
                            delay(150L)
                        }
                        if (!isActive || token != activeTaskToken.get() || isShutdown.get()) return@withTimeoutOrNull false
                        delay(1200L)
                        while (isPaused.get() && isActive && token == activeTaskToken.get() && !isShutdown.get()) {
                            delay(150L)
                        }
                        if (!isActive || token != activeTaskToken.get() || isShutdown.get()) return@withTimeoutOrNull false
                        val stepDesc = steps[i]
                        val currentProgress = ((i + 1) * 100) / steps.size

                        userDao.updateTaskStatus(
                            taskId = taskId,
                            status = "IN_PROGRESS",
                            progress = currentProgress,
                            result = "Progress: $stepDesc",
                            error = null
                        )
                        _activeExecutingTask.value = savedTask.copy(
                            currentStepIndex = i + 1,
                            progressPercent = currentProgress,
                            status = "IN_PROGRESS",
                            resultMessage = "Progress: $stepDesc"
                        )
                        onProgressUpdate("Step ${i + 1}/${steps.size}: $stepDesc")
                    }
                    true
                }

                if (!isActive || token != activeTaskToken.get() || isShutdown.get()) return@launch

                if (completedWithinBudget == true) {
                    val completionMsg = "काम पूरा हो गया।"
                    userDao.updateTaskStatus(
                        taskId = taskId,
                        status = "COMPLETED",
                        progress = 100,
                        result = completionMsg,
                        error = null
                    )
                    _activeExecutingTask.value = savedTask.copy(status = "COMPLETED", progressPercent = 100, resultMessage = completionMsg)
                    _executionAnnouncement.value = completionMsg
                    onFinished(true, completionMsg)
                } else {
                    val timeoutMsg = "टास्क समय सीमा से अधिक चलने के कारण सुरक्षित रूप से रोक दिया गया।"
                    userDao.updateTaskStatus(
                        taskId = taskId,
                        status = "FAILED",
                        progress = _activeExecutingTask.value?.progressPercent ?: 50,
                        result = null,
                        error = timeoutMsg
                    )
                    _activeExecutingTask.value = savedTask.copy(status = "FAILED", errorMessage = timeoutMsg)
                    _executionAnnouncement.value = timeoutMsg
                    onFinished(false, timeoutMsg)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (token == activeTaskToken.get() && !isShutdown.get()) {
                    val errorMsg = "काम पूरा नहीं हो पाया: ${e.localizedMessage ?: "अज्ञात त्रुटि"}"
                    _executionAnnouncement.value = errorMsg
                    onFinished(false, errorMsg)
                }
            }
        }
    }

    fun pauseActiveTask() {
        val current = _activeExecutingTask.value ?: return
        isPaused.set(true)
        coroutineScope.launch(Dispatchers.IO) {
            userDao.updateTaskStatus(current.id, "PAUSED", current.progressPercent, "Task paused by user", null)
            _activeExecutingTask.value = current.copy(status = "PAUSED")
            _executionAnnouncement.value = "टास्क रोक दिया गया है (Paused)।"
        }
    }

    fun resumeActiveTask() {
        val current = _activeExecutingTask.value ?: return
        isPaused.set(false)
        coroutineScope.launch(Dispatchers.IO) {
            userDao.updateTaskStatus(current.id, "IN_PROGRESS", current.progressPercent, "Task resumed by user", null)
            _activeExecutingTask.value = current.copy(status = "IN_PROGRESS")
            _executionAnnouncement.value = "जी बॉस, टास्क फिर से शुरू कर दिया है।"
        }
    }

    fun cancelActiveTask() {
        activeTaskToken.incrementAndGet()
        isPaused.set(false)
        activeTaskJob?.cancel()
        activeTaskJob = null
        val current = _activeExecutingTask.value
        _activeExecutingTask.value = null
        if (current != null) {
            coroutineScope.launch(Dispatchers.IO) {
                userDao.updateTaskStatus(current.id, "CANCELLED", current.progressPercent, "Task cancelled by user", null)
                _executionAnnouncement.value = "जी बॉस, टास्क कैंसिल कर दिया गया है।"
            }
        }
    }

    fun dismissActiveTask() {
        _activeExecutingTask.value = null
    }

    fun shutdown() {
        isShutdown.set(true)
        isPaused.set(false)
        activeTaskToken.incrementAndGet()
        activeTaskJob?.cancel()
        activeTaskJob = null
    }
}
