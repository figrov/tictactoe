# FEAT-11 S6 — R8/ProGuard rules для release-сборки.
# Персистентность ручная (SharedPreferences), reflection-моделей нет.

# AndroidX / Compose runtime
-dontwarn androidx.compose.**
-dontwarn kotlin.**
-keepclassmembers class ** {
    @com.google.android.compose.ui.Modifier <methods>;
}

# BuildConfig.VERSION_NAME публичен и нужен UI (версия в модалке рейтинга и бейдже карты)
-keep class io.github.figrov.tictactoe.BuildConfig { *; }

# Сохраняем LineNumberTable для читаемых стектрейсов крэшей
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Enum-константы (SoundEvent, Difficulty, LevelType) — используются в when/serialизации ключей
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}