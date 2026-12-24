package androidx.test.runner.intent;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class IntentMonitorRegistry {
    private static IntentMonitor instance;
    public static IntentMonitor getInstance() { return instance; }
    public static void registerInstance(IntentMonitor m) { instance = m; }
}
