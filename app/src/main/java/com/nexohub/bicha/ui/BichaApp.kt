package com.nexohub.bicha.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.style.TextAlign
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
import java.util.TimeZone
import java.util.UUID

private fun formatBubbleTime(iso: String): String {
    if (iso.isBlank()) {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    return runCatching {
        val cleaned = iso.substringBefore(".").substringBefore("+").replace("Z", "")
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(cleaned) ?: return iso.take(5)
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }.getOrElse {
        if (iso.length >= 16) iso.substring(11, 16) else ""
    }
}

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
    var activeTab by remember { mutableStateOf(AppTab.CHATS) }
    var likedIds by remember { mutableStateOf(repository.getLikedIds()) }

    val session = sessionState.value
    val tr = stringsFor(language)
    val layoutDir = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    var conversations by remember { mutableStateOf<List<DirectConversation>>(emptyList()) }
    var activeConv by remember { mutableStateOf<DirectConversation?>(null) }
    var messages by remember { mutableStateOf<List<DirectMessage>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }

    var showAddFriendDialog by remember { mutableStateOf(false) }
    var friendEmail by remember { mutableStateOf("") }
    var friendError by remember { mutableStateOf("") }
    var isSearchingFriend by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<DirectMessage?>(null) }

    fun refreshConversations(silent: Boolean = true) {
        if (!session.isSignedIn) return
        scope.launch {
            if (!silent) isRefreshing = true
            when (val res = supabase.fetchConversations()) {
                is CloudResult.Ok -> {
                    conversations = res.value
                    activeConv?.let { current ->
                        conversations.find { it.id == current.id }?.let { activeConv = it }
                    }
                }
                is CloudResult.Err -> {
                    if (!silent) Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                }
            }
            isRefreshing = false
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

    fun toggleLike(msg: DirectMessage) {
        val nowLiked = msg.id !in likedIds
        likedIds = if (nowLiked) likedIds + msg.id else likedIds - msg.id
        repository.setLikedIds(likedIds)
        val newLikes = (msg.likes + if (nowLiked) 1 else -1).coerceAtLeast(0)
        messages = messages.map {
            if (it.id == msg.id) it.copy(likes = newLikes, likedByMe = nowLiked) else it
        }
        scope.launch { supabase.updateLikes(msg.id, newLikes) }
    }

    // Auto-poll conversations list
    LaunchedEffect(session.userId) {
        if (!session.isSignedIn) return@LaunchedEffect
        while (true) {
            refreshConversations(silent = true)
            delay(4000L)
        }
    }

    // Auto-poll active 1:1 chat messages
    LaunchedEffect(session.userId, activeConv?.id, activeTab) {
        if (!session.isSignedIn || activeConv == null || activeTab != AppTab.CHAT) return@LaunchedEffect
        while (true) {
            refreshActiveMessages()
            delay(2500L)
        }
    }

    BichaTheme(themeMode = themeMode) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            if (!session.isSignedIn) {
                LoginScreen(
                    tr = tr,
                    langLabel = if (language == AppLanguage.AR) "EN" else "AR",
                    onToggleLang = {
                        language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                        repository.setLanguage(language)
                    },
                    onSignInClick = {
                        val launched = supabase.launchGoogleSignIn(context)
                        if (!launched) {
                            Toast.makeText(context, "Could not open browser for Google Sign-In", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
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
                                enabled = activeConv != null,
                                onClick = { if (activeConv != null) activeTab = AppTab.CHAT },
                                icon = { Icon(Icons.Filled.ChatBubbleOutline, contentDescription = tr.tabChat) },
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
                                conversations = conversations,
                                activeConvId = activeConv?.id,
                                searchQuery = searchQuery,
                                isRefreshing = isRefreshing,
                                langLabel = if (language == AppLanguage.AR) "EN" else "AR",
                                onSearchChange = { searchQuery = it },
                                onRefresh = { refreshConversations(silent = false) },
                                onToggleLang = {
                                    language = if (language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                    repository.setLanguage(language)
                                },
                                onOpenConversation = { conv ->
                                    activeConv = conv
                                    messages = emptyList()
                                    activeTab = AppTab.CHAT
                                    refreshActiveMessages()
                                },
                                onAddFriend = {
                                    friendEmail = ""
                                    friendError = ""
                                    showAddFriendDialog = true
                                }
                            )

                            AppTab.CHAT -> {
                                val conv = activeConv
                                if (conv == null) {
                                    activeTab = AppTab.CHATS
                                } else {
                                    DirectChatScreen(
                                        tr = tr,
                                        conv = conv,
                                        messages = messages,
                                        myUserId = session.userId,
                                        composerText = composerText,
                                        onBack = { activeTab = AppTab.CHATS },
                                        onRefresh = { refreshActiveMessages() },
                                        onComposerChange = { composerText = it },
                                        onSend = {
                                            val text = composerText.trim()
                                            if (text.isEmpty()) return@DirectChatScreen
                                            val msg = DirectMessage(
                                                id = "m_" + UUID.randomUUID().toString().replace("-", "").take(16),
                                                conversationId = conv.id,
                                                senderId = session.userId,
                                                senderName = session.displayName,
                                                content = text,
                                                createdAt = "",
                                                likes = 0
                                            )
                                            messages = messages + msg
                                            composerText = ""
                                            scope.launch {
                                                val res = supabase.sendMessage(msg)
                                                if (res is CloudResult.Err) {
                                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                } else {
                                                    refreshActiveMessages()
                                                    refreshConversations(silent = true)
                                                }
                                            }
                                        },
                                        onDoubleTapLike = { msg -> toggleLike(msg) },
                                        onLongPressMessage = { msg -> selectedMessage = msg }
                                    )
                                }
                            }

                            AppTab.SETTINGS -> SettingsScreen(
                                tr = tr,
                                session = session,
                                language = language,
                                themeMode = themeMode,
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

                // Clean Long-Press Message Action Dialog
                selectedMessage?.let { target ->
                    val isMine = target.senderId == session.userId
                    AlertDialog(
                        onDismissRequest = { selectedMessage = null },
                        containerColor = Color(0xFF1A142B),
                        title = {
                            Text(
                                target.content.take(40) + if (target.content.length > 40) "…" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = BichaLavender,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            toggleLike(target)
                                            selectedMessage = null
                                        }
                                        .padding(vertical = 12.dp, horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        if (target.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = null,
                                        tint = Color(0xFFF472B6)
                                    )
                                    Text(if (target.likedByMe) tr.unlike else tr.like, color = BichaGhostWhite)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            clipboard.setText(AnnotatedString(target.content))
                                            Toast.makeText(context, tr.copied, Toast.LENGTH_SHORT).show()
                                            selectedMessage = null
                                        }
                                        .padding(vertical = 12.dp, horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = BichaLavender)
                                    Text(tr.copy, color = BichaGhostWhite)
                                }
                                if (isMine) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                messages = messages.filter { it.id != target.id }
                                                scope.launch { supabase.deleteMessage(target.id) }
                                                selectedMessage = null
                                            }
                                            .padding(vertical = 12.dp, horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = Color(0xFFF87171))
                                        Text(tr.delete, color = Color(0xFFF87171))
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
                                                        activeTab = AppTab.CHAT
                                                        refreshConversations(silent = true)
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
                            TextButton(
                                enabled = !isSearchingFriend,
                                onClick = { showAddFriendDialog = false }
                            ) { Text(tr.cancel) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandBadge(sizeDp: Int = 40) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.3f).dp))
            .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
            .border(1.dp, BichaElectricViolet.copy(alpha = 0.65f), RoundedCornerShape((sizeDp * 0.3f).dp)),
        contentAlignment = Alignment.Center
    ) {
        CatChatIcon(size = (sizeDp * 0.68f).dp)
    }
}

@Composable
private fun LoginScreen(
    tr: BichaStrings,
    langLabel: String,
    onToggleLang: () -> Unit,
    onSignInClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BichaObsidian, Color(0xFF1E1042), BichaRoyalViolet)))
    ) {
        SubtleFloralAmbient(intensity = 1.2f)
        Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(
            onClick = onToggleLang,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Text(langLabel, color = BichaLavender, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BrandBadge(sizeDp = 76)
            Text(tr.loginTitle, style = MaterialTheme.typography.titleLarge, fontSize = 24.sp, color = BichaGhostWhite)
            Text(
                tr.loginSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = BichaLavender,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onSignInClick,
                colors = ButtonDefaults.buttonColors(containerColor = BichaElectricViolet, contentColor = BichaGhostWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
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
    activeConvId: String?,
    searchQuery: String,
    isRefreshing: Boolean,
    langLabel: String,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onToggleLang: () -> Unit,
    onOpenConversation: (DirectConversation) -> Unit,
    onAddFriend: () -> Unit
) {
    val filtered = remember(conversations, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter {
            it.peerName.lowercase().contains(q) || it.peerEmail.lowercase().contains(q) || it.lastMessage.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SubtleFloralAmbient(intensity = 0.85f)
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
                    BrandBadge(sizeDp = 38)
                    Column {
                        Text("BICHA", style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF34D399))
                            )
                            Text(tr.onlineLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefresh) {
                        Icon(if (isRefreshing) Icons.Filled.HourglassTop else Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                    TextButton(onClick = onToggleLang) { Text(langLabel, fontWeight = FontWeight.Bold) }
                }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(tr.noChatsYet, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(filtered, key = { _, it -> it.id }) { _, conv ->
                        val selected = conv.id == activeConvId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) BichaElectricViolet.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface)
                                .border(
                                    1.dp,
                                    if (selected) BichaElectricViolet.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { onOpenConversation(conv) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
                                    .border(1.5.dp, BichaElectricViolet, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    conv.peerName.take(1).uppercase(),
                                    color = BichaGhostWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        conv.peerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (conv.lastMessageAt.isNotBlank()) {
                                        Text(
                                            formatBubbleTime(conv.lastMessageAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    conv.lastMessage.ifBlank { conv.peerEmail },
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
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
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
    composerText: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onComposerChange: (String) -> Unit,
    onSend: () -> Unit,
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
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        BichaRoyalViolet.copy(alpha = 0.14f)
                    )
                )
            )
    ) {
        // Sleek Chat Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BichaObsidian, BichaRoyalViolet)))
                    .border(1.dp, BichaElectricViolet, CircleShape),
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
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SubtleFloralAmbient(intensity = 0.8f)
            if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(tr.noMessagesYet, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                itemsIndexed(messages, key = { _, it -> it.id }) { index, msg ->
                    val isMine = msg.senderId == myUserId
                    val prevSameSender = index > 0 && messages[index - 1].senderId == msg.senderId
                    val topGap = if (prevSameSender) 3.dp else 10.dp

                    val bubbleShape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMine) 6.dp else 18.dp,
                        bottomEnd = if (isMine) 18.dp else 6.dp
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = topGap, bottom = if (msg.likes > 0) 6.dp else 0.dp),
                        horizontalAlignment = if (isMine) Alignment.Start else Alignment.End
                    ) {
                        Box(contentAlignment = if (isMine) Alignment.BottomEnd else Alignment.BottomStart) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 78.dp, max = 300.dp)
                                    .clip(bubbleShape)
                                    .background(
                                        if (isMine) Brush.linearGradient(listOf(BichaElectricViolet, Color(0xFF5B21B6)))
                                        else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
                                    )
                                    .combinedClickable(
                                        onClick = {},
                                        onDoubleClick = { onDoubleTapLike(msg) },
                                        onLongClick = { onLongPressMessage(msg) }
                                    )
                                    .padding(start = 13.dp, end = 13.dp, top = 8.dp, bottom = 7.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        msg.content,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isMine) BichaGhostWhite else MaterialTheme.colorScheme.onSurface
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

                            // Sleek compact heart pill tucked on bubble corner only when liked
                            if (msg.likes > 0) {
                                Surface(
                                    color = Color(0xFF231740),
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .offset(y = 10.dp)
                                        .border(1.dp, BichaElectricViolet.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                        .clickable { onDoubleTapLike(msg) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Favorite,
                                            contentDescription = null,
                                            tint = Color(0xFFF472B6),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        if (msg.likes > 1) {
                                            Text(
                                                "${msg.likes}",
                                                fontSize = 10.sp,
                                                color = BichaGhostWhite,
                                                fontWeight = FontWeight.SemiBold
                                            )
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

        // Clean Floating Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
    session: UserSession,
    language: AppLanguage,
    themeMode: ThemeMode,
    onSaveName: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    var nameDraft by remember(session.displayName) { mutableStateOf(session.displayName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(tr.settingsTitle, style = MaterialTheme.typography.titleLarge)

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
    }
}
