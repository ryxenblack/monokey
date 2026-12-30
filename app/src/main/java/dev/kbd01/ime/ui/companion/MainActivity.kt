package dev.kbd01.ime.ui.companion

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.KbdApplication
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.feedback.HapticsController
import dev.kbd01.ime.feedback.SoundSynth
import dev.kbd01.ime.mods.ThemeMod
import dev.kbd01.ime.ui.theme.DotMatrixBackground
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.KbdTheme
import dev.kbd01.ime.ui.theme.LocalKbdPalette
import kotlinx.coroutines.launch

private enum class CompanionTab(val label: String) {
    HOME("HOME"),
    VAULT("VAULT"),
    MODS("MODS"),
    TUNING("TUNING"),
    STUDIO("STUDIO"),
}

class MainActivity : ComponentActivity() {
    private lateinit var soundSynth: SoundSynth
    private lateinit var haptics: HapticsController
    private var imeEnabledState = mutableStateOf(false)
    private var imeDefaultState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
        )
        super.onCreate(savedInstanceState)

        val app = application as KbdApplication
        val prefs = app.preferences
        val db = app.database
        val modRepo = app.modRepository
        soundSynth = SoundSynth(this)
        haptics = HapticsController(this)
        refreshImeStatus()

        setContent {
            val settings by prefs.settings.collectAsState(initial = null)
            val resolvedSettings = settings ?: KbdSettings()
            val scope = rememberCoroutineScope()
            var activeTab by remember { mutableStateOf(CompanionTab.HOME) }
            var activeThemeMod by remember { mutableStateOf<ThemeMod?>(null) }

            LaunchedEffect(resolvedSettings.activeThemeModId) {
                activeThemeMod = modRepo.resolveActiveTheme(resolvedSettings.activeThemeModId)
            }

            KbdTheme(settings = resolvedSettings, activeThemeMod = activeThemeMod) {
                val palette = LocalKbdPalette.current
                DotMatrixBackground(
                    palette = palette,
                    animateMesh = true,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        if (settings != null && !resolvedSettings.hasCompletedOnboarding) {
                            OnboardingScreen(
                                palette = palette,
                                currentThemeId = resolvedSettings.themeId,
                                isEnabled = imeEnabledState.value,
                                isDefault = imeDefaultState.value,
                                onOpenImeSettings = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                                onShowPicker = { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
                                onSelectTheme = { id -> scope.launch { prefs.setTheme(id) } },
                                onFinish = { scope.launch { prefs.setHasCompletedOnboarding(true) } },
                            )
                        } else if (settings != null) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                AnimatedContent(
                                    targetState = activeTab,
                                    transitionSpec = {
                                        val forward = targetState.ordinal >= initialState.ordinal
                                        (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { if (forward) it / 14 else -it / 14 }) togetherWith
                                            (fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { if (forward) -it / 14 else it / 14 })
                                    },
                                    label = "companionTabTransition",
                                ) { tab ->
                                    when (tab) {
                                        CompanionTab.HOME -> HomeTab(
                                            settings = resolvedSettings,
                                            db = db,
                                            palette = palette,
                                            isEnabled = imeEnabledState.value,
                                            isDefault = imeDefaultState.value,
                                            onOpenImeSettings = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                                            onShowPicker = { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
                                            onToggleAutocorrect = { v -> scope.launch { prefs.setAutocorrect(v) } },
                                            onToggleInlineCalc = { v -> scope.launch { prefs.setInlineCalc(v) } },
                                            onToggleNumberRow = { v -> scope.launch { prefs.setNumberRow(v) } },
                                            onToggleIncognito = { v -> scope.launch { prefs.setIncognito(v) } },
                                        )

                                        CompanionTab.VAULT -> VaultTab(
                                            db = db,
                                            settings = resolvedSettings,
                                            prefs = prefs,
                                            palette = palette,
                                        )

                                        CompanionTab.MODS -> ModsTab(
                                            settings = resolvedSettings,
                                            prefs = prefs,
                                            db = db,
                                            modRepository = modRepo,
                                            palette = palette,
                                        )

                                        CompanionTab.TUNING -> TuningTab(
                                            settings = resolvedSettings,
                                            prefs = prefs,
                                            db = db,
                                            soundSynth = soundSynth,
                                            haptics = haptics,
                                            palette = palette,
                                            onReplaySetup = { scope.launch { prefs.setHasCompletedOnboarding(false) } },
                                        )

                                        CompanionTab.STUDIO -> StudioTab(
                                            settings = resolvedSettings,
                                            prefs = prefs,
                                            modRepository = modRepo,
                                            palette = palette,
                                        )
                                    }
                                }
                            }

                            // Crisp 0.75dp divider + animated 5-tab matte bottom bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.75.dp)
                                    .background(palette.keyBorder),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                                    .background(if (palette.isGlass) palette.surface.copy(alpha = 0.78f) else palette.background)
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CompanionTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    val shape = RoundedCornerShape(9.dp)
                                    val bgColor by animateColorAsState(
                                        targetValue = if (selected) palette.ledAccent.copy(alpha = 0.14f) else palette.surfaceAlt.copy(alpha = 0.4f),
                                        animationSpec = tween(160),
                                        label = "navBg",
                                    )
                                    val borderColor by animateColorAsState(
                                        targetValue = if (selected) palette.ledAccent else palette.keyBorder,
                                        animationSpec = tween(160),
                                        label = "navBorder",
                                    )
                                    val dotScale by animateFloatAsState(
                                        targetValue = if (selected) 1.25f else 0.75f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                        label = "navDot",
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(shape)
                                            .background(bgColor)
                                            .border(width = 0.75.dp, color = borderColor, shape = shape)
                                            .clickable {
                                                haptics.cursorTick(resolvedSettings.hapticStrength)
                                                activeTab = tab
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .graphicsLayer {
                                                    scaleX = dotScale
                                                    scaleY = dotScale
                                                }
                                                .clip(CircleShape)
                                                .background(if (selected) palette.ledAccent else palette.textMuted.copy(alpha = 0.25f)),
                                        )
                                        Text(
                                            text = tab.label,
                                            fontFamily = DotoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.6.sp,
                                            color = if (selected) palette.ledAccent else palette.textSecondary,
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

    override fun onResume() {
        super.onResume()
        refreshImeStatus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshImeStatus()
    }

    override fun onDestroy() {
        soundSynth.release()
        super.onDestroy()
    }

    private fun refreshImeStatus() {
        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm?.enabledInputMethodList?.any { it.packageName == packageName } == true
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        imeEnabledState.value = enabled
        imeDefaultState.value = defaultIme.startsWith("$packageName/")
    }
}
