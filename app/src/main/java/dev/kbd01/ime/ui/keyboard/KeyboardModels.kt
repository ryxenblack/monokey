package dev.kbd01.ime.ui.keyboard

enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK,
}

enum class KeyboardLayer {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2,
}

enum class ActivePanel {
    KEYS,
    CURSOR,
    CLIPBOARD,
    SNIPPETS,
    SCRATCHPAD,
    MACROS,
}
