# Release keep rules. The libraries ship their own (kotlinx.serialization, Retrofit, Room, Tink,
# Navigation 3); Koin's compiler plugin needs no reflection rules.

# Debug and verbose logs carry glucose values and states: drop them from release builds.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
