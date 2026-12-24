package androidx.test.runner.intent;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public final class IntentStubberRegistry {
    public static boolean isLoaded() { return false; }
    public static IntentStubber getInstance() { return null; }
}
