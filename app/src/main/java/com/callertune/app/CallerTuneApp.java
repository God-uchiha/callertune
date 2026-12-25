package com.callertune.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** Starts the update check when Home opens, adds the bottom navigation, confirms finished updates. */
public class CallerTuneApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Diagnostics.install(this);
        UpdateStore store = new UpdateStore(this);
        int pending = store.pendingTo();
        if (pending != 0 && UpdateInfo.installedCode(this) >= pending) {
            store.setPendingTo(0);
            store.setStatus("");
            store.log("Updated to version " + UpdateInfo.installedName(this) + ".");
        }
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(Activity activity) {
                NavBar.attach(activity);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                if (activity instanceof MainActivity) UpdatePrompt.maybeShow(activity);
            }

            @Override public void onActivityCreated(Activity a, Bundle state) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle out) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }
}