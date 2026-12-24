package androidx.test.espresso;

/** Bucata minimă din androidx.test de care are nevoie Robolectric la pornire. */
public interface IdlingResource {
    interface ResourceCallback { void onTransitionToIdle(); }
    String getName();
    boolean isIdleNow();
    void registerIdleTransitionCallback(ResourceCallback c);
}
