package androidx.test.runner.lifecycle;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class ApplicationLifecycleMonitorRegistry {
    private static ApplicationLifecycleMonitor instance;
    public static ApplicationLifecycleMonitor getInstance() { return instance; }
    public static void registerInstance(ApplicationLifecycleMonitor m) { instance = m; }
}
