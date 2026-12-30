package dev.kbd01.ime.ui.companion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HomeTab(
    settings: KbdSettings,
    db: KbdDatabase,
    palette: KbdPalette,
    isEnabled: Boolean,
    isDefault: Boolean,
    onOpenImeSettings: () -> Unit,
    onShowPicker: () -> Unit,
    onToggleAutocorrect: (Boolean) -> Unit,
    onToggleInlineCalc: (Boolean) -> Unit,
    onToggleNumberRow: (Boolean) -> Unit,
    onToggleIncognito: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var testText by remember { mutableStateOf("") }
    var firstTypeMs by remember { mutableLongStateOf(0L) }
    var lastTypeMs by remember { mutableLongStateOf(0L) }

    val allDays by db.statsDao().observeAllDays().collectAsState(initial = emptyList())
    val topTypos by db.statsDao().observeTopTypos(5).collectAsState(initial = emptyList())

    val totalWords = remember(allDays) { allDays.sumOf { it.wordsTyped } }
    val avgWpm = remember(allDays) {
        val sum = allDays.sumOf { it.wpmSampleSum }
        val cnt = allDays.sumOf { it.wpmSampleCount }
        if (cnt == 0) 0 else sum / cnt
    }
    val sparkline7 = remember(allDays) {
        val map = allDays.associateBy { it.dayKey }
        val today = LocalDate.now()
        (6 downTo 0).map { offset ->
            val key = today.minusDays(offset.toLong()).toString()
            map[key]?.wordsTyped ?: 0
        }
    }

    val liveWords = remember(testText) {
        if (testText.isBlank()) 0 else testText.trim().split(Regex("\\s+")).size
    }
    val liveWpm = remember(testText, firstTypeMs, lastTypeMs) {
        val elapsedMin = ((lastTypeMs - firstTypeMs).coerceAtLeast(1_000L)) / 60_000.0
        if (liveWords < 2 || firstTypeMs == 0L) 0 else (liveWords / elapsedMin).toInt().coerceIn(0, 260)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + OFFLINE · 0 PERMS badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "MONOKEY",
                    fontFamily = DotoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 27.sp,
                    letterSpacing = 2.sp,
                    color = palette.textPrimary,
                )
                Text(
                    text = "DOT-MATRIX INPUT HARDWARE",
                    fontFamily = DotoFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    color = palette.textMuted,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.keyBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2ECC71)),
                )
                Text(
                    text = "OFFLINE · 0 PERMS",
                    fontFamily = DotoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = palette.textPrimary,
                )
            }
        }

        // Clean 2-step onboarding setup banner — disappears automatically once active & default!
        if (!isDefault) {
            HardwareCard(palette = palette, highlightBorder = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isEnabled) Color(0xFFFFB000) else palette.ledAccent),
                            )
                            Text(
                                text = "SETUP · 2 STEPS",
                                fontFamily = DotoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp,
                                color = palette.textPrimary,
                            )
                        }
                        Text(
                            text = if (isEnabled) "STEP 2 / 2" else "STEP 1 / 2",
                            fontFamily = DotoFontFamily,
                            fontSize = 9.sp,
                            color = palette.ledAccent,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareButton(
                            label = if (isEnabled) "1. ENABLED ✓" else "1. ENABLE IN SETTINGS",
                            palette = palette,
                            primary = !isEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenImeSettings,
                        )
                        HardwareButton(
                            label = "2. SWITCH TO MONOKEY",
                            palette = palette,
                            primary = isEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onShowPicker,
                        )
                    }
                }
            }
        }

        // 2x2 Hardware Toggles
        SectionLabel("SWITCHES", palette)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareToggleTile("AUTOCORRECT", settings.autocorrectEnabled, palette, Modifier.weight(1f)) {
                onToggleAutocorrect(!settings.autocorrectEnabled)
            }
            HardwareToggleTile("INLINE CALC", settings.inlineCalcEnabled, palette, Modifier.weight(1f)) {
                onToggleInlineCalc(!settings.inlineCalcEnabled)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareToggleTile("NUMBER ROW", settings.numberRowEnabled, palette, Modifier.weight(1f)) {
                onToggleNumberRow(!settings.numberRowEnabled)
            }
            HardwareToggleTile("INCOGNITO", settings.incognitoEnabled, palette, Modifier.weight(1f)) {
                onToggleIncognito(!settings.incognitoEnabled)
            }
        }

        // Offline Local Typing Stats + 7-Day Dot-Matrix Sparkline
        SectionLabel("LOCAL STATS", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricBadge("AVG WPM", "$avgWpm", palette, Modifier.weight(1f))
                    MetricBadge("WORDS", "$totalWords", palette, Modifier.weight(1f))
                    MetricBadge("7D PEAK", "${sparkline7.maxOrNull() ?: 0}", palette, Modifier.weight(1f))
                }

                // Minimalist dot-matrix 7-day activity sparkline
                DotMatrixSparkline(
                    values = sparkline7,
                    palette = palette,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.background)
                        .border(1.dp, palette.keyBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )

                if (topTypos.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "TOP AUTOCORRECTS",
                            fontFamily = DotoFontFamily,
                            fontSize = 9.sp,
                            color = palette.textMuted,
                        )
                        topTypos.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${t.typed} → ${t.corrected}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "×${t.count}",
                                    fontFamily = DotoFontFamily,
                                    fontSize = 9.sp,
                                    color = palette.ledAccent,
                                )
                            }
                        }
                    }
                }

                HardwareButton(
                    label = "CLEAR STATS",
                    palette = palette,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            db.statsDao().clearDailyStats()
                            db.statsDao().clearTypoStats()
                        }
                    },
                )
            }
        }

        // Live Test Field
        SectionLabel("TEST FIELD", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBadge("CHARS", "${testText.length}", palette, Modifier.weight(1f))
                    MetricBadge("~TOKENS", "${testText.length / 4}", palette, Modifier.weight(1f))
                    MetricBadge("WPM", "$liveWpm", palette, Modifier.weight(1f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.background)
                        .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                ) {
                    if (testText.isEmpty()) {
                        Text(
                            text = "Tap here to test Monokey, 450*1.18=, ;date + Space, or Spacebar scrubbing...",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = palette.textMuted,
                        )
                    }
                    BasicTextField(
                        value = testText,
                        onValueChange = { updated ->
                            val now = System.currentTimeMillis()
                            if (updated.isEmpty()) {
                                firstTypeMs = 0L
                                lastTypeMs = 0L
                            } else {
                                if (firstTypeMs == 0L) firstTypeMs = now
                                lastTypeMs = now
                            }
                            testText = updated
                        },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.ledAccent),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DotMatrixSparkline(
    values: List<Int>,
    palette: KbdPalette,
    modifier: Modifier,
) {
    Canvas(modifier = modifier) {
        val cols = values.size.coerceAtLeast(1)
        val rows = 5
        val maxVal = (values.maxOrNull() ?: 1).coerceAtLeast(1)
        val colStep = size.width / cols.toFloat()
        val rowStep = size.height / rows.toFloat()
        val dotR = 2.6.dp.toPx()

        values.forEachIndexed { c, v ->
            val filledRows = if (v == 0) 0 else ((v.toFloat() / maxVal) * rows).toInt().coerceIn(1, rows)
            val cx = colStep * c + colStep * 0.5f
            for (r in 0 until rows) {
                val fromBottom = rows - 1 - r
                val active = fromBottom < filledRows
                val cy = rowStep * r + rowStep * 0.5f
                drawCircle(
                    color = if (active) palette.ledAccent else palette.dotColor.copy(alpha = 0.14f),
                    radius = dotR,
                    center = Offset(cx, cy),
                )
            }
        }
    }
}

@Composable
private fun MetricBadge(
    label: String,
    value: String,
    palette: KbdPalette,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.keyBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, fontFamily = DotoFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.textPrimary)
        Text(text = label, fontFamily = DotoFontFamily, fontSize = 8.5.sp, color = palette.textMuted)
    }
}
