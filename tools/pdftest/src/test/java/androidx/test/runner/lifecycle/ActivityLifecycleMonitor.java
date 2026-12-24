package androidx.test.runner.lifecycle;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public interface ActivityLifecycleMonitor { Stage getLifecycleStageOf(android.app.Activity a); }
