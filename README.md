# Monokey

A minimalist, dot-matrix Android keyboard (IME) built with Kotlin, Jetpack Compose, Room, DataStore, `SoundPool`, `VibrationEffect.Composition`, and SymSpellKt.

**100% offline. Zero network permissions. Built for speed and control.**

---

## Features

### Speed & UI
- **Zero-Lift 120Hz Architecture:** Single `ComposeView` inside `InputMethodService` with isolated suggestion state and locked container height across QWERTY, Symbols 1/2, Trackpad, Clipboard, Snippets, Scratchpad, and Macros. Draw-phase animations run via `graphicsLayer` and `drawWithCache`.
- **Gboard-Style Progressive Swipe-Backspace:** 18dp deadzone, configurable per-word step highlighting (`setSelection`), single-step newlines, slide-right to cancel, and commit-on-release with a 4-second `RESTORE` chip.

### Typing & Privacy
- **115k+ Uncensored Offline Dictionary:** Built via `scripts/build_dictionary.py` into binary FDIC v1 (`en_100k_uncensored.fdic`) with QWERTY spatial re-ranking, missed-space splitting, and local Room N-grams. Strictly disabled in password fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, and Incognito mode.
- **High-Capacity Editable Clipboard:** Handles 100k+ char entries smoothly with preview projections, bypasses Android's 1 MB Binder limit via 8,000-char chunked pasting, includes one-tap `CLEAN URL` tracking removal, `EDIT` bottom sheet, and `Ephemeral 60s` auto-expiry for OTPs and unpinned clips.

### Power Tools & Modding
- **Transform Strip & Inline Tools:** Selection-aware transforms (`UPPER`, `lower`, `Title`, `code`, `"quote"`, `(wrap)`, `STRIP SPACES`), tab-stop snippets (`$1`, `$2` with `NEXT ->` chip), latching hardware `CTRL` chords, and an inline math & unit evaluator (`450*1.18=`, `70kg to lbs=`).
- **Navigation & Ergonomics:** 2D dot-matrix Trackpad + Arrow D-Pad, One-Handed mode, and native Inline Autofill.
- **Offline `.mkey` Modding Engine:** Import/export custom layouts, themes, local `.ttf`/`.otf` fonts, `.ogg`/`.wav` sound packs, macros, regex expanders, and full portable backups via Android Storage Access Framework. Includes 5 built-in presets and per-app auto-mod rules.
- **5-Tab Companion App:** `HOME` (onboarding, toggles, offline 7-day dot-matrix typing stats), `VAULT`, `MODS` (with live JSON editor), `TUNING` (geometry, behavior, toolbar slots, swipe bindings), and `STUDIO` (visual mod sandbox).

---

## Privacy Guarantee

- **Zero `INTERNET` permission** (explicitly removed via `tools:node="remove"`).
- **Zero `ACCESS_NETWORK_STATE` permission.**
- **Zero Google Play Services, analytics, or proprietary SDKs.**
- Only `android.permission.VIBRATE` is requested for tactile key haptics.

---

## Install

- **GitHub Releases:** Download `app-release.apk` from Releases and sideload.
- **Obtainium:** Add this repository URL to track release APKs.
- **IzzyOnDroid / F-Droid:** Repository metadata is included under `fastlane/metadata/android/en-US/`.

---

## Build from Source

**Requirements:** JDK 17, Android SDK (`platforms;android-36`, `build-tools;36.0.0`), Python 3.

```bash
# Optional: rebuild the 115k+ uncensored .fdic dictionary
python3 scripts/build_dictionary.py

# Run unit tests
./gradlew testDebugUnitTest

# Build APK
./gradlew assembleDebug
./gradlew assembleRelease
