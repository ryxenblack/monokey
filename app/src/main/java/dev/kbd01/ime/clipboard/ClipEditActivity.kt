package dev.kbd01.ime.clipboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.KbdApplication
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.engine.LinkCleaner
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdTheme
import dev.kbd01.ime.ui.theme.LocalKbdPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight translucent bottom-sheet Activity for editing massive clipboard clips using KBD.01.
 * Receives ONLY `clipId` via Intent to guarantee zero TransactionTooLargeException.
 */
class ClipEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clipId = intent.getLongExtra(EXTRA_CLIP_ID, -1L)
        if (clipId <= 0L) {
            finish()
            return
        }

        val db = KbdDatabase.get(this)
        val prefs = (application as KbdApplication).preferences

        setContent {
            val settings by prefs.settings.collectAsState(initial = KbdSettings())
            var text by remember { mutableStateOf("") }
            var loaded by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val focusRequester = remember { FocusRequester() }
            val sheetEntrance = remember { Animatable(0f) }

            LaunchedEffect(Unit) {
                sheetEntrance.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
            }

            LaunchedEffect(clipId) {
                val existing = withContext(Dispatchers.IO) { db.clipboardDao().getFullText(clipId) }
                if (existing == null) {
                    finish()
                } else {
                    text = existing
                    loaded = true
                }
            }

            LaunchedEffect(loaded) {
                if (loaded) {
                    runCatching { focusRequester.requestFocus() }
                }
            }

            KbdTheme(settings) {
                val palette = LocalKbdPalette.current
                val sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                val hasTrackers = remember(text) { LinkCleaner.hasTrackingParams(text) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .pointerInput(Unit) { detectTapGestures { finish() } }
                        .imePadding(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = (1f - sheetEntrance.value) * 160f
                                alpha = sheetEntrance.value
                            }
                            .clip(sheetShape)
                            .background(palette.surface)
                            .border(1.dp, palette.keyBorder, sheetShape)
                            .pointerInput(Unit) { detectTapGestures { /* absorb */ } }
                            .navigationBarsPadding()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "EDIT CLIP",
                                fontFamily = DotoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "${text.length}C · ~${text.length / 4}T",
                                fontFamily = DotoFontFamily,
                                fontSize = 10.sp,
                                color = palette.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                            if (hasTrackers) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.ledAccent.copy(alpha = 0.16f))
                                        .border(1.dp, palette.ledAccent, RoundedCornerShape(6.dp))
                                        .clickable { text = LinkCleaner.cleanText(text) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "CLEAN URL",
                                        fontFamily = DotoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = palette.ledAccent,
                                    )
                                }
                            }
                        }

                        if (loaded) {
                            BasicTextField(
                                value = text,
                                onValueChange = { text = it },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.textPrimary,
                                ),
                                cursorBrush = SolidColor(palette.ledAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.background)
                                    .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState())
                                    .focusRequester(focusRequester),
                            )
                        } else {
                            Spacer(modifier = Modifier.height(210.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceAlt)
                                    .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                                    .clickable { finish() }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "CANCEL",
                                    fontFamily = DotoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.ledAccent)
                                    .clickable {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                val entity = ClipboardWatcher.buildEntity(text, id = clipId)
                                                db.clipboardDao().updateContent(
                                                    id = clipId,
                                                    fullText = entity.fullText,
                                                    previewText = entity.previewText,
                                                    contentHash = entity.contentHash,
                                                    charCount = entity.charCount,
                                                    approxTokens = entity.approxTokens,
                                                    hasTrackers = entity.hasTrackers,
                                                    timestamp = entity.timestamp,
                                                )
                                            }
                                            finish()
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "SAVE",
                                    fontFamily = DotoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = palette.background,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_CLIP_ID = "clip_id"

        fun createIntent(context: Context, clipId: Long): Intent {
            return Intent(context, ClipEditActivity::class.java).apply {
                putExtra(EXTRA_CLIP_ID, clipId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }
    }
}
