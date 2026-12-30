# Monokey

Minimalist dot-matrix Android keyboard (IME) built with Kotlin, Jetpack Compose, Room, DataStore, `SoundPool`, `VibrationEffect.Composition`, and SymSpellKt.

Runs 100% offline with zero network permissions.

## Features
- **Zero-Lift 120Hz Architecture:** Single `ComposeView` in `InputMethodService`, isolated suggestion state, locked container height across QWERTY / Symbols 1 / Symbols 2 / Trackpad / Clipboard / Snippets / Scratchpad / Macros, draw-phase animations via `graphicsLayer` and `drawWithCache`.
- **115k+ Uncensored Offline Dictionary:** Built via `scripts/build_dictionary.py` into binary FDIC v1 (`en_100k_uncensored.fdic`) with QWERTY spatial re-ranking, missed-space splitting, and local Room N-grams (strictly disabled in password fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, and Incognito mode).
- **Gboard-Style Progressive Swipe-Backspace:** 18dp deadzone, configurable per-word step highlighting (`setSelection`), single-step newlines, slide-right cancel, commit on release + 4-second `RESTORE` chip.
- **High-Capacity Editable Clipboard:** Preview projections keep scrolling smooth with 100k+ char entries, 8,000-char chunked pasting bypasses the 1 MB Binder limit, `EDIT` launches a translucent bottom sheet using `clipId` only, one-tap `CLEAN URL` strips tracking params, and `Ephemeral 60S` auto-expires OTP codes and unpinned clips.
- **Power Tools:** Selection-aware transform strip (`UPPER`, `lower`, `Title`, `` `code` ``, `"quote"`, `(wrap)`, `STRIP SPACES`), tab-stop snippets (`$1`, `$2` with `NEXT →` chip), latching hardware `CTRL` chords, inline math & unit evaluator (`450*1.18=`, `70kg to lbs=`), 2D dot-matrix Trackpad + Arrow D-Pad, One-Handed mode, native Inline Autofill.
- **Offline `.mkey` Modding Engine:** Import/export custom layouts, themes, local `.ttf`/`.otf` fonts, `.ogg`/`.wav` sound packs, macros, regex expanders, and full portable backups via Android Storage Access Framework. Includes 5 built-in presets and per-app auto-mod rules.
- **5-Tab Companion App:** `HOME` (onboarding, toggles, offline 7-day dot-matrix typing stats), `VAULT`, `MODS` (with live JSON editor), `TUNING` (geometry, behavior, toolbar slots, swipe bindings), and `STUDIO` (visual mod sandbox).

## Privacy Guarantee
- **Zero `INTERNET` permission** (removed via `tools:node="remove"`).
- **Zero `ACCESS_NETWORK_STATE` permission.**
- **Zero Google Play Services, analytics, or proprietary SDKs.**
- Only `android.permission.VIBRATE` is requested for tactile key haptics.

## Install
- **GitHub Releases:** Download `app-release.apk` from Releases and sideload.
- **Obtainium:** Add this repository URL and track release APKs.
- **IzzyOnDroid / F-Droid:** Repository metadata is included under `fastlane/metadata/android/en-US/`.

## Build from Source
Requirements: JDK 17, Android SDK (`platforms;android-36`, `build-tools;36.0.0`), Python 3.

```bash
# Optional: rebuild the 115k+ uncensored .fdic dictionary
python3 scripts/build_dictionary.py

# Run unit tests
./gradlew testDebugUnitTest

# Build APK
./gradlew assembleDebug
./gradlew assembleRelease
```

To sign release builds locally, create `keystore.properties` in the project root (gitignored):
```properties
storeFile=release.keystore
storePassword=YOUR_PASSWORD
keyAlias=monokey
keyPassword=YOUR_PASSWORD
```

## License
GNU General Public License v3.0 — see [LICENSE](LICENSE).  
Bundled fonts (**Doto**, **JetBrains Mono**) are licensed under SIL OFL 1.1 (`app/src/main/assets/licenses/`).
