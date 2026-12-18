// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.util.Log;

/**
 * Keeps the person in iOS: Android's screen pinning, which an app may ask for and Android
 * confirms. While it is on, Home, Recents and the notification shade do not answer, so a swipe
 * meant for iOS does not end in Android. The ways out are Android's own unpin gesture, iOS's
 * Power Off and the exit icon on iOS's Home Screen (ExitIcon).
 *
 * It is asked for once each time iDroid comes to the screen: someone who declines, or unpins,
 * is not asked again until they leave and return.
 */
final class IosLock {
    static final String ENABLED = "lock-to-ios";
    static final boolean DEFAULT = true;

    private final Activity activity;
    private boolean due;

    IosLock(Activity activity) {
        this.activity = activity;
    }

    static boolean enabled(Context c) {
        return Device.current(c) == Device.PHONE
                && c.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean(ENABLED, DEFAULT);
    }

    /** iDroid came to the screen. */
    void arrived() {
        due = true;
    }

    /** The window is in front and has the focus: pinning can be asked for now. */
    void focused() {
        if (!due || activity.isFinishing() || activity.isInPictureInPictureMode()
                || activity.isInMultiWindowMode() || !enabled(activity)) return;
        due = false;
        if (locked()) return;
        try {
            activity.startLockTask();
        } catch (RuntimeException e) {  // not in front any more, or a system that refuses
            Log.w("iDroid", "cannot pin the screen", e);
        }
    }

    boolean locked() {
        ActivityManager am = activity.getSystemService(ActivityManager.class);
        return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
    }

    /** Before this app itself leaves iOS: a pinned task cannot be finished, nor another opened. */
    void release() {
        if (!locked()) return;
        try {
            activity.stopLockTask();
        } catch (RuntimeException e) {  // pinned, but not by this task
            Log.w("iDroid", "cannot unpin the screen", e);
        }
    }
}
