package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.controller.AartiMoodMode
import com.example.data.ChatHistoryItem
import com.example.data.JournalEntryItem
import com.example.data.MemoryItem
import com.example.ui.Screen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceDark

private enum class MenuModalType { NONE, CHAT, JOURNAL, MEMORIES, STUDY, MUSIC, WEATHER }

@Composable
fun MenuScreen(
    activeMood: AartiMoodMode,
    assistantResponseText: String,
    attachedPhotoBitmap: Bitmap?,
    journalEntries: List<JournalEntryItem>,
    memories: List<MemoryItem>,
    chatHistory: List<ChatHistoryItem>,
    isNeonLightsEnabled: Boolean,
    onSelectMood: (AartiMoodMode) -> Unit,
    onCommandExecute: (String) -> Unit,
    onDialPhone: (String) -> Unit,
    onPhotoSelected: (Uri) -> Unit,
    onClearAttachedPhoto: () -> Unit,
    onAddJournal: (String, String) -> Unit,
    onDeleteJournal: (Long) -> Unit,
    onAddMemory: (String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearChat: () -> Unit,
    onToggleNeonLights: () -> Unit,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var activeModal by remember { mutableStateOf(MenuModalType.NONE) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF16062E), Color(0xFF0A0318), Color(0xFF190734))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("menu_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "DG AI Menu",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "All Features, Social Apps & Personal Space",
                            color = Color(0xFFE0AAFF),
                            fontSize = 11.5.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = activeMood.primaryColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, activeMood.primaryColor)
                ) {
                    Text(
                        text = "${activeMood.emoji} ${activeMood.title}",
                        color = activeMood.primaryColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // 0. DG AI User Dashboard & Creative AI Studios
            MenuCategoryHeader("User Dashboard, AI Studios & Credits")
            MenuTileGrid(
                items = listOf(
                    MenuTileData("User Dashboard", "All 10 Core AI Areas", Icons.Rounded.GridView, NeonCyan, "menu_item_dashboard") {
                        onNavigate(Screen.Dashboard)
                    },
                    MenuTileData("AI Voice Studio", "Aarti Female & Male AI", Icons.Rounded.Psychology, NeonPurple, "menu_item_voice_gen") {
                        onNavigate(Screen.VoiceGeneration)
                    },
                    MenuTileData("Voice Testing Lab", "Test Female, Male & Hindi", Icons.Rounded.PlayArrow, Color(0xFFFF69B4), "menu_item_voice_tester") {
                        onNavigate(Screen.VoiceTester)
                    },
                    MenuTileData("AI Video Gen", "Storyboard & Narration", Icons.Rounded.PlayArrow, Color(0xFF38BDF8), "menu_item_video_gen") {
                        onNavigate(Screen.VideoGeneration)
                    },
                    MenuTileData("AI Image Gen", "Gemini Nano Banana 2.1", Icons.Rounded.AddPhotoAlternate, Color(0xFFFFD600), "menu_item_image_gen") {
                        onNavigate(Screen.ImageGeneration)
                    },
                    MenuTileData("Subscriptions", "₹99 to ₹999 Monthly Plans", Icons.Rounded.ThumbUp, Color(0xFFFB923C), "menu_item_subscriptions") {
                        onNavigate(Screen.SubscriptionPlans)
                    },
                    MenuTileData("Usage Credits", "Quotas & Credit Ledger", Icons.Rounded.AutoStories, Color(0xFF00E676), "menu_item_credits") {
                        onNavigate(Screen.UsageCredits)
                    }
                )
            )

            // 1. Social & Messaging Apps
            MenuCategoryHeader("Social, Video & Calling")
            MenuTileGrid(
                items = listOf(
                    MenuTileData("YouTube", "Auto Studio & Videos", Icons.Rounded.PlayArrow, Color(0xFFFF1744), "menu_item_youtube") {
                        onNavigate(Screen.YouTubeAutomation)
                    },
                    MenuTileData("Instagram", "Reels & DM Bot", Icons.Rounded.CameraAlt, Color(0xFFFF2A85), "menu_item_instagram") {
                        onCommandExecute("Instagram reels chalao")
                    },
                    MenuTileData("Facebook", "Reels & Feed", Icons.Rounded.ThumbUp, Color(0xFF2979FF), "menu_item_facebook") {
                        onCommandExecute("Facebook reels chalao")
                    },
                    MenuTileData("WhatsApp", "Messages & Quick Reply", Icons.AutoMirrored.Rounded.Chat, Color(0xFF00E676), "menu_item_whatsapp") {
                        onCommandExecute("WhatsApp kholo")
                    },
                    MenuTileData("Calling Features", "Smart Dialer & Call Guard", Icons.Rounded.Call, Color(0xFF00E5FF), "menu_item_calling") {
                        onDialPhone("")
                    },
                    MenuTileData("Chat & Vision", "Ask Aarti + Photo Analysis", Icons.Rounded.Psychology, Color(0xFFE040FB), "menu_item_chat") {
                        activeModal = MenuModalType.CHAT
                    }
                )
            )

            // 2. Daily Companion & Productivity
            MenuCategoryHeader("Daily Companion & Learning")
            MenuTileGrid(
                items = listOf(
                    MenuTileData("Music", "Play Songs & Mood Audio", Icons.Rounded.MusicNote, Color(0xFFFF4081), "menu_item_music") {
                        activeModal = MenuModalType.MUSIC
                    },
                    MenuTileData("Study", "Tutor, Notes & Focus Mode", Icons.Rounded.School, Color(0xFF40C4FF), "menu_item_study") {
                        activeModal = MenuModalType.STUDY
                    },
                    MenuTileData("Weather", "Live Forecast & Sky Check", Icons.Rounded.WbSunny, Color(0xFFFFD740), "menu_item_weather") {
                        activeModal = MenuModalType.WEATHER
                    },
                    MenuTileData("Journal", "Write & Reflect Daily", Icons.Rounded.Book, Color(0xFFFF80AB), "menu_item_journal") {
                        activeModal = MenuModalType.JOURNAL
                    },
                    MenuTileData("Memories", "Saved Facts & Moments", Icons.Rounded.AutoStories, Color(0xFFB388FF), "menu_item_memories") {
                        activeModal = MenuModalType.MEMORIES
                    },
                    MenuTileData("Upload Photo", "Analyze Any Photo", Icons.Rounded.AddPhotoAlternate, NeonCyan, "menu_item_photo_upload") {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
            )

            // 3. System, Security & Controls
            MenuCategoryHeader("Settings, Permissions & Future Tools")
            MenuTileGrid(
                items = listOf(
                    MenuTileData("Settings", "API Key, Voice & Lockscreen", Icons.Rounded.Settings, Color(0xFF00F0FF), "menu_item_settings") {
                        onNavigate(Screen.Settings)
                    },
                    MenuTileData("Permissions", "Microphone, Camera & Audio", Icons.Rounded.Security, Color(0xFFFFAB40), "menu_item_permissions") {
                        onNavigate(Screen.PermissionsViewer)
                    },
                    MenuTileData("Profile & Voice", "2 Ultra-Natural Voices", Icons.Rounded.Person, Color(0xFFEA80FC), "menu_item_profile") {
                        onNavigate(Screen.Profile)
                    },
                    MenuTileData("Phone Guard", "Touch Alert & Protection", Icons.Rounded.Shield, Color(0xFFFF5252), "menu_item_phone_guard") {
                        onNavigate(Screen.PhoneGuard)
                    },
                    MenuTileData("All Actions", "Voice Commands Registry", Icons.Rounded.GridView, Color(0xFF69F0AE), "menu_item_actions") {
                        onNavigate(Screen.ActionsDirectory)
                    },
                    MenuTileData(
                        title = if (isNeonLightsEnabled) "Neon Glow: ON" else "Neon Glow: OFF",
                        subtitle = "Toggle Screen Lighting",
                        icon = Icons.Rounded.LightMode,
                        accent = NeonPurple,
                        tag = "menu_item_neon_toggle"
                    ) {
                        onToggleNeonLights()
                    },
                    MenuTileData("Fingerprint Wall", "120+ Live Designs", Icons.Rounded.Fingerprint, NeonCyan, "menu_item_wallpaper_preview") {
                        onNavigate(Screen.WallpaperPreview)
                    },
                    MenuTileData("3D Gestures", "5,000-Particle Hand FX", Icons.Rounded.PanTool, Color(0xFF9EFF00), "menu_item_gesture_particles") {
                        onNavigate(Screen.GestureParticles)
                    }
                )
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Modal dialogs for interactive Menu features (Chat, Journal, Memories, Study, Music, Weather)
    when (activeModal) {
        MenuModalType.CHAT -> ChatVisionDialog(
            activeMood = activeMood,
            chatHistory = chatHistory,
            assistantResponseText = assistantResponseText,
            attachedPhotoBitmap = attachedPhotoBitmap,
            onPickPhoto = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onClearPhoto = onClearAttachedPhoto,
            onSendMessage = { msg -> onCommandExecute(msg) },
            onClearChat = onClearChat,
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.JOURNAL -> JournalDialog(
            entries = journalEntries,
            onAdd = onAddJournal,
            onDelete = onDeleteJournal,
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.MEMORIES -> MemoriesDialog(
            memories = memories,
            onAdd = onAddMemory,
            onDelete = onDeleteMemory,
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.STUDY -> QuickPromptToolDialog(
            title = "Study Assistant 📚",
            hint = "Ask Aarti to explain any topic, math step, or coding concept...",
            presets = listOf(
                "Class mode chalu karo aur focus tips do",
                "Newton ke motion laws saral Hindi me samjhao",
                "English speaking practice ke liye 3 sentences do"
            ),
            onSubmit = { query ->
                onCommandExecute(query)
                activeModal = MenuModalType.NONE
            },
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.MUSIC -> QuickPromptToolDialog(
            title = "Music & Mood Audio 🎵",
            hint = "Enter song, artist, or mood to play...",
            presets = listOf(
                "YouTube par Bollywood romantic songs chalao",
                "YouTube par Arijit Singh songs chalao",
                "Relaxing lo-fi study music open karo"
            ),
            onSubmit = { query ->
                onCommandExecute(query)
                activeModal = MenuModalType.NONE
            },
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.WEATHER -> QuickPromptToolDialog(
            title = "Weather Check ☀️",
            hint = "Enter city name to check live weather...",
            presets = listOf(
                "Aaj ka mausam kaisa hai?",
                "Google search Delhi weather today",
                "Google search Mumbai weather forecast"
            ),
            onSubmit = { query ->
                val cmd = if (!query.lowercase().contains("weather") && !query.lowercase().contains("mausam")) {
                    "Google search $query weather today"
                } else query
                onCommandExecute(cmd)
                activeModal = MenuModalType.NONE
            },
            onDismiss = { activeModal = MenuModalType.NONE }
        )

        MenuModalType.NONE -> {}
    }
}

private data class MenuTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun MenuCategoryHeader(title: String) {
    Text(
        text = title,
        color = Color(0xFFFF80D5),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp
    )
}

@Composable
private fun MenuTileGrid(items: List<MenuTileData>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF190B33),
                        border = BorderStroke(1.dp, item.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = item.onClick)
                            .testTag(item.tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(item.accent.copy(alpha = 0.18f))
                                    .border(1.dp, item.accent.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.accent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ChatVisionDialog(
    activeMood: AartiMoodMode,
    chatHistory: List<ChatHistoryItem>,
    assistantResponseText: String,
    attachedPhotoBitmap: Bitmap?,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Chat with Aarti (${activeMood.emoji})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onClearChat) { Text("Clear", color = Color(0xFFFF80AB), fontSize = 12.sp) }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (attachedPhotoBitmap != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF21113C))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(
                                bitmap = attachedPhotoBitmap.asImageBitmap(),
                                contentDescription = "Attached Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Text("Photo attached", color = NeonCyan, fontSize = 12.sp)
                        }
                        TextButton(onClick = onClearPhoto) { Text("Remove", color = Color(0xFFFF5252), fontSize = 11.sp) }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 210.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (chatHistory.isEmpty()) {
                        Text(assistantResponseText, color = Color(0xFFE0AAFF), fontSize = 13.sp)
                    } else {
                        chatHistory.takeLast(12).forEach { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (msg.isUser) Color(0xFF2B1452) else Color(0xFF151E3D),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = (if (msg.isUser) "You: " else "Aarti: ") + msg.text,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onPickPhoto) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick Photo", tint = NeonCyan)
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Type message...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF190E32),
                            unfocusedContainerColor = Color(0xFF190E32),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendMessage(inputText)
                                inputText = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = activeMood.primaryColor)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
        }
    )
}

@Composable
private fun JournalDialog(
    entries: List<JournalEntryItem>,
    onAdd: (String, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Personal Journal 📓", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Title", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("Write your thoughts...", fontSize = 12.sp) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (content.isNotBlank()) {
                            onAdd(title, content)
                            title = ""
                            content = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2A85)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Journal Entry")
                }

                Column(
                    modifier = Modifier
                        .heightIn(max = 170.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entries.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1F1038),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.title} • ${item.moodTag}", color = Color(0xFFFF80AB), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Text(item.content, color = Color.White, fontSize = 12.sp)
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = Color.White) }
        }
    )
}

@Composable
private fun MemoriesDialog(
    memories: List<MemoryItem>,
    onAdd: (String, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Aarti Memories ✨", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Add something for Aarti to remember...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (note.isNotBlank()) {
                            onAdd(note, "Personal")
                            note = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D4EDD)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Memory")
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    memories.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1F1038),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.note, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = Color.White) }
        }
    )
}

@Composable
private fun QuickPromptToolDialog(
    title: String,
    hint: String,
    presets: List<String>,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(hint, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                presets.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF21103C),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSubmit(preset) }
                    ) {
                        Text(
                            text = preset,
                            color = Color(0xFFE0AAFF),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (query.isNotBlank()) onSubmit(query)
                }
            ) {
                Text("Ask Aarti")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
        }
    )
}
