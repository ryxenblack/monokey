package dev.kbd01.ime.engine

import android.text.InputType
import android.view.inputmethod.EditorInfo

enum class AppContextMode {
    DEFAULT,
    TERMINAL_CODE,
    BROWSER_URL,
}

object AppContextDetector {
    private val codePackages = setOf(
        "com.termux",
        "com.termux.nightly",
        "com.foxdebug.acode",
        "com.foxdebug.acodefree",
        "io.spck",
        "com.rhmsoft.code",
        "com.rhmsoft.edit",
        "com.server.auditor.ssh.client",
        "org.connectbot",
        "com.sonelli.juicessh",
        "com.offsec.nethunter",
        "ru.iiec.pydroid3",
    )

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.brave.browser",
        "com.microsoft.emmx",
        "org.bromite.bromite",
        "org.cromite.cromite",
        "com.duckduckgo.mobile.android",
        "com.kiwibrowser.browser",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.vivaldi.browser",
    )

    fun detect(info: EditorInfo?): AppContextMode {
        if (info == null) return AppContextMode.DEFAULT
        val pkg = info.packageName?.lowercase().orEmpty()
        val inputType = info.inputType
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val inputClass = inputType and InputType.TYPE_MASK_CLASS

        if (pkg in codePackages || pkg.startsWith("com.aide.") || pkg.contains("terminal") || pkg.contains("termux")) {
            return AppContextMode.TERMINAL_CODE
        }
        if (inputClass == InputType.TYPE_CLASS_TEXT && variation == InputType.TYPE_TEXT_VARIATION_URI) {
            return AppContextMode.BROWSER_URL
        }
        if (pkg in browserPackages && (info.hintText?.toString()?.contains("url", ignoreCase = true) == true ||
                info.hintText?.toString()?.contains("address", ignoreCase = true) == true ||
                info.hintText?.toString()?.contains("search or type", ignoreCase = true) == true)
        ) {
            return AppContextMode.BROWSER_URL
        }
        return AppContextMode.DEFAULT
    }

    fun isPasswordOrSensitive(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputType = info.inputType
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val isTextPwd = inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            )
        val isNumPwd = inputClass == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        val noPersonalLearning = (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        return isTextPwd || isNumPwd || noPersonalLearning
    }
}
