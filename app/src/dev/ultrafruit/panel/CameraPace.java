// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

/** How fast Android's camera gives pictures for the guest's preview, which shows up to 30 a second. */
final class CameraPace {
    static final int MOST = 30;

    private CameraPace() { }

    /**
     * Which of `ranges` (each {lowest, highest} pictures a second) to ask the exposure to keep to,
     * or -1 to leave it to the template. The one that goes down the least: the template's goes to
     * 15 a second in a dim room, where each picture of a Galaxy S24 Ultra is 81 ms old as it
     * comes. A steady rate takes its light from the sensor's gain in place of a long exposure.
     */
    static int choose(int[][] ranges) {
        int best = -1;
        for (int i = 0; i < ranges.length; i++)
            if (ranges[i][1] == MOST && (best < 0 || ranges[i][0] > ranges[best][0])) best = i;
        return best;
    }
}
