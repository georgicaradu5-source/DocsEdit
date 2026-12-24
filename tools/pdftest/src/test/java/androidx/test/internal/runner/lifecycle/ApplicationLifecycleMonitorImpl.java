package androidx.test.internal.runner.lifecycle;

import android.app.Application;
import androidx.test.runner.lifecycle.*;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class ApplicationLifecycleMonitorImpl implements ApplicationLifecycleMonitor {
    public void signalLifecycleChange(Application a, ApplicationStage s) {}
}
