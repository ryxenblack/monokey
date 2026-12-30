package dev.kbd01.ime.ui.companion

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.clipboard.ClipEditActivity
import dev.kbd01.ime.data.db.ClipboardPreview
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.db.ScratchpadEntity
import dev.kbd01.ime.data.db.SnippetEntity
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.engine.LinkCleaner
import dev.kbd01.ime.engine.SnippetExpander
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class VaultSubTab(val label: String) {
    CLIPBOARD("CLIPBOARD"),
    SNIPPETS("SNIPPETS"),
    SCRATCHPAD("SCRATCHPAD"),
}

@Composable
fun VaultTab(
    db: KbdDatabase,
    settings: KbdSettings,
    prefs: KbdPreferences,
    palette: KbdPalette,
) {
    var activeSub by remember { mutableStateOf(VaultSubTab.CLIPBOARD) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "VAULT",
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            letterSpacing = 2.sp,
            color = palette.textPrimary,
        )

        SegmentedSelectorRow(
            options = VaultSubTab.entries.map { it.label },
            selectedIndex = activeSub.ordinal,
            palette = palette,
            onSelect = { activeSub = VaultSubTab.entries[it] },
        )

        when (activeSub) {
            VaultSubTab.CLIPBOARD -> {
                var query by remember { mutableStateOf("") }
                var pinnedOnly by remember { mutableStateOf(false) }
                val clips by db.clipboardDao()
                    .searchPreviews(query = query.trim(), pinnedOnly = pinnedOnly, limit = 150)
                    .collectAsState(initial = emptyList())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = "SEARCH CLIPS...",
                                fontFamily = DotoFontFamily,
                                fontSize = 10.sp,
                                color = palette.textMuted,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                            ),
                            cursorBrush = SolidColor(palette.ledAccent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HardwareToggleMini("PINNED", pinnedOnly, palette) { pinnedOnly = !pinnedOnly }
                    HardwareToggleMini("60S", settings.ephemeralClipboardEnabled, palette) {
                        scope.launch { prefs.setEphemeralClipboard(!settings.ephemeralClipboardEnabled) }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(clips, key = { it.id }) { clip ->
                        VaultClipCard(
                            clip = clip,
                            palette = palette,
                            onCopy = { clean ->
                                scope.launch {
                                    val full = withContext(Dispatchers.IO) { db.clipboardDao().getFullText(clip.id) } ?: return@launch
                                    val payload = if (clean) LinkCleaner.cleanText(full) else full
                                    context.getSystemService(ClipboardManager::class.java)
                                        ?.setPrimaryClip(ClipData.newPlainText("Monokey", payload))
                                }
                            },
                            onEdit = {
                                context.startActivity(ClipEditActivity.createIntent(context, clip.id))
                            },
                            onPin = {
                                scope.launch(Dispatchers.IO) {
                                    db.clipboardDao().setPinned(clip.id, !clip.isPinned)
                                }
                            },
                            onDelete = {
                                scope.launch(Dispatchers.IO) {
                                    db.clipboardDao().deleteById(clip.id)
                                }
                            },
                        )
                    }
                }
            }

            VaultSubTab.SNIPPETS -> {
                val snippets by db.snippetDao().observeAll().collectAsState(initial = emptyList())
                var newTrigger by remember { mutableStateOf("") }
                var newExpansion by remember { mutableStateOf("") }

                HardwareCard(palette = palette) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ADD / UPDATE SNIPPET (;DATE, ;TIME, ;NOW SUPPORTED)",
                            fontFamily = DotoFontFamily,
                            fontSize = 9.sp,
                            color = palette.textMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VaultInputBox(newTrigger, ";trigger", palette, Modifier.weight(0.38f)) { newTrigger = it }
                            VaultInputBox(newExpansion, "Expansion text", palette, Modifier.weight(0.62f)) { newExpansion = it }
                        }
                        HardwareButton(
                            label = "SAVE SNIPPET",
                            palette = palette,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val trig = newTrigger.trim()
                            val exp = newExpansion
                            if (trig.isNotEmpty() && exp.isNotEmpty()) {
                                val normalized = if (trig.startsWith(";")) trig else ";$trig"
                                scope.launch(Dispatchers.IO) {
                                    db.snippetDao().upsert(
                                        SnippetEntity(
                                            trigger = normalized,
                                            expansion = exp,
                                            isDynamic = exp.contains("{{DATE}}") || exp.contains("{{TIME}}") || exp.contains("{{DATETIME}}"),
                                        ),
                                    )
                                }
                                newTrigger = ""
                                newExpansion = ""
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (snippets.isEmpty()) {
                        item {
                            HardwareCard(palette = palette) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "No snippets yet. Add triggers like ;sig or ;addr to expand instantly.",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                    )
                                    HardwareButton("ADD FIRST SNIPPET", palette, primary = true) {
                                        newTrigger = ";sig"
                                        newExpansion = "Sent via Monokey"
                                    }
                                }
                            }
                        }
                    }
                    items(snippets, key = { it.id }) { s ->
                        HardwareCard(palette = palette) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = s.trigger,
                                        fontFamily = DotoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = palette.ledAccent,
                                    )
                                    Text(
                                        text = SnippetExpander.resolveExpansion(s),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                HardwareToggleMini("EDIT", false, palette) {
                                    newTrigger = s.trigger
                                    newExpansion = s.expansion
                                }
                                HardwareToggleMini("DEL", false, palette) {
                                    scope.launch(Dispatchers.IO) { db.snippetDao().deleteById(s.id) }
                                }
                            }
                        }
                    }
                }
            }

            VaultSubTab.SCRATCHPAD -> {
                var draft by remember { mutableStateOf("") }
                var loaded by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    val saved = withContext(Dispatchers.IO) { db.scratchpadDao().getContent().orEmpty() }
                    draft = saved
                    loaded = true
                }

                HardwareCard(palette = palette, modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "SYNCED WITH KEYBOARD PAD",
                                fontFamily = DotoFontFamily,
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                            )
                            Text(
                                text = "${draft.length}C · ~${draft.length / 4}T",
                                fontFamily = DotoFontFamily,
                                fontSize = 10.sp,
                                color = palette.textMuted,
                            )
                        }
                        if (loaded) {
                            BasicTextField(
                                value = draft,
                                onValueChange = { updated ->
                                    draft = updated
                                    scope.launch(Dispatchers.IO) {
                                        db.scratchpadDao().save(
                                            ScratchpadEntity(
                                                id = 1,
                                                content = updated,
                                                updatedAt = System.currentTimeMillis(),
                                            ),
                                        )
                                    }
                                },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.textPrimary,
                                ),
                                cursorBrush = SolidColor(palette.ledAccent),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.background)
                                    .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                                    .padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultClipCard(
    clip: ClipboardPreview,
    palette: KbdPalette,
    onCopy: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    HardwareCard(palette = palette, highlightBorder = clip.isPinned) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = clip.previewText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = palette.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${clip.charCount}C · ~${clip.approxTokens}T${if (clip.expiresAt > 0L && !clip.isPinned) " · 60S" else ""}",
                    fontFamily = DotoFontFamily,
                    fontSize = 9.sp,
                    color = if (clip.expiresAt > 0L && !clip.isPinned) palette.ledAccent else palette.textMuted,
                    modifier = Modifier.weight(1f),
                )
                if (clip.hasTrackers) {
                    HardwareToggleMini("CLEAN", true, palette) { onCopy(true) }
                }
                HardwareToggleMini("COPY", false, palette) { onCopy(false) }
                HardwareToggleMini("EDIT", false, palette, onEdit)
                HardwareToggleMini(if (clip.isPinned) "UNPIN" else "PIN", clip.isPinned, palette, onPin)
                HardwareToggleMini("DEL", false, palette, onDelete)
            }
        }
    }
}

@Composable
private fun HardwareToggleMini(
    label: String,
    active: Boolean,
    palette: KbdPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (active) palette.ledAccent.copy(alpha = 0.16f) else palette.surfaceAlt)
            .border(1.dp, if (active) palette.ledAccent else palette.keyBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (active) palette.ledAccent else palette.textSecondary,
        )
    }
}

@Composable
private fun VaultInputBox(
    value: String,
    hint: String,
    palette: KbdPalette,
    modifier: Modifier,
    onValueChange: (String) -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(palette.background)
            .border(1.dp, palette.keyBorder, RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = hint,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = palette.textMuted,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = palette.textPrimary,
            ),
            cursorBrush = SolidColor(palette.ledAccent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
