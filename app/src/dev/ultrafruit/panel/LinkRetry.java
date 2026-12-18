// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

/**
 * How long a link to ikernel waits before it connects again. While no iOS runs there is
 * nothing to connect to, and a try a second is enough. A boot is different: ikernel holds its
 * first guest program back until the battery's and the Wi-Fi's first reports are in
 * (kernel/main.cpp), so for a moment after it starts each link tries many times a second.
 */
final class LinkRetry {
    static final long IDLE_MS = 1000, BOOT_MS = 20, WINDOW_MS = 5000;

    private final Object lock = new Object();
    private long fastUntil = Long.MIN_VALUE;

    /** ikernel was started at `now` (ms of a monotonic clock): a waiting link tries at once. */
    void booting(long now) {
        synchronized (lock) {
            fastUntil = now + WINDOW_MS;
            lock.notifyAll();
        }
    }

    /** The wait before the next try, at `now`. */
    long delay(long now) {
        synchronized (lock) {
            return now < fastUntil ? BOOT_MS : IDLE_MS;
        }
    }

    /** Waits that long, or until a boot starts. */
    void pause(long now) throws InterruptedException {
        synchronized (lock) {
            lock.wait(delay(now));
        }
    }
}
