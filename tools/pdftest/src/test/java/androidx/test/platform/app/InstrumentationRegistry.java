package androidx.test.platform.app;

import android.app.Instrumentation;
import android.os.Bundle;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class InstrumentationRegistry {
    private static Instrumentation instance;
    public static Instrumentation getInstrumentation() { return instance; }
    public static void registerInstance(Instrumentation i, Bundle args) { instance = i; }
}
