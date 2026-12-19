package com.mohamed.salih.nileshare.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.ContactsHelper
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine

private data class Card(val name: String, val vcard: String)

@Composable
fun ContactsScreen(prefs: Prefs, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var cards by remember { mutableStateOf<List<Card>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            val v = ContactsHelper.toVCard(ctx, uri)
            if (v != null) {
                val name = v.lineSequence().firstOrNull { it.startsWith("FN:") }?.removePrefix("FN:") ?: "contact"
                cards = cards + Card(name, v)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { picker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.contacts_pick))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (cards.isEmpty()) stringResource(R.string.photos_empty)
            else stringResource(R.string.contacts_selected, cards.size),
            style = MaterialTheme.typography.bodyMedium
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(cards) { card ->
                Text(
                    card.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
        Button(
            onClick = {
                if (cards.isNotEmpty()) {
                    val text = cards.joinToString("\n") { it.vcard }
                    ShareEngine.shareText(ctx, text, ctx.getString(R.string.action_share))
                    prefs.addHistory(HistoryEntry("contacts", cards.first().name, cards.size, System.currentTimeMillis()))
                    onDone()
                }
            },
            enabled = cards.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_share) + " (${cards.size})")
        }
    }
}
