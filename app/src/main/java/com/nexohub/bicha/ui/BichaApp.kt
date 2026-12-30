package com.nexohub.bicha.ui

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexohub.bicha.data.*
import com.nexohub.bicha.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private fun parseIsoDate(iso: String): Date? {
    if (iso.isBlank()) return null
    return runCatching {
        val cleaned = iso.substringBefore(".").substringBefore("+").replace("Z", "")
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(cleaned)
    }.getOrNull()
}

private fun formatBubbleTime(iso: String): String {
    val d = parseIsoDate(iso) ?: return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(d)
}

private fun formatDateHeader(iso: String, tr: BichaStrings): String {
    val d = parseIsoDate(iso) ?: return tr.todayLabel
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
    val targetKey = fmt.format(d)
    val cal = Calendar.getInstance()
    val todayKey = fmt.format(cal.time)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yestKey = fmt.format(cal.time)
    return when (targetKey) {
        todayKey -> tr.todayLabel
        yestKey -> tr.yesterdayLabel
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(d)
    }
}

private fun dateKey(iso: String): String {
    val d = parseIsoDate(iso) ?: return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    return SimpleDateFormat("yyyyMMdd", Locale.US).format(d)
}

private enum class HomeTab { CHATS, SETTINGS }

@Composable
fun BichaApp(
    repository: BichaRepository,
    supabase: SupabaseAuthAndChat,
    sessionState: MutableState<UserSession>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var language by remember { mutableStateOf(repository.getLanguage()) }
    var themeMode by remember { mutableStateOf(repository.getThemeMode()) }
    var petalsEnabled by remember { mutableStateOf(repository.isPetalsEnabled()) }
    var savedPin by remember { mutableStateOf(repository.getAppPin()) }
    var isUnlocked by remember { mutableStateOf(savedPin.isEmpty()) }
    var likedIds by remember { mutableStateOf(repository.getLikedIds()) }

    var homeTab by remember { mutableStateOf(HomeTab.CHATS) }
    var conversations by remember { mutableStateOf<List<DirectConversation>>(emptyList()) }
    var activeConv by remember { mutableStateOf<DirectConversation?>(null) }
    var messages by remember { mutableStateOf<List<DirectMessage>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<DirectMessage?>(null) }

    var showAddFriendDialog by remember { mutableStateOf(false) }
    var friendEmail by remember { mutableStateOf("") }
    var friendError by remember { mutableStateOf("") }
    var isSearchingFriend by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<DirectMessage?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }

    var showAttachDialog by remember { mutableStateOf(false) }
    var showStickerDialog by remember { mutableStateOf(false) }
    var showSecretDialog by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showMoodDialog by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val session = sessionState.value
    val tr = stringsFor(language)
    val layoutDir = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    fun refreshConversations() {
        if (!session.isSignedIn) return
        scope.launch {
            when (val res = supabase.fetchConversations()) {
                is CloudResult.Ok -> {
                    conversations = res.value
                    activeConv?.let { current ->
                        conversations.find { it.id == current.id }?.let { activeConv = it }
                    }
                }
                is CloudResult.Err -> Unit
            }
        }
    }

    fun refreshActiveMessages() {
        val conv = activeConv ?: return
        if (!session.isSignedIn) return
        scope.launch {
            when (val res = supabase.fetchMessages(conv.id)) {
                is CloudResult.Ok -> {
                    messages = res.value.map { it.copy(likedByMe = it.id in likedIds) }
                }
                is CloudResult.Err -> Unit
            }
        }
    }

    fun reactToMessage(msg: DirectMessage, emoji: String) {
        repository.setReactionEmoji(msg.id, emoji)
        val wasLiked = msg.id in likedIds
        if (!wasLiked) {
            likedIds = likedIds + msg.id
            repository.setLikedIds(likedIds)
        }
        val newLikes = if (wasLiked) msg.likes else (msg.likes + 1)
        messages = messages.map {
            if (it.id == msg.id) it.copy(likes = newLikes, likedByMe = true) else it
        }
        if (!wasLiked) {
            scope.launch { supabase.updateLikes(msg.id, newLikes) }
        }
    }

    fun toggleHeart(msg: DirectMessage) {
        val nowLiked = msg.id !in likedIds
        likedIds = if (nowLiked) likedIds + msg.id else likedIds - msg.id
        repository.setLikedIds(likedIds)
        if (nowLiked) repository.setReactionEmoji(msg.id, "❤️")
        val newLikes = (msg.likes + if (nowLiked) 1 else -1).coerceAtLeast(0)
        messages = messages.map {
            if (it.id == msg.id) it.copy(likes = newLikes, likedByMe = nowLiked) else it
        }
        scope.launch { supabase.updateLikes(msg.id, newLikes) }
    }

    fun shareChatBackup(conv: DirectConversation) {
        val text = buildString {
            appendLine("BICHA · ${conv.peerName}")
            appendLine()
            messages.forEach { m ->
                appendLine("[${formatBubbleTime(m.createdAt)}] ${m.senderName}: ${previewText(m.content, tr)}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "BICHA Chat Backup - ${conv.peerName}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, tr.backupChat))
        }
    }

    fun sendCurrentMessage(rawOverride: String? = null) {
        val conv = activeConv ?: return
        val body = (rawOverride ?: composerText).trim()
        if (body.isEmpty()) return
        val encoded = encodeReplyContent(replyingTo?.let { previewText(it.content, tr) }, body)
        val msg = DirectMessage(
            id = "m_" + UUID.randomUUID().toString().replace("-", "").take(16),
            conversationId = conv.id,
            senderId = session.userId,
            senderName = session.displayName,
            content = encoded,
            createdAt = "",
            likes = 0
        )
        messages = messages + msg
        if (rawOverride == null) composerText = ""
        replyingTo = null
        scope.launch {
            val res = supabase.sendMessage(msg)
            if (res is CloudResult.Err) {
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            } else {
                refreshActiveMessages()
                refreshConversations()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && activeConv != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) { compressImageUriToBase64(context, uri) }
                if (base64 == null) {
                    Toast.makeText(context, tr.imageTooLarge, Toast.LENGTH_SHORT).show()
                } else {
                    sendCurrentMessage(encodeImageMessage(base64))
                }
            }
        }
    }

    LaunchedEffect(session.userId) {
        if (!session.isSignedIn) return@LaunchedEffect
        while (true) {
            refreshConversations()
            delay(4000L)
        }
    }

    LaunchedEffect(session.userId, activeConv?.id) {
        if (!session.isSignedIn || activeConv == null) return@LaunchedEffect
        while (true) {
            refreshActiveMessages()
            delay(2500L)
        }
    }

    BichaTheme(themeMode = themeMode) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            when {
                !session.isSignedIn -> {
                    LoginScreen(
                        tr = tr,
                        petalsEnabled = petalsEnabled,
                        langLabel = if (language == AppLanguage.AR) "EN" else "AR",
                        onToggleLang = {
                            language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                            repository.setLanguage(language)
                        },
                        onSignInClick = {
                            if (!supabase.launchGoogleSignIn(context)) {
                                Toast.makeText(context, "Could not open browser", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                !isUnlocked && savedPin.isNotEmpty() -> {
                    PinLockScreen(
                        tr = tr,
                        expectedPin = savedPin,
                        petalsEnabled = petalsEnabled,
                        onUnlocked = { isUnlocked = true }
                    )
                }

                activeConv != null -> {
                    val conv = activeConv!!
                    DirectChatScreen(
                        tr = tr,
                        conv = conv,
                        messages = messages,
                        myUserId = session.userId,
                        petalsEnabled = petalsEnabled,
                        repository = repository,
                        composerText = composerText,
                        replyingTo = replyingTo,
                        onBack = {
                            activeConv = null
                            replyingTo = null
                            refreshConversations()
                        },
                        onShareBackup = { shareChatBackup(conv) },
                        onComposerChange = { composerText = it },
                        onCancelReply = { replyingTo = null },
                        onSend = { sendCurrentMessage() },
                        onQuickSend = { sendCurrentMessage(it) },
                        onOpenAttach = { showAttachDialog = true },
                        onOpenImage = { previewBitmap = it },
                        onVotePoll = { q, option ->
                            val voteBody = encodeReplyContent(q, "${tr.voteReplyPrefix}: $option")
                            sendCurrentMessage(voteBody)
                        },
                        onDoubleTapLike = { toggleHeart(it) },
                        onLongPressMessage = { selectedMessage = it }
                    )
                }

                else -> {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            NavigationBar(
                                containerColor = if (themeMode == ThemeMode.LIGHT) BichaGhostWhite else Color(0xFF0E0A19),
                                tonalElevation = 0.dp
                            ) {
                                NavigationBarItem(
                                    selected = homeTab == HomeTab.CHATS,
                                    onClick = { homeTab = HomeTab.CHATS },
                                    icon = { Icon(Icons.Filled.Forum, contentDescription = tr.tabChats) },
                                    label = { Text(tr.tabChats) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = BichaGhostWhite,
                                        selectedTextColor = BichaLavender,
                                        indicatorColor = BichaElectricViolet
                                    )
                                )
                                NavigationBarItem(
                                    selected = homeTab == HomeTab.SETTINGS,
                                    onClick = { homeTab = HomeTab.SETTINGS },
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
                        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                            when (homeTab) {
                                HomeTab.CHATS -> ChatsListScreen(
                                    tr = tr,
                                    conversations = conversations,
                                    searchQuery = searchQuery,
                                    petalsEnabled = petalsEnabled,
                                    langLabel = if (language == AppLanguage.AR) "EN" else "AR",
                                    onSearchChange = { searchQuery = it },
                                    onToggleLang = {
                                        language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                        repository.setLanguage(language)
                                    },
                                    onOpenConversation = { conv ->
                                        activeConv = conv
                                        messages = emptyList()
                                        replyingTo = null
                                        refreshActiveMessages()
                                    },
                                    onAddFriend = {
                                        friendEmail = ""
                                        friendError = ""
                                        showAddFriendDialog = true
                                    }
                                )

                                HomeTab.SETTINGS -> SettingsScreen(
                                    tr = tr,
                                    session = session,
                                    language = language,
                                    themeMode = themeMode,
                                    petalsEnabled = petalsEnabled,
                                    hasPin = savedPin.isNotEmpty(),
                                    onSaveName = { newName ->
                                        scope.launch {
                                            when (val res = supabase.updateOwnDisplayName(newName)) {
                                                is CloudResult.Ok -> {
                                                    sessionState.value = res.value
                                                    Toast.makeText(context, tr.savedToast, Toast.LENGTH_SHORT).show()
                                                }
                                                is CloudResult.Err -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onSetLanguage = {
                                        language = it
                                        repository.setLanguage(it)
                                    },
                                    onSetTheme = {
                                        themeMode = it
                                        repository.setThemeMode(it)
                                    },
                                    onTogglePetals = { enabled ->
                                        petalsEnabled = enabled
                                        repository.setPetalsEnabled(enabled)
                                    },
                                    onPinClick = { showPinDialog = true },
                                    onSignOut = {
                                        supabase.signOut()
                                        conversations = emptyList()
                                        activeConv = null
                                        messages = emptyList()
                                        sessionState.value = UserSession()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Long-Press Message Action Sheet with Multi-Emoji Bar
            selectedMessage?.let { target ->
                val isMine = target.senderId == session.userId
                val parsed = parseMessageContent(target.content)
                AlertDialog(
                    onDismissRequest = { selectedMessage = null },
                    containerColor = Color(0xFF1A142B),
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("❤️", "😂", "🥰", "😘", "🔥", "👍").forEach { emoji ->
                                Text(
                                    emoji,
                                    fontSize = 22.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            reactToMessage(target, emoji)
                                            selectedMessage = null
                                        }
                                        .padding(6.dp)
                                )
                            }
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ActionRow(icon = Icons.AutoMirrored.Filled.Reply, label = tr.reply, tint = BichaVioletGlow) {
                                replyingTo = target
                                selectedMessage = null
                            }
                            ActionRow(icon = Icons.Filled.ContentCopy, label = tr.copy, tint = BichaLavender) {
                                clipboard.setText(AnnotatedString(previewText(target.content, tr)))
                                Toast.makeText(context, tr.copied, Toast.LENGTH_SHORT).show()
                                selectedMessage = null
                            }
                            if (isMine) {
                                ActionRow(icon = Icons.Filled.DeleteOutline, label = tr.delete, tint = Color(0xFFF87171)) {
                                    messages = messages.filter { it.id != target.id }
                                    scope.launch { supabase.deleteMessage(target.id) }
                                    selectedMessage = null
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedMessage = null }) {
                            Text(tr.cancel, color = BichaVioletGlow)
                        }
                    }
                )
            }

            // Add Friend Dialog
            if (showAddFriendDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isSearchingFriend) showAddFriendDialog = false },
                    title = { Text(tr.addFriend) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = friendEmail,
                                onValueChange = {
                                    friendEmail = it
                                    friendError = ""
                                },
                                placeholder = { Text(tr.friendEmailPlaceholder) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (friendError.isNotBlank()) {
                                Text(friendError, color = Color(0xFFF87171), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !isSearchingFriend,
                            onClick = {
                                isSearchingFriend = true
                                friendError = ""
                                scope.launch {
                                    when (val found = supabase.findFriendByEmail(friendEmail)) {
                                        is CloudResult.Err -> {
                                            isSearchingFriend = false
                                            friendError = found.message
                                        }
                                        is CloudResult.Ok -> {
                                            when (val convRes = supabase.startOrGetConversation(found.value)) {
                                                is CloudResult.Err -> {
                                                    isSearchingFriend = false
                                                    friendError = convRes.message
                                                }
                                                is CloudResult.Ok -> {
                                                    isSearchingFriend = false
                                                    showAddFriendDialog = false
                                                    activeConv = convRes.value
                                                    refreshConversations()
                                                    refreshActiveMessages()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        ) { Text(if (isSearchingFriend) tr.searching else tr.findAndChat) }
                    },
                    dismissButton = {
                        TextButton(enabled = !isSearchingFriend, onClick = { showAddFriendDialog = false }) {
                            Text(tr.cancel)
                        }
                    }
                )
            }

            // Attachment & Special Send Dialogs (v3.1.0)
            if (showAttachDialog) {
                AttachOptionsDialog(
                    tr = tr,
                    onDismiss = { showAttachDialog = false },
                    onPickPhoto = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenStickers = { showStickerDialog = true },
                    onOpenSecret = { showSecretDialog = true },
                    onOpenCard = { showCardDialog = true },
                    onOpenPoll = { showPollDialog = true },
                    onOpenMood = { showMoodDialog = true }
                )
            }
            if (showStickerDialog) {
                StickerPickerDialog(
                    tr = tr,
                    onDismiss = { showStickerDialog = false },
                    onSelectSticker = { emoji, label -> sendCurrentMessage(encodeStickerMessage(emoji, label)) }
                )
            }
            if (showSecretDialog) {
                SecretMessageDialog(
                    tr = tr,
                    onDismiss = { showSecretDialog = false },
                    onSendSecret = { text -> sendCurrentMessage(encodeSecretMessage(text)) }
                )
            }
            if (showCardDialog) {
                LoveCardDialog(
                    tr = tr,
                    onDismiss = { showCardDialog = false },
                    onSendCard = { text -> sendCurrentMessage(encodeCardMessage(text)) }
                )
            }
            if (showPollDialog) {
                PollComposerDialog(
                    tr = tr,
                    onDismiss = { showPollDialog = false },
                    onSendPoll = { q, opts -> sendCurrentMessage(encodePollMessage(q, opts)) }
                )
            }
            if (showMoodDialog) {
                MoodPickerDialog(
                    tr = tr,
                    onDismiss = { showMoodDialog = false },
                    onSelectMood = { mood -> sendCurrentMessage(mood) }
                )
            }
            previewBitmap?.let { bmp ->
                ImagePreviewDialog(bitmap = bmp, onDismiss = { previewBitmap = null })
            }

            // Set / Remove PIN Dialog
            if (showPinDialog) {
                var pinDraft by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showPinDialog = false },
                    title = { Text(tr.pinSetTitle) },
                    text = {
                        OutlinedTextField(
                            value = pinDraft,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinDraft = it },
                            placeholder = { Text(tr.pinPlaceholder) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            enabled = pinDraft.length == 4,
                            onClick = {
                                savedPin = pinDraft
                                repository.setAppPin(pinDraft)
                                isUnlocked = true
                                showPinDialog = false
                                Toast.makeText(context, tr.savedToast, Toast.LENGTH_SHORT).show()
                            }
                        ) { Text(tr.save) }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (savedPin.isNotEmpty()) {
                                TextButton(onClick = {
                                    savedPin = ""
                                    repository.setAppPin("")
                                    showPinDialog = false
                                    Toast.makeText(context, tr.savedToast, Toast.LENGTH_SHORT).show()
                                }) { Text(tr.removePin, color = Color(0xFFF87171)) }
                            }
                            TextButton(onClick = { showPinDialog = false }) { Text(tr.cancel) }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, color = tint)
    }
}

@Composable
private fun BrandBadge(sizeDp: Int = 40) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.3f).dp))
            .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
            .border(1.dp, BichaElectricViolet.copy(alpha = 0.7f), RoundedCornerShape((sizeDp * 0.3f).dp)),
        contentAlignment = Alignment.Center
    ) {
        CatChatIcon(size = (sizeDp * 0.68f).dp)
    }
}

@Composable
private fun PinLockScreen(
    tr: BichaStrings,
    expectedPin: String,
    petalsEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BichaObsidian, Color(0xFF1E1042), BichaRoyalViolet)))
    ) {
        if (petalsEnabled) SubtleFloralAmbient(intensity = 0.9f)
        Column(
            modifier = Modifier.align(Alignment.Center).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BrandBadge(sizeDp = 64)
            Text(tr.pinEnterTitle, style = MaterialTheme.typography.titleMedium, color = BichaGhostWhite)
            OutlinedTextField(
                value = entered,
                onValueChange = {
                    if (it.length <= 4 && it.all(Char::isDigit)) {
                        entered = it
                        wrong = false
                        if (it.length == 4) {
                            if (it == expectedPin) onUnlocked()
                            else {
                                wrong = true
                                entered = ""
                            }
                        }
                    }
                },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.width(180.dp)
            )
            if (wrong) {
                Text(tr.pinWrong, color = Color(0xFFF87171), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LoginScreen(
    tr: BichaStrings,
    petalsEnabled: Boolean,
    langLabel: String,
    onToggleLang: () -> Unit,
    onSignInClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BichaObsidian, Color(0xFF1E1042), BichaRoyalViolet)))
    ) {
        if (petalsEnabled) SubtleFloralAmbient(intensity = 1.2f)
        Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            TextButton(onClick = onToggleLang, modifier = Modifier.align(Alignment.TopEnd)) {
                Text(langLabel, color = BichaLavender, fontWeight = FontWeight.Bold)
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                BrandBadge(sizeDp = 84)
                Text(tr.loginTitle, style = MaterialTheme.typography.titleLarge, fontSize = 28.sp, color = BichaGhostWhite)
                Text(tr.loginSubtitle, style = MaterialTheme.typography.bodyLarge, color = BichaLavender, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onSignInClick,
                    colors = ButtonDefaults.buttonColors(containerColor = BichaElectricViolet, contentColor = BichaGhostWhite),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.Filled.AccountCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(tr.signInGoogle, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun ChatsListScreen(
    tr: BichaStrings,
    conversations: List<DirectConversation>,
    searchQuery: String,
    petalsEnabled: Boolean,
    langLabel: String,
    onSearchChange: (String) -> Unit,
    onToggleLang: () -> Unit,
    onOpenConversation: (DirectConversation) -> Unit,
    onAddFriend: () -> Unit
) {
    val filtered = remember(conversations, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter {
            it.peerName.lowercase().contains(q) || it.peerEmail.lowercase().contains(q) || previewText(it.lastMessage, tr).lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (petalsEnabled) SubtleFloralAmbient(intensity = 0.85f)
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    BrandBadge(sizeDp = 40)
                    Column {
                        Text("BICHA", style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF34D399)))
                            Text(tr.onlineLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                        }
                    }
                }
                TextButton(onClick = onToggleLang) { Text(langLabel, fontWeight = FontWeight.Bold) }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(tr.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(tr.noChatsYet, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    itemsIndexed(filtered, key = { _, it -> it.id }) { _, conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                .clickable { onOpenConversation(conv) }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
                                    .border(1.5.dp, BichaElectricViolet, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(conv.peerName.take(1).uppercase(), color = BichaGhostWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(conv.peerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (conv.lastMessageAt.isNotBlank()) {
                                        Text(formatBubbleTime(conv.lastMessageAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    previewText(conv.lastMessage, tr).ifBlank { conv.peerEmail },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddFriend,
            containerColor = BichaElectricViolet,
            contentColor = BichaGhostWhite,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp)
        ) {
            Icon(Icons.Filled.PersonAdd, contentDescription = tr.addFriend)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DirectChatScreen(
    tr: BichaStrings,
    conv: DirectConversation,
    messages: List<DirectMessage>,
    myUserId: String,
    petalsEnabled: Boolean,
    repository: BichaRepository,
    composerText: String,
    replyingTo: DirectMessage?,
    onBack: () -> Unit,
    onShareBackup: () -> Unit,
    onComposerChange: (String) -> Unit,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
    onQuickSend: (String) -> Unit,
    onOpenAttach: () -> Unit,
    onOpenImage: (Bitmap) -> Unit,
    onVotePoll: (question: String, option: String) -> Unit,
    onDoubleTapLike: (DirectMessage) -> Unit,
    onLongPressMessage: (DirectMessage) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        BichaRoyalViolet.copy(alpha = 0.16f)
                    )
                )
            )
    ) {
        // Full-Screen Chat Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
                    .border(1.2.dp, BichaElectricViolet, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(conv.peerName.take(1).uppercase(), color = BichaGhostWhite, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(conv.peerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (conv.peerEmail.isNotBlank()) {
                    Text(conv.peerEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onShareBackup) {
                Icon(Icons.Filled.IosShare, contentDescription = tr.backupChat)
            }
        }

        // Messages + Subtle Floral Petals
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (petalsEnabled) SubtleFloralAmbient(intensity = 0.8f)

            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(tr.noMessagesYet, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tr.quickNotes.forEach { note ->
                            AssistChip(
                                onClick = { onQuickSend(note) },
                                label = { Text(note) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    itemsIndexed(messages, key = { _, it -> it.id }) { index, msg ->
                        val isMine = msg.senderId == myUserId
                        val parsed = parseMessageContent(msg.content)
                        val curDate = dateKey(msg.createdAt)
                        val showDate = index == 0 || dateKey(messages[index - 1].createdAt) != curDate
                        val prevSameSender = !showDate && index > 0 && messages[index - 1].senderId == msg.senderId
                        val reactionEmoji = repository.getReactionEmoji(msg.id).ifBlank { "❤️" }

                        if (showDate) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = Color(0xFF21163C).copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.border(1.dp, BichaElectricViolet.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                ) {
                                    Text(
                                        formatDateHeader(msg.createdAt, tr),
                                        fontSize = 11.sp,
                                        color = BichaLavender,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        val bubbleShape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 6.dp else 18.dp,
                            bottomEnd = if (isMine) 18.dp else 6.dp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (prevSameSender) 3.dp else 10.dp, bottom = if (msg.likes > 0) 7.dp else 0.dp),
                            horizontalAlignment = if (isMine) Alignment.Start else Alignment.End
                        ) {
                            Box(contentAlignment = if (isMine) Alignment.BottomEnd else Alignment.BottomStart) {
                                val isSticker = parsed.formatted is MessageBody.Sticker
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 82.dp, max = 304.dp)
                                        .clip(bubbleShape)
                                        .background(
                                            when {
                                                isSticker -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                                                isMine -> Brush.linearGradient(listOf(BichaElectricViolet, Color(0xFF5B21B6)))
                                                else -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
                                            }
                                        )
                                        .combinedClickable(
                                            onClick = {},
                                            onDoubleClick = { onDoubleTapLike(msg) },
                                            onLongClick = { onLongPressMessage(msg) }
                                        )
                                        .padding(start = 13.dp, end = 13.dp, top = 8.dp, bottom = 7.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (!parsed.replyPreview.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color.Black.copy(alpha = 0.22f))
                                                    .border(1.dp, BichaLavender.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    parsed.replyPreview,
                                                    fontSize = 12.sp,
                                                    color = BichaLavender.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        RichMessageBodyView(
                                            formatted = parsed.formatted,
                                            isMine = isMine,
                                            tr = tr,
                                            onOpenImage = onOpenImage,
                                            onVotePoll = onVotePoll
                                        )
                                        Row(
                                            modifier = Modifier.align(Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                formatBubbleTime(msg.createdAt),
                                                fontSize = 10.sp,
                                                color = if (isMine) BichaLavender.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (isMine) {
                                                Icon(
                                                    Icons.Filled.DoneAll,
                                                    contentDescription = null,
                                                    tint = BichaLavender.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (msg.likes > 0) {
                                    Surface(
                                        color = Color(0xFF231740),
                                        shape = RoundedCornerShape(999.dp),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .offset(y = 10.dp)
                                            .border(1.dp, BichaElectricViolet.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                            .clickable { onDoubleTapLike(msg) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(reactionEmoji, fontSize = 11.sp)
                                            if (msg.likes > 1) {
                                                Text("${msg.likes}", fontSize = 10.sp, color = BichaGhostWhite, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reply Preview Bar above composer
        replyingTo?.let { target ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1438))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = BichaVioletGlow, modifier = Modifier.size(18.dp))
                Text(
                    previewText(target.content, tr),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = BichaLavender,
                    style = MaterialTheme.typography.bodyMedium
                )
                IconButton(onClick = onCancelReply, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = BichaLavender, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onOpenAttach,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF231740))
                    .border(1.dp, BichaElectricViolet.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr.attachTitle, tint = BichaLavender)
            }
            OutlinedTextField(
                value = composerText,
                onValueChange = onComposerChange,
                placeholder = { Text(tr.messagePlaceholder) },
                shape = RoundedCornerShape(26.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            val canSend = composerText.isNotBlank()
            IconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) BichaElectricViolet else BichaElectricViolet.copy(alpha = 0.35f))
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = tr.send, tint = BichaGhostWhite)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    tr: BichaStrings,
    session: UserSession,
    language: AppLanguage,
    themeMode: ThemeMode,
    petalsEnabled: Boolean,
    hasPin: Boolean,
    onSaveName: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onTogglePetals: (Boolean) -> Unit,
    onPinClick: () -> Unit,
    onSignOut: () -> Unit
) {
    var nameDraft by remember(session.displayName) { mutableStateOf(session.displayName) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (petalsEnabled) SubtleFloralAmbient(intensity = 0.6f)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(tr.settingsTitle, style = MaterialTheme.typography.titleLarge)

            // Account
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr.accountCard, style = MaterialTheme.typography.titleMedium)
                    Text(session.email, style = MaterialTheme.typography.bodyMedium, color = BichaVioletGlow)
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text(tr.displayNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveName(nameDraft) }) { Text(tr.saveName) }
                        OutlinedButton(onClick = onSignOut) { Text(tr.signOut, color = Color(0xFFF87171)) }
                    }
                }
            }

            // Appearance (Language + Theme + Rose Petals Toggle)
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr.appearanceCard, style = MaterialTheme.typography.titleMedium)
                    Text(tr.languageLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = language == AppLanguage.AR, onClick = { onSetLanguage(AppLanguage.AR) }, label = { Text("العربية") })
                        FilterChip(selected = language == AppLanguage.EN, onClick = { onSetLanguage(AppLanguage.EN) }, label = { Text("English") })
                    }
                    Text(tr.themeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ThemeMode.DARK, ThemeMode.AMOLED, ThemeMode.LIGHT, ThemeMode.SYSTEM).forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(tr.petalsToggle, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = petalsEnabled, onCheckedChange = onTogglePetals)
                    }
                }
            }

            // Privacy PIN Lock
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPinClick() }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tr.privacyCard, style = MaterialTheme.typography.titleMedium)
                        Text(tr.pinLockToggle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = hasPin, onCheckedChange = { onPinClick() })
                }
            }
        }
    }
}
