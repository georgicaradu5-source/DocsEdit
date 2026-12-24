package androidx.test.runner.lifecycle;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class ActivityLifecycleMonitorRegistry {
    private static ActivityLifecycleMonitor instance;
    public static ActivityLifecycleMonitor getInstance() { return instance; }
    public static void registerInstance(ActivityLifecycleMonitor m) { instance = m; }
}
