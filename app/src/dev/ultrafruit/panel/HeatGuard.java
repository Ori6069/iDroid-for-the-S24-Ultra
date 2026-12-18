// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * What a warm device asks of iOS. Drawing is most of what heats a phone here, and it costs by
 * the picture: under Android's thermal statuses (PowerManager.THERMAL_STATUS_*) iOS shows
 * fewer of them a second, while it runs and nobody touches it. "Keep cool" in Settings also
 * gives each of them less work: the iPhone 11's screen (PhoneDisplay.LIGHT), with half the pixels.
 * On a Galaxy S24 Ultra at 42 degrees, whose GPU Android then holds at 366 MHz, the full screen
 * scrolled at 25 pictures a second.
 */
final class HeatGuard {
    static final String KEEP_COOL = "keep-cool";
    static final boolean KEEP_COOL_DEFAULT = true;
    static final int WARM_HZ = 60, COOL_SCALE = 2;
    private static final int MAGIC = 0x54484449;  // 'IDHT' (kernel/hostlink.h)

    private HeatGuard() { }

    /** Pictures a second at `status`; 0: no limit. NONE 0, LIGHT 1, MODERATE 2, SEVERE 3 and up. */
    static int limit(int status) {
        if (status >= 3) return 30;
        if (status == 2) return 45;
        return status == 1 ? WARM_HZ : 0;
    }

    /** How long after the last finger has lifted the screen still counts as in use: a fling's length. */
    static final long TOUCH_MS = 3000;

    /**
     * The limit while a finger is on the screen or has just left it. A scroll is short, and a
     * limit on it is felt (a Galaxy S24 Ultra at 42 degrees: 43 pictures a second, each 44 ms
     * late), while what heats a phone is the hours between: so a warm device scrolls at its
     * screen's own rate, and only a hot one (SEVERE), which Android itself slows, does not.
     */
    static int limit(int status, boolean touched) {
        if (!touched) return limit(status);
        if (status >= 4) return 30;
        return status == 3 ? WARM_HZ : 0;
    }

    /** The limit as ikernel reads it from the battery link. */
    static byte[] record(int limit) {
        return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(MAGIC).putInt(limit).array();
    }
}
