package androidx.test.runner.intent;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public interface IntentStubber { android.app.Instrumentation.ActivityResult getActivityResultForIntent(android.content.Intent i); }
