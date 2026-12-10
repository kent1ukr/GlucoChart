# Release keep rules. The libraries ship their own (kotlinx.serialization, Retrofit, Room, Tink,
# Navigation 3); Koin's compiler plugin needs no reflection rules.

# Debug and verbose logs carry glucose values and states: drop them from release builds.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}

# WorkManager (pulled in by Glance) uses an old Room that creates WorkDatabase_Impl by reflection.
# Its own rule keeps the class but, in R8 full mode, not the constructor, so the app crashed at
# start in release builds.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# WorkManager 2.7.1 creates its input merger by reflection before every job, including Glance's
# widget sessions. Its rule keeps the class but not the constructor, so in release builds every
# job failed and the widgets stayed on their loading view.
-keep class * extends androidx.work.InputMerger { <init>(); }
