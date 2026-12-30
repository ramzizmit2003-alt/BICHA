package com.nexohub.bicha.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexohub.bicha.ui.theme.*

@Composable
fun AttachOptionsDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenStickers: () -> Unit,
    onOpenSecret: () -> Unit,
    onOpenCard: () -> Unit,
    onOpenPoll: () -> Unit,
    onOpenMood: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = {
            Text(tr.attachTitle, color = BichaGhostWhite, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachTile(Icons.Filled.PhotoLibrary, tr.sendPhoto, Color(0xFF38BDF8), Modifier.weight(1f)) {
                        onDismiss(); onPickPhoto()
                    }
                    AttachTile(Icons.Filled.EmojiEmotions, tr.sendSticker, Color(0xFFFBBF24), Modifier.weight(1f)) {
                        onDismiss(); onOpenStickers()
                    }
                    AttachTile(Icons.Filled.VisibilityOff, tr.sendSecret, Color(0xFFC084FC), Modifier.weight(1f)) {
                        onDismiss(); onOpenSecret()
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachTile(Icons.Filled.Favorite, tr.sendCard, Color(0xFFF472B6), Modifier.weight(1f)) {
                        onDismiss(); onOpenCard()
                    }
                    AttachTile(Icons.Filled.Poll, tr.sendPoll, Color(0xFF34D399), Modifier.weight(1f)) {
                        onDismiss(); onOpenPoll()
                    }
                    AttachTile(Icons.Filled.Mood, tr.sendMood, Color(0xFFA78BFA), Modifier.weight(1f)) {
                        onDismiss(); onOpenMood()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
private fun AttachTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.13f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(24.dp))
        Text(label, fontSize = 11.sp, color = BichaGhostWhite, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun StickerPickerDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onSelectSticker: (emoji: String, label: String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = { Text(tr.stickerTitle, color = BichaGhostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tr.stickers.chunked(2).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { (emoji, label) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF251A40))
                                    .border(1.dp, BichaElectricViolet.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        onSelectSticker(emoji, label)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(emoji, fontSize = 26.sp)
                                Text(label, fontSize = 12.sp, color = BichaLavender, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
fun MoodPickerDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onSelectMood: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = { Text(tr.moodTitle, color = BichaGhostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tr.moodPings.forEach { (emoji, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF251A40))
                            .clickable {
                                onSelectMood("$emoji $label")
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(emoji, fontSize = 20.sp)
                        Text(label, color = BichaGhostWhite, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
fun SecretMessageDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onSendSecret: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = { Text(tr.secretTitle, color = BichaGhostWhite) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(tr.secretHint) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(enabled = draft.isNotBlank(), onClick = { onSendSecret(draft.trim()); onDismiss() }) {
                Text(tr.send)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
fun LoveCardDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onSendCard: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = { Text(tr.cardTitle, color = BichaGhostWhite) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(tr.cardHint) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = draft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDB2777)),
                onClick = { onSendCard(draft.trim()); onDismiss() }
            ) { Text(tr.send) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
fun PollComposerDialog(
    tr: BichaStrings,
    onDismiss: () -> Unit,
    onSendPoll: (question: String, options: List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    val valid = question.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF19122B),
        title = { Text(tr.pollTitle, color = BichaGhostWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text(tr.pollQuestionHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { opt1 = it },
                    placeholder = { Text(tr.pollOption1Hint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { opt2 = it },
                    placeholder = { Text(tr.pollOption2Hint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt3,
                    onValueChange = { opt3 = it },
                    placeholder = { Text(tr.pollOption3Hint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = {
                    val opts = listOf(opt1.trim(), opt2.trim(), opt3.trim()).filter { it.isNotEmpty() }
                    onSendPoll(question.trim(), opts)
                    onDismiss()
                }
            ) { Text(tr.send) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel, color = BichaVioletGlow) }
        }
    )
}

@Composable
fun ImagePreviewDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable { onDismiss() }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(16.dp).align(Alignment.Center)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E1438).copy(alpha = 0.8f))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = BichaGhostWhite)
            }
        }
    }
}

@Composable
fun RichMessageBodyView(
    formatted: MessageBody,
    isMine: Boolean,
    tr: BichaStrings,
    onOpenImage: (Bitmap) -> Unit,
    onVotePoll: (question: String, option: String) -> Unit
) {
    when (formatted) {
        is MessageBody.Text -> {
            Text(
                formatted.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isMine) BichaGhostWhite else MaterialTheme.colorScheme.onSurface
            )
        }

        is MessageBody.Image -> {
            val bitmap = remember(formatted.base64) { decodeBase64Bitmap(formatted.base64) }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = tr.previewPhoto,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(min = 180.dp, max = 250.dp)
                        .heightIn(min = 140.dp, max = 240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenImage(bitmap) }
                )
            } else {
                Text("📷 ${tr.previewPhoto}", color = if (isMine) BichaGhostWhite else MaterialTheme.colorScheme.onSurface)
            }
        }

        is MessageBody.Sticker -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(formatted.emoji, fontSize = 44.sp)
                if (formatted.label.isNotBlank()) {
                    Text(
                        formatted.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = BichaLavender
                    )
                }
            }
        }

        is MessageBody.Secret -> {
            var revealed by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (revealed) Color.Black.copy(alpha = 0.22f) else Color(0xFF2D1B4E))
                    .border(1.dp, Color(0xFFC084FC).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable { revealed = !revealed }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (revealed) {
                    Text(formatted.text, color = BichaGhostWhite, style = MaterialTheme.typography.bodyLarge)
                    Text(tr.secretHide, fontSize = 10.sp, color = BichaLavender.copy(alpha = 0.7f))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = Color(0xFFF0ABFC), modifier = Modifier.size(16.dp))
                        Text(tr.secretTapReveal, fontSize = 13.sp, color = Color(0xFFF5D0FE), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        is MessageBody.LoveCard -> {
            Column(
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF4C1D95), Color(0xFF9D174D))))
                    .border(1.dp, Color(0xFFF472B6).copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🌹", fontSize = 20.sp)
                Text(
                    formatted.text,
                    color = BichaGhostWhite,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        is MessageBody.Poll -> {
            Column(
                modifier = Modifier.widthIn(min = 200.dp, max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Poll, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                    Text(
                        formatted.question,
                        color = if (isMine) BichaGhostWhite else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                formatted.options.forEach { option ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.2f))
                            .border(1.dp, BichaLavender.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable { onVotePoll(formatted.question, option) }
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Text(option, color = BichaGhostWhite, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
