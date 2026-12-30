# Contributing to Monokey

Thanks for contributing! Please keep these project rules intact:

1. **Zero network permissions:** Never add `INTERNET`, `ACCESS_NETWORK_STATE`, analytics, or proprietary Play Services dependencies.
2. **Offline-first copy:** Keep UI strings plain and utilitarian (no AI buzzwords).
3. **120Hz discipline:** Keep keycap animations in `graphicsLayer` / `drawWithCache` and avoid dynamic height changes across keyboard layers.
4. **Tests required:** Run `./gradlew testDebugUnitTest assembleRelease` before opening a pull request.

## Rebuilding the `.fdic` Dictionary
Monokey compiles its 115,000+ word uncensored English frequency dictionary into `app/src/main/assets/en_100k_uncensored.fdic` using a stdlib-only Python script:

```bash
python3 scripts/build_dictionary.py
```

Cached source lists are stored in `scripts/.cache/` (gitignored).
The script verifies the FDIC v1 magic word (`0x0F0D010C`), version byte (`0x01`), total entry count (> 100,000), and calibrated contraction/explicit-word frequencies. Run `FdicRoundTripTest` and `SuggestionEngineTest` afterward via `./gradlew testDebugUnitTest`.
