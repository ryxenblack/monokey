package dev.kbd01.ime

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.util.Size
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.inline.InlinePresentationSpec
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.common.ImageViewStyle
import androidx.autofill.inline.common.TextViewStyle
import androidx.autofill.inline.common.ViewStyle
import androidx.autofill.inline.v1.InlineSuggestionUi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.kbd01.ime.clipboard.ClipEditActivity
import dev.kbd01.ime.clipboard.ClipboardWatcher
import dev.kbd01.ime.data.db.DailyStatEntity
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.db.ScratchpadEntity
import dev.kbd01.ime.data.db.TypoStatEntity
import dev.kbd01.ime.data.prefs.BackspaceSwipeAction
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.data.prefs.KbdThemeId
import dev.kbd01.ime.data.prefs.OneHandedMode
import dev.kbd01.ime.data.prefs.SpaceSwipeAction
import dev.kbd01.ime.data.prefs.SpaceSwipeUpAction
import dev.kbd01.ime.data.prefs.ToolbarSlot
import dev.kbd01.ime.engine.AppContextDetector
import dev.kbd01.ime.engine.EditOperation
import dev.kbd01.ime.engine.InlineEvaluator
import dev.kbd01.ime.engine.InputController
import dev.kbd01.ime.engine.LinkCleaner
import dev.kbd01.ime.engine.SelectionTransform
import dev.kbd01.ime.engine.SnippetExpander
import dev.kbd01.ime.engine.SuggestionEngine
import dev.kbd01.ime.engine.SwipeBackspaceController
import dev.kbd01.ime.engine.TextTransforms
import dev.kbd01.ime.feedback.HapticsController
import dev.kbd01.ime.feedback.SoundRole
import dev.kbd01.ime.feedback.SoundSynth
import dev.kbd01.ime.mods.BuiltInMods
import dev.kbd01.ime.mods.LayoutMod
import dev.kbd01.ime.mods.MacroDef
import dev.kbd01.ime.mods.MacroMod
import dev.kbd01.ime.mods.MacroRunner
import dev.kbd01.ime.mods.ModRepository
import dev.kbd01.ime.mods.ThemeMod
import dev.kbd01.ime.ui.companion.MainActivity
import dev.kbd01.ime.ui.keyboard.ActivePanel
import dev.kbd01.ime.ui.keyboard.CursorControlMode
import dev.kbd01.ime.ui.keyboard.KeyboardGridState
import dev.kbd01.ime.ui.keyboard.KeyboardLayer
import dev.kbd01.ime.ui.keyboard.KeyboardRoot
import dev.kbd01.ime.ui.keyboard.ShiftState
import dev.kbd01.ime.ui.keyboard.SuggestionBarState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Monokey InputMethodService — 120fps, flicker-free architecture:
 * - Single ComposeView created ONCE in onCreateInputView(). Never calls setInputView() on input switch.
 * - LifecycleRegistry moves RESUMED on onWindowShown() and STARTED on onWindowHidden() (never torn down).
 * - Isolated StateFlows prevent suggestion updates from recomposing KeyboardKeysGrid.
 * - Ignores self-triggered onUpdateSelection() passes.
 * - Clean onComputeInsets() locked to ComposeView bounds.
 * - 15ms debounced suggestion engine on Dispatchers.Default with cancelPrevious Job.
 */
class KbdInputMethodService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var preferences: KbdPreferences
    private lateinit var database: KbdDatabase
    private lateinit var modRepository: ModRepository
    private lateinit var soundSynth: SoundSynth
    private lateinit var haptics: HapticsController
    private lateinit var suggestionEngine: SuggestionEngine
    private lateinit var clipboardWatcher: ClipboardWatcher
    private val inputController = InputController()

    // Cached single ComposeView to eliminate reopen/close flicker
    private var rootComposeView: ComposeView? = null
    private var ownersAttachedToDecor = false

    // Isolated reactive slices (zero cross-recomposition)
    private val suggestionBarFlow = MutableStateFlow(SuggestionBarState())
    private val gridStateFlow = MutableStateFlow(KeyboardGridState())

    private var currentSettings by mutableStateOf(KbdSettings())
    private var activeLayoutMod by mutableStateOf<LayoutMod>(BuiltInMods.qwertyLayout)
    private var activeThemeMod by mutableStateOf<ThemeMod?>(null)
    private var activeMacroMod by mutableStateOf<MacroMod>(BuiltInMods.defaultMacroMod)

    private var lastShiftTapMs: Long = 0L
    private var lastSpaceTapMs: Long = 0L
    private var spaceActionTriggeredInSwipe = false
    private var activeEditorInfo: EditorInfo? = null
    private var lastFieldKey: String = ""
    private var learningAllowed: Boolean = false

    // Selection update dedup (ignores self-triggered commitText / deleteSurroundingText)
    private var expectedSelfSelectionUpdates = 0
    private var lastSelStart = -1
    private var lastSelEnd = -1

    // Typing burst stats
    private var sessionBurstStartMs = 0L
    private var sessionBurstWords = 0

    // Gesture accumulators
    private var spaceScrubAccum = 0f
    // Gboard-style progressive swipe-backspace selection state (zero deletion while dragging!)
    private var swipeActive = false
    private var swipeOriginalCursorPos = 0
    private var swipeTextBefore: String = ""
    private var swipeSteps: IntArray = IntArray(0)
    private var swipeCurrentWordCount = 0

    // Tab-stop snippet cursor jumps ($1, $2, ...)
    private var snippetBaseStart = 0
    private var pendingTabStops: ArrayDeque<Int> = ArrayDeque()

    // Ephemeral purge & auto-mod switching jobs (cancelled cleanly to prevent races)
    private var ephemeralPurgeJob: Job? = null
    private var autoModJob: Job? = null

    private var restoreBuffer: String = ""
    private var restoreTimerJob: Job? = null
    private var suggestionJob: Job? = null
    private var scratchpadSaveJob: Job? = null

    override fun onCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        super.onCreate()

        val app = application as KbdApplication
        preferences = app.preferences
        database = app.database
        modRepository = app.modRepository
        soundSynth = SoundSynth(this)
        haptics = HapticsController(this)
        suggestionEngine = SuggestionEngine(database.userNgramDao())
        clipboardWatcher = ClipboardWatcher(
            context = this,
            clipboardDao = database.clipboardDao(),
            scope = serviceScope,
            isEphemeralEnabled = { currentSettings.ephemeralClipboardEnabled },
        )
        clipboardWatcher.start()

        serviceScope.launch {
            preferences.settings.collectLatest { updated ->
                val layoutChanged = updated.activeLayoutModId != currentSettings.activeLayoutModId
                val themeChanged = updated.activeThemeModId != currentSettings.activeThemeModId
                val soundChanged = updated.activeSoundModId != currentSettings.activeSoundModId
                val macroChanged = updated.activeMacroModId != currentSettings.activeMacroModId
                val wasIncognito = currentSettings.incognitoEnabled
                currentSettings = updated

                if (wasIncognito != updated.incognitoEnabled) {
                    learningAllowed = canLearnForCurrentField()
                }
                if (layoutChanged) activeLayoutMod = modRepository.resolveActiveLayout(updated.activeLayoutModId)
                if (themeChanged) activeThemeMod = modRepository.resolveActiveTheme(updated.activeThemeModId)
                if (macroChanged) activeMacroMod = modRepository.resolveActiveMacros(updated.activeMacroModId)
                if (soundChanged) {
                    val pack = modRepository.resolveActiveSoundPack(updated.activeSoundModId)
                    soundSynth.loadCustomPack(pack?.first, pack?.second)
                }
            }
        }

        // Initial mod hydration
        serviceScope.launch {
            modRepository.ensureBuiltInsSeeded()
            activeLayoutMod = modRepository.resolveActiveLayout(currentSettings.activeLayoutModId)
            activeThemeMod = modRepository.resolveActiveTheme(currentSettings.activeThemeModId)
            activeMacroMod = modRepository.resolveActiveMacros(currentSettings.activeMacroModId)
            val pack = modRepository.resolveActiveSoundPack(currentSettings.activeSoundModId)
            soundSynth.loadCustomPack(pack?.first, pack?.second)
        }

        // Re-resolve active mods (respecting any per-app auto-mod rule!) if edited in MODS or STUDIO
        serviceScope.launch {
            database.modDao().observeAll().collectLatest {
                refreshActiveModsForCurrentApp()
            }
        }

        // Persistent scratchpad sync
        serviceScope.launch {
            database.scratchpadDao().observe().collectLatest { entity ->
                val dbText = entity?.content.orEmpty()
                val cur = gridStateFlow.value
                if (!cur.scratchpadCaptureTyping && dbText != cur.scratchpadText) {
                    gridStateFlow.value = cur.copy(scratchpadText = dbText)
                }
            }
        }

        // Load 115k uncensored binary .fdic dictionary asynchronously on Dispatchers.IO
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val fdicBytes = assets.open("en_100k_uncensored.fdic").use { it.readBytes() }
                val priority = runCatching {
                    assets.open("priority_terms.txt").bufferedReader().useLines { lines ->
                        lines.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    }
                }.getOrDefault(emptySet())
                suggestionEngine.loadFromBytes(fdicBytes, priority)
            }
        }
    }

    override fun onCreateInputView(): View {
        // Attach owners ONCE to window.window.decorView
        if (!ownersAttachedToDecor) {
            window?.window?.decorView?.let { decor ->
                decor.setViewTreeLifecycleOwner(this)
                decor.setViewTreeViewModelStoreOwner(this)
                decor.setViewTreeSavedStateRegistryOwner(this)
                ownersAttachedToDecor = true
            }
        }

        // Reuse the exact single ComposeView instance — eliminates close/reopen flicker!
        rootComposeView?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }

        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@KbdInputMethodService)
            setViewTreeViewModelStoreOwner(this@KbdInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@KbdInputMethodService)

            setContent {
                val settings by preferences.settings.collectAsState(initial = currentSettings)
                val clips by database.clipboardDao().observePreviews(80).collectAsState(initial = emptyList())
                val snippets by database.snippetDao().observeAll().collectAsState(initial = emptyList())

                KeyboardRoot(
                    settings = settings,
                    activeLayoutMod = activeLayoutMod,
                    activeThemeMod = activeThemeMod,
                    activeMacros = activeMacroMod.macros,
                    suggestionStateFlow = suggestionBarFlow,
                    gridStateFlow = gridStateFlow,
                    clipboardPreviews = clips,
                    snippets = snippets,
                    onDownFeedback = { isSpecial, roleName ->
                        val role = when (roleName) {
                            "space" -> SoundRole.SPACE
                            "backspace" -> SoundRole.BACKSPACE
                            "enter" -> SoundRole.ENTER
                            else -> SoundRole.DEFAULT
                        }
                        soundSynth.play(currentSettings.soundProfile, isSpecialKey = isSpecial, role = role)
                        haptics.keyTap(currentSettings.hapticStrength, isSpecialKey = isSpecial)
                    },
                    onChar = ::handleChar,
                    onBackspace = ::handleBackspace,
                    onShiftTap = ::handleShiftTap,
                    onLayerChange = { layer ->
                        gridStateFlow.value = gridStateFlow.value.copy(layer = layer)
                    },
                    onSpace = ::handleSpace,
                    onEnter = ::handleEnter,
                    onCustomAction = ::handleCustomLayoutAction,
                    onToolbarSlot = ::handleToolbarSlot,
                    onSelectPanel = ::handleSelectPanel,
                    onCursorModeChange = { mode ->
                        gridStateFlow.value = gridStateFlow.value.copy(cursorMode = mode)
                    },
                    onToggleSelectMode = {
                        val cur = gridStateFlow.value
                        val nextSel = !cur.selectMode
                        if (nextSel) {
                            haptics.modeLockPulse(currentSettings.hapticStrength)
                        } else {
                            haptics.cursorTick(currentSettings.hapticStrength)
                        }
                        gridStateFlow.value = cur.copy(selectMode = nextSel)
                    },
                    onMoveCursor = { keyCode ->
                        haptics.cursorTick(currentSettings.hapticStrength)
                        inputController.sendDpad(currentInputConnection, keyCode, selectMode = gridStateFlow.value.selectMode)
                    },
                    onContextAction = { actionId ->
                        inputController.performContextMenu(currentInputConnection, actionId)
                    },
                    onSpaceScrubDelta = ::handleSpaceScrubDelta,
                    onSpaceScrubEnd = {
                        spaceScrubAccum = 0f
                        spaceActionTriggeredInSwipe = false
                    },
                    onSpaceSwipeUp = ::handleSpaceSwipeUp,
                    onSwipeBackspaceTravel = ::handleSwipeBackspaceTravel,
                    onSwipeBackspaceEnd = ::handleSwipeBackspaceEnd,
                    onRestoreSwipeDelete = ::handleRestoreSwipeDelete,
                    onPickSuggestion = ::handlePickSuggestion,
                    onAcceptCalc = ::handleAcceptCalc,
                    onSelectionTransform = ::handleSelectionTransform,
                    onNextTabStop = ::handleNextTabStop,
                    onOpenSettings = ::openCompanionApp,
                    onOpenVault = ::openCompanionApp,
                    onSetOneHanded = { mode: OneHandedMode ->
                        serviceScope.launch { preferences.setOneHandedMode(mode) }
                    },
                    onPasteClip = ::handlePasteClip,
                    onEditClip = { clipId ->
                        startActivity(ClipEditActivity.createIntent(this@KbdInputMethodService, clipId))
                    },
                    onTogglePinClip = { clipId, pin ->
                        serviceScope.launch(Dispatchers.IO) {
                            database.clipboardDao().setPinned(clipId, pin)
                        }
                    },
                    onDeleteClip = { clipId ->
                        serviceScope.launch(Dispatchers.IO) {
                            database.clipboardDao().deleteById(clipId)
                        }
                    },
                    onInsertSnippet = { text ->
                        markSelfMutation()
                        inputController.commitText(currentInputConnection, text, EditOperation.Kind.SNIPPET_EXPAND)
                        gridStateFlow.value = gridStateFlow.value.copy(activePanel = ActivePanel.KEYS)
                        syncUndoRedo()
                    },
                    onRunMacro = ::handleRunMacro,
                    onToggleScratchpadCapture = {
                        val cur = gridStateFlow.value
                        gridStateFlow.value = cur.copy(scratchpadCaptureTyping = !cur.scratchpadCaptureTyping)
                    },
                    onPasteScratchpad = {
                        val draft = gridStateFlow.value.scratchpadText
                        if (draft.isNotEmpty()) {
                            serviceScope.launch {
                                markSelfMutation()
                                inputController.pasteChunked(currentInputConnection, draft)
                                gridStateFlow.value = gridStateFlow.value.copy(
                                    activePanel = ActivePanel.KEYS,
                                    scratchpadCaptureTyping = false,
                                )
                                syncUndoRedo()
                            }
                        }
                    },
                    onClearScratchpad = { updateScratchpadText("") },
                    onSpecialKey = ::handleSpecialContextKey,
                    onPasteUrlClean = ::handlePasteUrlClean,
                )
            }
        }.also { rootComposeView = it }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        activeEditorInfo = info
        learningAllowed = canLearnForCurrentField()
        val fieldKey = "${info?.packageName}:${info?.fieldId}:${info?.inputType}"
        val isSameFieldRestart = restarting && fieldKey == lastFieldKey
        if (fieldKey != lastFieldKey) {
            inputController.undoRedo.clear()
            lastFieldKey = fieldKey
            sessionBurstStartMs = 0L
            sessionBurstWords = 0
            pendingTabStops.clear()
        }
        val appContext = AppContextDetector.detect(info)
        clipboardWatcher.captureCurrentClip()
        serviceScope.launch { suggestionEngine.refreshPersonalCache() }
        refreshActiveModsForCurrentApp()

        // Preserve active tool panel (especially CURSOR / Trackpad!) across same-field restarts
        // so dragging down in Trackpad never kicks the user back to KEYS!
        val cur = gridStateFlow.value
        val keepPanel = isSameFieldRestart && cur.activePanel == ActivePanel.CURSOR
        gridStateFlow.value = cur.copy(
            imeActionLabel = resolveActionLabel(info),
            appContext = appContext,
            activePanel = if (keepPanel) cur.activePanel else ActivePanel.KEYS,
            layer = if (keepPanel) cur.layer else KeyboardLayer.ALPHA,
            shiftState = if (keepPanel) cur.shiftState else if (shouldAutoCapNow()) ShiftState.SHIFTED else ShiftState.OFF,
            ctrlSticky = if (keepPanel) cur.ctrlSticky else false,
            selectMode = if (keepPanel) cur.selectMode else false,
            scratchpadCaptureTyping = false,
            canUndo = inputController.undoRedo.canUndo,
            canRedo = inputController.undoRedo.canRedo,
            isVisible = true,
        )
        if (!keepPanel) {
            suggestionBarFlow.value = SuggestionBarState()
        }
    }

    private fun refreshActiveModsForCurrentApp() {
        val targetPkg = activeEditorInfo?.packageName.orEmpty()
        autoModJob?.cancel()
        autoModJob = serviceScope.launch {
            val rule = if (targetPkg.isNotEmpty()) database.appModRuleDao().getForPackage(targetPkg) else null
            if (rule != null) {
                activeLayoutMod = modRepository.resolveActiveLayout(rule.layoutModId.ifBlank { currentSettings.activeLayoutModId })
                activeThemeMod = modRepository.resolveActiveTheme(rule.themeModId.ifBlank { currentSettings.activeThemeModId })
                activeMacroMod = modRepository.resolveActiveMacros(rule.macroModId.ifBlank { currentSettings.activeMacroModId })
            } else {
                activeLayoutMod = modRepository.resolveActiveLayout(currentSettings.activeLayoutModId)
                activeThemeMod = modRepository.resolveActiveTheme(currentSettings.activeThemeModId)
                activeMacroMod = modRepository.resolveActiveMacros(currentSettings.activeMacroModId)
            }
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (expectedSelfSelectionUpdates > 0) {
            expectedSelfSelectionUpdates--
            lastSelStart = newSelStart
            lastSelEnd = newSelEnd
            return
        }
        if (newSelStart == lastSelStart && newSelEnd == lastSelEnd) return
        lastSelStart = newSelStart
        lastSelEnd = newSelEnd
        // Skip side effects while actively dragging in Trackpad or Swipe-Backspace
        if (!swipeActive && gridStateFlow.value.activePanel != ActivePanel.CURSOR) {
            updateSelectionTransformStrip(newSelStart != newSelEnd)
            scheduleSuggestionsRefresh()
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val inputView = rootComposeView ?: return
        val h = inputView.height
        if (h > 0) {
            val top = inputView.top.coerceAtLeast(0)
            outInsets.contentTopInsets = top
            outInsets.visibleTopInsets = top
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        // Transition cleanly to RESUMED (never tearing down composition)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        clipboardWatcher.captureCurrentClip()
        ephemeralPurgeJob?.cancel()
        ephemeralPurgeJob = serviceScope.launch {
            while (true) {
                delay(15_000L)
                clipboardWatcher.purgeExpiredNow()
            }
        }
        gridStateFlow.value = gridStateFlow.value.copy(isVisible = true)
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        ephemeralPurgeJob?.cancel()
        // Drop back to STARTED (NOT CREATED/DESTROYED) so reopening is instant with zero flicker!
        gridStateFlow.value = gridStateFlow.value.copy(isVisible = false, scratchpadCaptureTyping = false)
        suggestionBarFlow.value = suggestionBarFlow.value.copy(inlineAutofill = emptyList())
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.currentState = Lifecycle.State.STARTED
        }
    }

    override fun onDestroy() {
        restoreTimerJob?.cancel()
        suggestionJob?.cancel()
        scratchpadSaveJob?.cancel()
        ephemeralPurgeJob?.cancel()
        autoModJob?.cancel()
        clipboardWatcher.stop()
        serviceScope.cancel()
        soundSynth.release()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        rootComposeView = null
        super.onDestroy()
    }

    // --- Native Inline Autofill (API 30+) ---
    @Suppress("RestrictedApi")
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest {
        val styleBundle = UiVersions.newStylesBuilder()
            .addStyle(
                InlineSuggestionUi.newStyleBuilder()
                    .setSingleIconChipStyle(
                        ViewStyle.Builder()
                            .setBackgroundColor(AndroidColor.TRANSPARENT)
                            .build(),
                    )
                    .setChipStyle(
                        ViewStyle.Builder()
                            .setBackgroundColor(AndroidColor.parseColor("#181818"))
                            .setPadding(16, 4, 16, 4)
                            .build(),
                    )
                    .setTitleStyle(
                        TextViewStyle.Builder()
                            .setTextColor(AndroidColor.parseColor("#F5F5F2"))
                            .setTextSize(12f)
                            .build(),
                    )
                    .setSubtitleStyle(
                        TextViewStyle.Builder()
                            .setTextColor(AndroidColor.parseColor("#A0A0A0"))
                            .setTextSize(10f)
                            .build(),
                    )
                    .setStartIconStyle(ImageViewStyle.Builder().build())
                    .build(),
            )
            .build()

        val spec = InlinePresentationSpec.Builder(Size(100, 64), Size(720, 96))
            .setStyle(styleBundle)
            .build()

        return InlineSuggestionsRequest.Builder(listOf(spec))
            .setMaxSuggestionCount(6)
            .build()
    }

    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        suggestionBarFlow.value = suggestionBarFlow.value.copy(inlineAutofill = response.inlineSuggestions)
        return true
    }

    // --- Input & Gesture Handlers ---
    private fun handleChar(ch: String) {
        val cur = gridStateFlow.value
        if (cur.activePanel == ActivePanel.SCRATCHPAD && cur.scratchpadCaptureTyping) {
            updateScratchpadText(cur.scratchpadText + ch)
            if (cur.shiftState == ShiftState.SHIFTED) gridStateFlow.value = cur.copy(shiftState = ShiftState.OFF, scratchpadText = cur.scratchpadText + ch)
            return
        }
        if (cur.ctrlSticky && ch.length == 1 && ch[0].isLetter()) {
            val code = KeyEvent.KEYCODE_A + (ch[0].lowercaseChar() - 'a')
            inputController.sendCtrlKey(currentInputConnection, code)
            gridStateFlow.value = cur.copy(ctrlSticky = false)
            return
        }
        markSelfMutation()
        inputController.commitText(currentInputConnection, ch)
        if (cur.shiftState == ShiftState.SHIFTED) {
            gridStateFlow.value = cur.copy(shiftState = ShiftState.OFF)
        }
        dismissRestoreChip()
        syncUndoRedo()
        scheduleSuggestionsRefresh()
    }

    private fun handleBackspace() {
        val cur = gridStateFlow.value
        if (cur.activePanel == ActivePanel.SCRATCHPAD && cur.scratchpadCaptureTyping) {
            if (cur.scratchpadText.isNotEmpty()) updateScratchpadText(cur.scratchpadText.dropLast(1))
            return
        }
        markSelfMutation()
        inputController.deleteBackward(currentInputConnection, 1)
        syncUndoRedo()
        scheduleSuggestionsRefresh()
    }

    private fun handleShiftTap() {
        val cur = gridStateFlow.value
        if (cur.activePanel != ActivePanel.SCRATCHPAD && inputController.cycleSelectedCase(currentInputConnection)) {
            markSelfMutation()
            syncUndoRedo()
            return
        }
        val now = System.currentTimeMillis()
        val isDoubleTap = (now - lastShiftTapMs) < 320L
        lastShiftTapMs = now
        val next = when (cur.shiftState) {
            ShiftState.OFF -> ShiftState.SHIFTED
            ShiftState.SHIFTED -> if (isDoubleTap) ShiftState.CAPS_LOCK else ShiftState.OFF
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
        if (next == ShiftState.CAPS_LOCK) {
            haptics.modeLockPulse(currentSettings.hapticStrength)
        }
        gridStateFlow.value = cur.copy(shiftState = next)
    }

    private fun handleSpace() {
        val cur = gridStateFlow.value
        if (cur.activePanel == ActivePanel.SCRATCHPAD && cur.scratchpadCaptureTyping) {
            updateScratchpadText(cur.scratchpadText + " ")
            return
        }
        val ic = currentInputConnection

        // 0. Double-Space Period (replaces trailing "word " with "word. " and auto-caps next sentence)
        val nowMs = System.currentTimeMillis()
        val beforeSpace = ic?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        if (currentSettings.doubleSpacePeriodEnabled &&
            (nowMs - lastSpaceTapMs) in 1..380 &&
            beforeSpace.length >= 2 &&
            beforeSpace.last() == ' ' &&
            beforeSpace[beforeSpace.length - 2].isLetterOrDigit()
        ) {
            lastSpaceTapMs = 0L
            markSelfMutation()
            inputController.replaceBeforeCursor(ic, 1, ". ", EditOperation.Kind.TYPED_TEXT)
            if (currentSettings.autoCapEnabled) {
                gridStateFlow.value = gridStateFlow.value.copy(shiftState = ShiftState.SHIFTED)
            }
            syncUndoRedo()
            return
        }
        lastSpaceTapMs = nowMs

        // 1. Inline Calc auto-commit
        val calc = suggestionBarFlow.value.calcResult
        if (currentSettings.inlineCalcEnabled && calc != null) {
            markSelfMutation()
            inputController.replaceBeforeCursor(
                ic = ic,
                charsToRemove = calc.charsToReplace,
                replacement = "${calc.displayResult} ",
                kind = EditOperation.Kind.CALC_REPLACE,
            )
            suggestionBarFlow.value = suggestionBarFlow.value.copy(calcResult = null, suggestions = emptyList())
            syncUndoRedo()
            return
        }

        // 2. Regex expanders from active macro mod
        val beforeText = ic?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val rx = MacroRunner.matchRegexExpander(beforeText, activeMacroMod.regexExpanders)
        if (rx != null) {
            markSelfMutation()
            inputController.replaceBeforeCursor(ic, rx.first, "${rx.second} ", EditOperation.Kind.SNIPPET_EXPAND)
            syncUndoRedo()
            return
        }

        // 3. Snippet trigger expansion (with $1/$2 tab-stop cursor placement!)
        val trigger = SnippetExpander.extractTriggerBeforeCursor(beforeText)
        if (trigger != null) {
            serviceScope.launch {
                val snippet = withContext(Dispatchers.IO) { database.snippetDao().findByTrigger(trigger) }
                markSelfMutation()
                if (snippet != null) {
                    val expanded = SnippetExpander.expandWithTabStops(snippet)
                    val icLive = currentInputConnection
                    val extracted = icLive?.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)
                    val cursorNow = extracted?.selectionEnd ?: -1
                    inputController.replaceBeforeCursor(icLive, trigger.length, expanded.text, EditOperation.Kind.SNIPPET_EXPAND)
                    if (expanded.tabStops.isNotEmpty() && cursorNow >= trigger.length) {
                        snippetBaseStart = cursorNow - trigger.length
                        pendingTabStops.clear()
                        val firstStop = snippetBaseStart + expanded.tabStops.first()
                        icLive?.setSelection(firstStop, firstStop)
                        expanded.tabStops.drop(1).forEach { pendingTabStops.addLast(it) }
                        suggestionBarFlow.value = suggestionBarFlow.value.copy(
                            hasNextTabStop = pendingTabStops.isNotEmpty(),
                        )
                    } else {
                        inputController.commitText(icLive, " ")
                    }
                } else {
                    inputController.commitText(currentInputConnection, " ")
                }
                syncUndoRedo()
            }
            return
        }

        // 4. Autocorrect + Stats + Room N-grams
        val currentWord = inputController.currentWordBeforeCursor(ic)
        val prevWord = inputController.previousWordBefore(ic, currentWord.length)
        var finalWord = currentWord
        var replacedTypo: String? = null

        markSelfMutation()
        if (currentSettings.autocorrectEnabled && currentWord.length >= 2) {
            val replacement = suggestionEngine.autocorrectOnSpace(currentWord)
            if (replacement != null) {
                inputController.replaceBeforeCursor(ic, currentWord.length, "$replacement ", EditOperation.Kind.AUTOCORRECT)
                replacedTypo = currentWord
                finalWord = replacement
            } else {
                inputController.commitText(ic, " ")
            }
        } else {
            inputController.commitText(ic, " ")
        }

        if (finalWord.isNotBlank()) {
            recordTypingStats(finalWord, replacedTypo)
            if (!finalWord.contains(' ')) {
                serviceScope.launch {
                    suggestionEngine.recordCommittedWord(prevWord, finalWord, learningAllowed)
                }
            }
        }
        syncUndoRedo()
        scheduleSuggestionsRefresh()
        if (shouldAutoCapNow()) {
            gridStateFlow.value = gridStateFlow.value.copy(shiftState = ShiftState.SHIFTED)
        }
    }

    private fun handleEnter() {
        val cur = gridStateFlow.value
        if (cur.activePanel == ActivePanel.SCRATCHPAD && cur.scratchpadCaptureTyping) {
            updateScratchpadText(cur.scratchpadText + "\n")
            return
        }
        val ic = currentInputConnection ?: return
        val info = activeEditorInfo
        val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val hasCustomAction = actionId != EditorInfo.IME_ACTION_NONE &&
            actionId != EditorInfo.IME_ACTION_UNSPECIFIED &&
            (info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0)

        if (hasCustomAction && actionId != EditorInfo.IME_ACTION_NONE) {
            if (!ic.performEditorAction(actionId)) {
                markSelfMutation()
                inputController.commitText(ic, "\n")
            }
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        suggestionBarFlow.value = suggestionBarFlow.value.copy(suggestions = emptyList(), calcResult = null)
        syncUndoRedo()
    }

    private fun handleCustomLayoutAction(action: String) {
        when (action) {
            "CURSOR_LEFT" -> inputController.sendDpad(currentInputConnection, KeyEvent.KEYCODE_DPAD_LEFT)
            "CURSOR_RIGHT" -> inputController.sendDpad(currentInputConnection, KeyEvent.KEYCODE_DPAD_RIGHT)
            "UNDO" -> handleUndo()
            "REDO" -> handleRedo()
            "TRACKPAD" -> handleSelectPanel(ActivePanel.CURSOR)
            "SNIPPETS" -> handleSelectPanel(ActivePanel.SNIPPETS)
            "CLIPBOARD" -> handleSelectPanel(ActivePanel.CLIPBOARD)
            "CTRL" -> {
                val cur = gridStateFlow.value
                val next = !cur.ctrlSticky
                if (next) haptics.modeLockPulse(currentSettings.hapticStrength)
                gridStateFlow.value = cur.copy(ctrlSticky = next)
            }
            else -> if (action.startsWith("MACRO:")) {
                val id = action.removePrefix("MACRO:")
                val macro = activeMacroMod.macros.firstOrNull { it.id == id } ?: return
                handleRunMacro(macro)
            }
        }
    }

    private fun handleToolbarSlot(slot: ToolbarSlot) {
        soundSynth.play(currentSettings.soundProfile, isSpecialKey = true, role = SoundRole.DEFAULT)
        haptics.cursorTick(currentSettings.hapticStrength)
        when (slot) {
            ToolbarSlot.UNDO -> handleUndo()
            ToolbarSlot.REDO -> handleRedo()
            ToolbarSlot.TRACKPAD -> togglePanel(ActivePanel.CURSOR)
            ToolbarSlot.CLIPBOARD -> togglePanel(ActivePanel.CLIPBOARD)
            ToolbarSlot.SNIPPETS -> togglePanel(ActivePanel.SNIPPETS)
            ToolbarSlot.SCRATCHPAD -> togglePanel(ActivePanel.SCRATCHPAD)
            ToolbarSlot.MACROS -> togglePanel(ActivePanel.MACROS)
            ToolbarSlot.ONE_HANDED -> {
                val next = when (currentSettings.oneHandedMode) {
                    OneHandedMode.OFF -> OneHandedMode.RIGHT
                    OneHandedMode.RIGHT -> OneHandedMode.LEFT
                    OneHandedMode.LEFT -> OneHandedMode.OFF
                }
                serviceScope.launch { preferences.setOneHandedMode(next) }
            }
            ToolbarSlot.INCOGNITO -> {
                serviceScope.launch { preferences.setIncognito(!currentSettings.incognitoEnabled) }
            }
            ToolbarSlot.THEME_SWITCH -> {
                val all = KbdThemeId.entries
                val next = all[(currentSettings.themeId.ordinal + 1) % all.size]
                serviceScope.launch { preferences.setTheme(next) }
            }
            ToolbarSlot.CTRL -> {
                val cur = gridStateFlow.value
                val next = !cur.ctrlSticky
                if (next) haptics.modeLockPulse(currentSettings.hapticStrength)
                gridStateFlow.value = cur.copy(ctrlSticky = next)
            }
        }
    }

    private fun togglePanel(target: ActivePanel) {
        val cur = gridStateFlow.value
        val next = if (cur.activePanel == target) ActivePanel.KEYS else target
        gridStateFlow.value = cur.copy(
            activePanel = next,
            scratchpadCaptureTyping = if (next == ActivePanel.SCRATCHPAD) cur.scratchpadCaptureTyping else false,
        )
    }

    private fun handleSelectPanel(panel: ActivePanel) {
        val cur = gridStateFlow.value
        gridStateFlow.value = cur.copy(
            activePanel = panel,
            scratchpadCaptureTyping = if (panel == ActivePanel.SCRATCHPAD) cur.scratchpadCaptureTyping else false,
        )
    }

    private fun handleRunMacro(macro: MacroDef) {
        markSelfMutation()
        MacroRunner.execute(macro, currentInputConnection, inputController)
        gridStateFlow.value = gridStateFlow.value.copy(activePanel = ActivePanel.KEYS)
        syncUndoRedo()
    }

    private fun handlePickSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val current = inputController.currentWordBeforeCursor(ic)
        val prevWord = inputController.previousWordBefore(ic, current.length)
        markSelfMutation()
        inputController.replaceBeforeCursor(ic, current.length, "$word ", EditOperation.Kind.AUTOCORRECT)
        recordTypingStats(word, if (!word.equals(current, ignoreCase = true) && current.length >= 2) current else null)
        if (!word.contains(' ')) {
            serviceScope.launch { suggestionEngine.recordCommittedWord(prevWord, word, learningAllowed) }
        }
        suggestionBarFlow.value = suggestionBarFlow.value.copy(suggestions = emptyList())
        syncUndoRedo()
    }

    private fun handleAcceptCalc(result: InlineEvaluator.EvalResult) {
        markSelfMutation()
        inputController.replaceBeforeCursor(currentInputConnection, result.charsToReplace, result.displayResult, EditOperation.Kind.CALC_REPLACE)
        suggestionBarFlow.value = suggestionBarFlow.value.copy(calcResult = null)
        syncUndoRedo()
    }

    private fun handleSpaceScrubDelta(dxPx: Float) {
        val action = if (dxPx < 0f) currentSettings.spaceSwipeLeftAction else currentSettings.spaceSwipeRightAction
        if (action == SpaceSwipeAction.SWITCH_LAYOUT || action == SpaceSwipeAction.SWITCH_MOD) {
            if (!spaceActionTriggeredInSwipe && kotlin.math.abs(dxPx) > 12f) {
                spaceActionTriggeredInSwipe = true
                haptics.modeLockPulse(currentSettings.hapticStrength)
                if (action == SpaceSwipeAction.SWITCH_LAYOUT) {
                    val order = listOf("builtin_qwerty", "builtin_terminal_mono", "builtin_colemak_dh", "builtin_writers_deck")
                    val idx = order.indexOf(currentSettings.activeLayoutModId)
                    val nextId = order[(idx + 1) % order.size]
                    serviceScope.launch { preferences.setActiveLayoutMod(nextId) }
                } else {
                    val themes = KbdThemeId.entries
                    val next = themes[(currentSettings.themeId.ordinal + 1) % themes.size]
                    serviceScope.launch { preferences.setTheme(next) }
                }
            }
            return
        }
        val sens = currentSettings.spaceScrubSensitivity.coerceIn(0.5f, 2.0f)
        val stepPx = (14f * resources.displayMetrics.density / sens).coerceAtLeast(8f)
        spaceScrubAccum += dxPx
        while (spaceScrubAccum >= stepPx) {
            spaceScrubAccum -= stepPx
            haptics.cursorTick(currentSettings.hapticStrength)
            inputController.sendDpad(currentInputConnection, KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        while (spaceScrubAccum <= -stepPx) {
            spaceScrubAccum += stepPx
            haptics.cursorTick(currentSettings.hapticStrength)
            inputController.sendDpad(currentInputConnection, KeyEvent.KEYCODE_DPAD_LEFT)
        }
    }

    private fun handleSpaceSwipeUp() {
        haptics.cursorTick(currentSettings.hapticStrength)
        when (currentSettings.spaceSwipeUpAction) {
            SpaceSwipeUpAction.OPEN_CLIPBOARD -> togglePanel(ActivePanel.CLIPBOARD)
            SpaceSwipeUpAction.OPEN_TRACKPAD -> togglePanel(ActivePanel.CURSOR)
            SpaceSwipeUpAction.OPEN_MACROS -> togglePanel(ActivePanel.MACROS)
            SpaceSwipeUpAction.NONE -> Unit
        }
    }

    /**
     * Exact Gboard-style progressive swipe-backspace:
     * - Zero deletion while dragging; highlights exact backward word/newline steps via setSelection.
     * - Slide right decrements count and un-highlights; 0 collapses selection and cancels deletion.
     * - Commits deletion + 4s RESTORE chip on finger release.
     */
    private fun handleSwipeBackspaceTravel(travelPx: Float) {
        val ic = currentInputConnection ?: return
        val deadzonePx = SwipeBackspaceController.DEFAULT_DEADZONE_DP * resources.displayMetrics.density
        val stepPx = currentSettings.swipeBackspaceThresholdDp * resources.displayMetrics.density

        if (!swipeActive) {
            swipeActive = true
            swipeCurrentWordCount = 0
            swipeTextBefore = ic.getTextBeforeCursor(600, 0)?.toString().orEmpty()
            val extracted = ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)
            swipeOriginalCursorPos = extracted?.selectionEnd ?: swipeTextBefore.length
            swipeSteps = SwipeBackspaceController.computeBackwardSteps(swipeTextBefore)
        }

        val target = SwipeBackspaceController.targetWordCount(
            startX = travelPx,
            currentX = 0f,
            deadzonePx = deadzonePx,
            wordStepPx = stepPx,
            maxSteps = swipeSteps.size,
        )
        if (target == swipeCurrentWordCount) return
        swipeCurrentWordCount = target
        haptics.cursorTick(currentSettings.hapticStrength)

        val highlightChars = SwipeBackspaceController.charsToHighlight(swipeSteps, target)
        val selStart = (swipeOriginalCursorPos - highlightChars).coerceAtLeast(0)
        markSelfMutation()
        ic.setSelection(selStart, swipeOriginalCursorPos)
        suggestionBarFlow.value = suggestionBarFlow.value.copy(swipePreviewCount = target)
    }

    private fun shouldAutoCapNow(): Boolean {
        if (!currentSettings.autoCapEnabled) return false
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(6, 0)?.toString().orEmpty()
        if (before.isEmpty()) return true
        if (before.endsWith("\n")) return true
        val trimmed = before.trimEnd(' ')
        if (trimmed.length < before.length && trimmed.isNotEmpty()) {
            val last = trimmed.last()
            if (last == '.' || last == '!' || last == '?') return true
        }
        return false
    }

    private fun handleSwipeBackspaceEnd() {
        val ic = currentInputConnection
        val count = swipeCurrentWordCount
        if (swipeActive && ic != null) {
            if (count > 0) {
                val selected = ic.getSelectedText(0)?.toString().orEmpty()
                if (selected.isNotEmpty()) {
                    restoreBuffer = selected
                    markSelfMutation()
                    ic.commitText("", 1)
                    inputController.undoRedo.record(
                        EditOperation(EditOperation.Kind.DELETION, deletedText = selected, insertedText = ""),
                    )
                    suggestionBarFlow.value = suggestionBarFlow.value.copy(
                        restoreAvailableCount = count,
                        swipePreviewCount = 0,
                    )
                    restoreTimerJob?.cancel()
                    restoreTimerJob = serviceScope.launch {
                        delay(4_000L)
                        dismissRestoreChip()
                    }
                }
            } else {
                markSelfMutation()
                ic.setSelection(swipeOriginalCursorPos, swipeOriginalCursorPos)
                suggestionBarFlow.value = suggestionBarFlow.value.copy(swipePreviewCount = 0)
            }
        }
        swipeActive = false
        swipeCurrentWordCount = 0
        swipeSteps = IntArray(0)
        swipeTextBefore = ""
        syncUndoRedo()
    }

    private fun handleSelectionTransform(transform: SelectionTransform) {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isEmpty()) return
        val transformed = TextTransforms.apply(selected, transform)
        markSelfMutation()
        ic.beginBatchEdit()
        try {
            ic.commitText(transformed, 1)
            val ext = ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)
            if (ext != null) {
                val end = ext.selectionEnd
                ic.setSelection((end - transformed.length).coerceAtLeast(0), end)
            }
        } finally {
            ic.endBatchEdit()
        }
        inputController.undoRedo.record(EditOperation(EditOperation.Kind.CASE_CYCLE, selected, transformed))
        haptics.cursorTick(currentSettings.hapticStrength)
        updateSelectionTransformStrip(true)
        syncUndoRedo()
    }

    private fun handleNextTabStop() {
        val ic = currentInputConnection ?: return
        val nextRel = pendingTabStops.removeFirstOrNull()
        if (nextRel != null) {
            val targetPos = (snippetBaseStart + nextRel).coerceAtLeast(0)
            markSelfMutation()
            ic.setSelection(targetPos, targetPos)
            haptics.cursorTick(currentSettings.hapticStrength)
        }
        suggestionBarFlow.value = suggestionBarFlow.value.copy(hasNextTabStop = pendingTabStops.isNotEmpty())
    }

    private fun updateSelectionTransformStrip(hasSel: Boolean) {
        if (!hasSel) {
            if (suggestionBarFlow.value.hasSelection) {
                suggestionBarFlow.value = suggestionBarFlow.value.copy(hasSelection = false, selectedStatsLabel = "")
            }
            return
        }
        val selected = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        if (selected.isEmpty()) {
            suggestionBarFlow.value = suggestionBarFlow.value.copy(hasSelection = false, selectedStatsLabel = "")
        } else {
            suggestionBarFlow.value = suggestionBarFlow.value.copy(
                hasSelection = true,
                selectedStatsLabel = TextTransforms.selectionStatsLabel(selected),
            )
        }
    }

    private fun handleRestoreSwipeDelete() {
        if (restoreBuffer.isEmpty()) return
        markSelfMutation()
        inputController.commitText(currentInputConnection, restoreBuffer, EditOperation.Kind.PASTE)
        dismissRestoreChip()
        syncUndoRedo()
    }

    private fun dismissRestoreChip() {
        restoreTimerJob?.cancel()
        restoreBuffer = ""
        if (suggestionBarFlow.value.restoreAvailableCount != 0) {
            suggestionBarFlow.value = suggestionBarFlow.value.copy(restoreAvailableCount = 0)
        }
    }

    private fun handlePasteClip(clipId: Long, cleanUrls: Boolean) {
        serviceScope.launch {
            val full = withContext(Dispatchers.IO) { database.clipboardDao().getFullText(clipId) } ?: return@launch
            val ic = currentInputConnection ?: return@launch
            val payload = if (cleanUrls) LinkCleaner.cleanText(full) else full
            markSelfMutation()
            runCatching { inputController.pasteChunked(ic, payload) }
            gridStateFlow.value = gridStateFlow.value.copy(activePanel = ActivePanel.KEYS)
            syncUndoRedo()
        }
    }

    private fun handleSpecialContextKey(key: String) {
        val ic = currentInputConnection ?: return
        when (key) {
            "ESC" -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE))
            }
            "TAB" -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_TAB))
            }
            "CTRL" -> {
                val cur = gridStateFlow.value
                gridStateFlow.value = cur.copy(ctrlSticky = !cur.ctrlSticky)
            }
            else -> {
                markSelfMutation()
                inputController.commitText(ic, key)
                syncUndoRedo()
            }
        }
    }

    private fun handlePasteUrlClean() {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val raw = runCatching { cm.primaryClip?.getItemAt(0)?.text?.toString() }.getOrNull() ?: return
        val cleaned = LinkCleaner.cleanText(raw)
        serviceScope.launch {
            markSelfMutation()
            inputController.pasteChunked(currentInputConnection, cleaned)
            syncUndoRedo()
        }
    }

    private fun handleUndo() {
        markSelfMutation()
        if (inputController.undo(currentInputConnection)) {
            syncUndoRedo()
            scheduleSuggestionsRefresh()
        }
    }

    private fun handleRedo() {
        markSelfMutation()
        if (inputController.redo(currentInputConnection)) {
            syncUndoRedo()
            scheduleSuggestionsRefresh()
        }
    }

    /**
     * 15ms debounced suggestion + calc update on Dispatchers.Default with cancelPrevious Job.
     * Writes strictly to suggestionBarFlow so KeyboardKeysGrid NEVER recomposes!
     */
    private fun scheduleSuggestionsRefresh() {
        suggestionJob?.cancel()
        suggestionJob = serviceScope.launch {
            delay(15L)
            val ic = currentInputConnection ?: return@launch
            val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
            val currentToken = inputController.currentWordBeforeCursor(ic)
            val prevWord = inputController.previousWordBefore(ic, currentToken.length)
            val calcEnabled = currentSettings.inlineCalcEnabled

            val (calc, ranked) = withContext(Dispatchers.Default) {
                val c = if (calcEnabled) InlineEvaluator.evaluateBeforeCursor(before) else null
                val s = if (c == null && suggestionEngine.isLoaded) {
                    suggestionEngine.suggest(currentToken, prevWord, maxResults = 3)
                } else {
                    emptyList()
                }
                c to s
            }
            suggestionBarFlow.value = suggestionBarFlow.value.copy(
                calcResult = calc,
                suggestions = ranked,
            )
        }
    }

    private fun recordTypingStats(word: String, replacedTypo: String?) {
        if (!learningAllowed) return
        val now = System.currentTimeMillis()
        if (sessionBurstStartMs == 0L || now - sessionBurstStartMs > 15_000L) {
            sessionBurstStartMs = now
            sessionBurstWords = 0
        }
        sessionBurstWords++
        val elapsedMin = ((now - sessionBurstStartMs).coerceAtLeast(1_500L)) / 60_000.0
        val wpmSample = if (sessionBurstWords >= 3) (sessionBurstWords / elapsedMin).toInt().coerceIn(5, 220) else 0
        val dayKey = LocalDate.now().toString()
        val charLen = word.length + 1

        serviceScope.launch(Dispatchers.IO) {
            val stats = database.statsDao()
            val existing = stats.getDay(dayKey)
            stats.upsertDay(
                DailyStatEntity(
                    dayKey = dayKey,
                    wordsTyped = (existing?.wordsTyped ?: 0) + 1,
                    charsTyped = (existing?.charsTyped ?: 0) + charLen,
                    wpmSampleSum = (existing?.wpmSampleSum ?: 0) + wpmSample,
                    wpmSampleCount = (existing?.wpmSampleCount ?: 0) + if (wpmSample > 0) 1 else 0,
                ),
            )
            if (replacedTypo != null) {
                val tLow = replacedTypo.lowercase()
                val cLow = word.lowercase()
                val exTypo = stats.getTypo(tLow, cLow)
                stats.upsertTypo(TypoStatEntity(tLow, cLow, (exTypo?.count ?: 0) + 1))
            }
        }
    }

    private fun updateScratchpadText(next: String) {
        gridStateFlow.value = gridStateFlow.value.copy(scratchpadText = next)
        scratchpadSaveJob?.cancel()
        scratchpadSaveJob = serviceScope.launch(Dispatchers.IO) {
            database.scratchpadDao().save(
                ScratchpadEntity(id = 1, content = next, updatedAt = System.currentTimeMillis()),
            )
        }
    }

    private fun markSelfMutation() {
        expectedSelfSelectionUpdates = (expectedSelfSelectionUpdates + 1).coerceAtMost(4)
    }

    private fun syncUndoRedo() {
        val cur = gridStateFlow.value
        val u = inputController.undoRedo.canUndo
        val r = inputController.undoRedo.canRedo
        if (cur.canUndo != u || cur.canRedo != r) {
            gridStateFlow.value = cur.copy(canUndo = u, canRedo = r)
        }
    }

    private fun canLearnForCurrentField(): Boolean {
        return !currentSettings.incognitoEnabled && !AppContextDetector.isPasswordOrSensitive(activeEditorInfo)
    }

    private fun resolveActionLabel(info: EditorInfo?): String {
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: return "↵"
        return when (action) {
            EditorInfo.IME_ACTION_SEND -> "SEND"
            EditorInfo.IME_ACTION_SEARCH -> "SRCH"
            EditorInfo.IME_ACTION_GO -> "GO"
            EditorInfo.IME_ACTION_NEXT -> "NEXT"
            EditorInfo.IME_ACTION_DONE -> "DONE"
            else -> "↵"
        }
    }

    private fun openCompanionApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }
}
