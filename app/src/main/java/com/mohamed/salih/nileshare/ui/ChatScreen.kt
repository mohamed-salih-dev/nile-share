package com.mohamed.salih.nileshare.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.TransferSession

@Composable
fun ChatScreen(session: TransferSession, onDone: () -> Unit) {
    val p = LocalPalette.current
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val online = session.phase in listOf("connected", "sending", "receiving", "done", "offered")

    LaunchedEffect(session.messages.size) {
        if (session.messages.isNotEmpty()) listState.animateScrollToItem(session.messages.size - 1)
    }

    Column(Modifier.fillMaxSize()) {
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        session.peerName.ifBlank { "جهاز" },
                        style = MaterialTheme.typography.titleSmall,
                        color = p.text
                    )
                    Text(
                        if (online) "متصل" else stringResource(R.string.chat_offline),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (online) p.accent2 else p.textDim
                    )
                }
                if (!online) {
                    OutlinedButton(onClick = { session.reconnect() }) {
                        Text(stringResource(R.string.chat_reconnect))
                    }
                }
            }
        }

        if (session.messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.chat_empty), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(session.messages) { msg ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start
                    ) {
                        Column(horizontalAlignment = if (msg.mine) Alignment.End else Alignment.Start) {
                            Box(
                                Modifier
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 16.dp,
                                            topEnd = 16.dp,
                                            bottomStart = if (msg.mine) 16.dp else 4.dp,
                                            bottomEnd = if (msg.mine) 4.dp else 16.dp
                                        )
                                    )
                                    .background(if (msg.mine) p.accent.copy(alpha = 0.28f) else p.card)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = p.text)
                            }
                            Text(
                                DateUtils.formatDateTime(
                                    androidx.compose.ui.platform.LocalContext.current,
                                    msg.time,
                                    DateUtils.FORMAT_SHOW_TIME
                                ) + if (msg.mine && msg.delivered) " ✓" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textDim
                            )
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                modifier = Modifier.weight(1f),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(p.accent)
                    .clickable(onClick = {
                        if (text.isNotBlank()) {
                            session.sendChat(text)
                            text = ""
                        }
                    }),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Send, contentDescription = null, tint = Color.White)
            }
        }
    }
}
