# Keep IME service entry point
-keep public class dev.kbd01.ime.KbdInputMethodService { *; }
-keep public class dev.kbd01.ime.clipboard.ClipEditActivity { *; }

# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# SymSpellKt / Okio
-dontwarn okio.**
-keep class com.darkrockstudios.** { *; }
