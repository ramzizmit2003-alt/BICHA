package com.nexohub.bicha.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexohub.bicha.data.*
import com.nexohub.bicha.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun BichaApp(
    repository: BichaRepository,
    supabaseClient: SupabaseChatClient
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var language by remember { mutableStateOf(repository.getLanguage()) }
    var themeMode by remember { mutableStateOf(repository.getThemeMode()) }
    var activeTab by remember { mutableStateOf(AppTab.CHAT) }
    var displayName by remember { mutableStateOf(repository.getDisplayName()) }
    val deviceId = remember { repository.getDeviceId() }

    var supabaseConfig by remember { mutableStateOf(repository.getSupabaseConfig()) }
    var statusText by remember { mutableStateOf("") }
    var isTesting by remember { mutableStateOf(false) }

    var rooms by remember { mutableStateOf(repository.loadRooms()) }
    var activeRoomId by remember { mutableStateOf(rooms.firstOrNull()?.id ?: "general") }
    var allMessages by remember { mutableStateOf(repository.loadMessages()) }
    var likedIds by remember { mutableStateOf(repository.getLikedIds()) }

    var searchQuery by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }
    var showNewRoomDialog by remember { mutableStateOf(false) }
    var newRoomName by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }

    val tr = stringsFor(language)
    val layoutDir = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val isOnlineActive = supabaseConfig.enabled && supabaseConfig.isConfigured
    val activeRoom = rooms.find { it.id == activeRoomId } ?: rooms.firstOrNull()
    val roomMessages = remember(allMessages, activeRoomId, likedIds) {
        allMessages.filter { it.roomId == activeRoomId }
            .map { it.copy(likedByMe = it.id in likedIds) }
    }

    fun syncFromCloud(silent: Boolean = true) {
        if (!isOnlineActive) return
        scope.launch {
            if (!silent) isSyncing = true
            when (val rRes = supabaseClient.fetchRooms(supabaseConfig)) {
                is CloudResult.Ok -> {
                    if (rRes.value.isNotEmpty()) {
                        rooms = rRes.value
                        repository.saveRooms(rooms)
                        if (rooms.none { it.id == activeRoomId }) {
                            activeRoomId = rooms.first().id
                        }
                    }
                }
                is CloudResult.Err -> {
                    if (!silent) statusText = rRes.message
                }
            }
            when (val mRes = supabaseClient.fetchMessages(supabaseConfig, activeRoomId)) {
                is CloudResult.Ok -> {
                    val others = allMessages.filter { it.roomId != activeRoomId }
                    allMessages = others + mRes.value
                    repository.saveMessages(allMessages)
                }
                is CloudResult.Err -> {
                    if (!silent) statusText = mRes.message
                }
            }
            isSyncing = false
        }
    }

    // Periodic polling for live online messages via Supabase
    LaunchedEffect(activeRoomId, supabaseConfig.enabled, supabaseConfig.url, supabaseConfig.anonKey) {
        if (!isOnlineActive) return@LaunchedEffect
        while (true) {
            syncFromCloud(silent = true)
            delay(3000L)
        }
    }

    BichaTheme(themeMode = themeMode) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(
                        containerColor = if (themeMode == ThemeMode.LIGHT) BichaGhostWhite else Color(0xFF0E0A19),
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = activeTab == AppTab.CHATS,
                            onClick = { activeTab = AppTab.CHATS },
                            icon = { Icon(Icons.Filled.Forum, contentDescription = tr.tabChats) },
                            label = { Text(tr.tabChats) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BichaGhostWhite,
                                selectedTextColor = BichaLavender,
                                indicatorColor = BichaElectricViolet
                            )
                        )
                        NavigationBarItem(
                            selected = activeTab == AppTab.CHAT,
                            onClick = { activeTab = AppTab.CHAT },
                            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = tr.tabChat) },
                            label = { Text(tr.tabChat) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BichaGhostWhite,
                                selectedTextColor = BichaLavender,
                                indicatorColor = BichaElectricViolet
                            )
                        )
                        NavigationBarItem(
                            selected = activeTab == AppTab.SETTINGS,
                            onClick = { activeTab = AppTab.SETTINGS },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = tr.tabSettings) },
                            label = { Text(tr.tabSettings) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BichaGhostWhite,
                                selectedTextColor = BichaLavender,
                                indicatorColor = BichaElectricViolet
                            )
                        )
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    when (activeTab) {
                        AppTab.CHATS -> ChatsListScreen(
                            tr = tr,
                            rooms = rooms,
                            activeRoomId = activeRoomId,
                            allMessages = allMessages,
                            searchQuery = searchQuery,
                            isOnline = isOnlineActive,
                            onSearchChange = { searchQuery = it },
                            onSelectRoom = {
                                activeRoomId = it.id
                                activeTab = AppTab.CHAT
                            },
                            onDeleteRoom = { room ->
                                if (rooms.size <= 1) return@ChatsListScreen
                                rooms = rooms.filter { it.id != room.id }
                                allMessages = allMessages.filter { it.roomId != room.id }
                                if (activeRoomId == room.id) activeRoomId = rooms.first().id
                                repository.saveRooms(rooms)
                                repository.saveMessages(allMessages)
                                if (isOnlineActive) {
                                    scope.launch { supabaseClient.deleteRoom(supabaseConfig, room.id) }
                                }
                            },
                            onNewRoom = {
                                newRoomName = ""
                                showNewRoomDialog = true
                            },
                            onToggleLang = {
                                language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                repository.setLanguage(language)
                            },
                            langLabel = if (language == AppLanguage.AR) "EN" else "AR"
                        )

                        AppTab.CHAT -> ChatConversationScreen(
                            tr = tr,
                            roomName = activeRoom?.name ?: "BICHA",
                            messages = roomMessages,
                            deviceId = deviceId,
                            isOnline = isOnlineActive,
                            isSyncing = isSyncing,
                            composerText = composerText,
                            onBack = { activeTab = AppTab.CHATS },
                            onSync = { syncFromCloud(silent = false) },
                            onToggleLang = {
                                language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                repository.setLanguage(language)
                            },
                            langLabel = if (language == AppLanguage.AR) "EN" else "AR",
                            onComposerChange = { composerText = it },
                            onSend = {
                                val text = composerText.trim()
                                if (text.isEmpty()) return@ChatConversationScreen
                                val msg = ChatMessage(
                                    id = "m_" + UUID.randomUUID().toString().replace("-", "").take(12),
                                    roomId = activeRoomId,
                                    senderName = displayName,
                                    senderId = deviceId,
                                    content = text,
                                    createdAt = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                                    likes = 0
                                )
                                allMessages = allMessages + msg
                                repository.saveMessages(allMessages)
                                composerText = ""

                                if (isOnlineActive) {
                                    scope.launch {
                                        val res = supabaseClient.sendMessage(supabaseConfig, msg)
                                        if (res is CloudResult.Err) {
                                            Toast.makeText(context, "${tr.sendFailed}: ${res.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            onCopy = { msg ->
                                clipboard.setText(AnnotatedString(msg.content))
                                Toast.makeText(context, tr.copied, Toast.LENGTH_SHORT).show()
                            },
                            onLike = { msg ->
                                val nowLiked = msg.id !in likedIds
                                likedIds = if (nowLiked) likedIds + msg.id else likedIds - msg.id
                                repository.setLikedIds(likedIds)
                                val newLikes = (msg.likes + if (nowLiked) 1 else -1).coerceAtLeast(0)
                                allMessages = allMessages.map {
                                    if (it.id == msg.id) it.copy(likes = newLikes, likedByMe = nowLiked) else it
                                }
                                repository.saveMessages(allMessages)
                                if (isOnlineActive) {
                                    scope.launch { supabaseClient.updateLikes(supabaseConfig, msg.id, newLikes) }
                                }
                            },
                            onDelete = { msg ->
                                allMessages = allMessages.filter { it.id != msg.id }
                                repository.saveMessages(allMessages)
                                if (isOnlineActive) {
                                    scope.launch { supabaseClient.deleteMessage(supabaseConfig, msg.id) }
                                }
                            }
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            tr = tr,
                            displayName = displayName,
                            language = language,
                            themeMode = themeMode,
                            config = supabaseConfig,
                            statusText = statusText,
                            isTesting = isTesting,
                            onSaveName = {
                                displayName = it.trim().ifBlank { "BICHA User" }
                                repository.setDisplayName(displayName)
                                Toast.makeText(context, tr.savedToast, Toast.LENGTH_SHORT).show()
                            },
                            onSetLanguage = {
                                language = it
                                repository.setLanguage(it)
                            },
                            onSetTheme = {
                                themeMode = it
                                repository.setThemeMode(it)
                            },
                            onSaveConfig = { newCfg ->
                                supabaseConfig = newCfg
                                repository.saveSupabaseConfig(newCfg)
                                Toast.makeText(context, tr.savedToast, Toast.LENGTH_SHORT).show()
                                if (newCfg.enabled && newCfg.isConfigured) {
                                    syncFromCloud(silent = false)
                                }
                            },
                            onTestConnection = { newCfg ->
                                isTesting = true
                                statusText = tr.testing
                                scope.launch {
                                    val res = supabaseClient.testConnection(newCfg)
                                    isTesting = false
                                    statusText = when (res) {
                                        is CloudResult.Ok -> "OK · ${res.value}"
                                        is CloudResult.Err -> "Error · ${res.message}"
                                    }
                                }
                            }
                        )
                    }
                }
            }

            if (showNewRoomDialog) {
                AlertDialog(
                    onDismissRequest = { showNewRoomDialog = false },
                    title = { Text(tr.newRoom) },
                    text = {
                        OutlinedTextField(
                            value = newRoomName,
                            onValueChange = { newRoomName = it },
                            placeholder = { Text(tr.roomNamePlaceholder) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val clean = newRoomName.trim()
                                if (clean.isNotEmpty()) {
                                    val room = ChatRoom(
                                        id = "r_" + UUID.randomUUID().toString().replace("-", "").take(10),
                                        name = clean
                                    )
                                    rooms = listOf(room) + rooms
                                    activeRoomId = room.id
                                    repository.saveRooms(rooms)
                                    if (isOnlineActive) {
                                        scope.launch { supabaseClient.createRoom(supabaseConfig, room) }
                                    }
                                    showNewRoomDialog = false
                                    activeTab = AppTab.CHAT
                                }
                            }
                        ) { Text(tr.create) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNewRoomDialog = false }) { Text(tr.cancel) }
                    }
                )
            }
        }
    }
}

@Composable
private fun BrandBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet))
            )
            .border(1.dp, BichaElectricViolet.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.ChatBubbleOutline,
            contentDescription = "BICHA",
            tint = BichaGhostWhite,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ChatsListScreen(
    tr: BichaStrings,
    rooms: List<ChatRoom>,
    activeRoomId: String,
    allMessages: List<ChatMessage>,
    searchQuery: String,
    isOnline: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectRoom: (ChatRoom) -> Unit,
    onDeleteRoom: (ChatRoom) -> Unit,
    onNewRoom: () -> Unit,
    onToggleLang: () -> Unit,
    langLabel: String
) {
    val filtered = remember(rooms, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) rooms else rooms.filter { it.name.lowercase().contains(q) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrandBadge()
                    Column {
                        Text("BICHA", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (isOnline) tr.onlineSupabase else tr.localMode,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onToggleLang,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) { Text(langLabel, fontWeight = FontWeight.Bold) }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(tr.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(tr.roomsEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { room ->
                        val lastMsg = allMessages.lastOrNull { it.roomId == room.id }
                        val selected = room.id == activeRoomId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) BichaElectricViolet.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) BichaElectricViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectRoom(room) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BrandBadge()
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    room.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    lastMsg?.content ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (rooms.size > 1) {
                                IconButton(onClick = { onDeleteRoom(room) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = tr.delete,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onNewRoom,
            containerColor = BichaElectricViolet,
            contentColor = BichaGhostWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = tr.newRoom)
        }
    }
}

@Composable
private fun ChatConversationScreen(
    tr: BichaStrings,
    roomName: String,
    messages: List<ChatMessage>,
    deviceId: String,
    isOnline: Boolean,
    isSyncing: Boolean,
    composerText: String,
    onBack: () -> Unit,
    onSync: () -> Unit,
    onToggleLang: () -> Unit,
    langLabel: String,
    onComposerChange: (String) -> Unit,
    onSend: () -> Unit,
    onCopy: (ChatMessage) -> Unit,
    onLike: (ChatMessage) -> Unit,
    onDelete: (ChatMessage) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(roomName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (isOnline) tr.onlineSupabase else tr.localMode,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isOnline) {
                IconButton(onClick = onSync) {
                    Icon(
                        if (isSyncing) Icons.Filled.HourglassTop else Icons.Filled.Refresh,
                        contentDescription = tr.syncNow
                    )
                }
            }
            TextButton(onClick = onToggleLang) {
                Text(langLabel, fontWeight = FontWeight.Bold)
            }
        }

        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(tr.noMessagesYet, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == deviceId
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.Start else Alignment.End
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isMine) {
                                        Brush.linearGradient(listOf(BichaElectricViolet, BichaRoyalViolet))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surface,
                                                MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        )
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (!isMine) {
                                    Text(
                                        msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BichaVioletGlow
                                    )
                                }
                                Text(
                                    msg.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isMine) BichaGhostWhite else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (msg.createdAt.isNotBlank()) {
                                Text(
                                    msg.createdAt.take(16),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { onLike(msg) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    if (msg.likes > 0) "♥ ${msg.likes}" else "♡",
                                    fontSize = 12.sp,
                                    color = if (msg.likedByMe) BichaVioletGlow else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { onCopy(msg) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text(tr.copy, fontSize = 11.sp) }
                            TextButton(
                                onClick = { onDelete(msg) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text(tr.delete, fontSize = 11.sp, color = Color(0xFFF87171)) }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = composerText,
                onValueChange = onComposerChange,
                placeholder = { Text(tr.messagePlaceholder) },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onSend,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(BichaElectricViolet)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = tr.send,
                    tint = BichaGhostWhite
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    tr: BichaStrings,
    displayName: String,
    language: AppLanguage,
    themeMode: ThemeMode,
    config: SupabaseConfig,
    statusText: String,
    isTesting: Boolean,
    onSaveName: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSaveConfig: (SupabaseConfig) -> Unit,
    onTestConnection: (SupabaseConfig) -> Unit
) {
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var urlDraft by remember(config.url) { mutableStateOf(config.url) }
    var keyDraft by remember(config.anonKey) { mutableStateOf(config.anonKey) }
    var enabledDraft by remember(config.enabled) { mutableStateOf(config.enabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(tr.settingsTitle, style = MaterialTheme.typography.titleLarge)

        // Profile
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.profileCard, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(tr.displayNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { onSaveName(nameDraft) }) { Text(tr.saveName) }
            }
        }

        // Language
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.languageCard, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = language == AppLanguage.AR,
                        onClick = { onSetLanguage(AppLanguage.AR) },
                        label = { Text("العربية") }
                    )
                    FilterChip(
                        selected = language == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English") }
                    )
                }
            }
        }

        // Theme
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.themeCard, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ThemeMode.DARK, ThemeMode.AMOLED, ThemeMode.LIGHT, ThemeMode.SYSTEM).forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        // Supabase Cloud Messaging
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.supabaseCard, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    label = { Text(tr.supabaseUrlLabel) },
                    placeholder = { Text("https://xxxx.supabase.co") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text(tr.supabaseKeyLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr.enableOnlineSync, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabledDraft, onCheckedChange = { enabledDraft = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onSaveConfig(SupabaseConfig(url = urlDraft, anonKey = keyDraft, enabled = enabledDraft))
                    }) { Text(tr.saveSupabase) }
                    OutlinedButton(
                        enabled = !isTesting,
                        onClick = {
                            onTestConnection(SupabaseConfig(url = urlDraft, anonKey = keyDraft, enabled = enabledDraft))
                        }
                    ) { Text(if (isTesting) tr.testing else tr.testConnection) }
                }
                if (statusText.isNotBlank()) {
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (statusText.startsWith("OK")) Color(0xFF34D399) else Color(0xFFF87171)
                    )
                }
            }
        }
    }
}
