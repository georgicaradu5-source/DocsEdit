package androidx.test.internal.runner.lifecycle;

import android.app.Activity;
import androidx.test.runner.lifecycle.*;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class ActivityLifecycleMonitorImpl implements ActivityLifecycleMonitor {
    public Stage getLifecycleStageOf(Activity a) { return Stage.PRE_ON_CREATE; }
    public void signalLifecycleChange(Stage s, Activity a) {}
}
