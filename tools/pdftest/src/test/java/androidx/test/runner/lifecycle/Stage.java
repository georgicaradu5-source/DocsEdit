package androidx.test.runner.lifecycle;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public enum Stage { PRE_ON_CREATE, CREATED, STARTED, RESUMED, PAUSED, STOPPED, RESTARTED, DESTROYED }
