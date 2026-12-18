// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The CPUs this process may run on. Android gives an app that is only just opening a few of them,
 * and all once it is in front. The GPU's host reads which are fast ones a single time, as it starts
 * (gpu/host/gpu_perf.hpp), and started too early it pins its frame threads to none for the whole
 * session: on a Galaxy S24 Ultra it saw 4 CPUs of 8, two of them fast.
 */
final class CpuSet {
    static final long WAIT_MS = 1000;
    private static final long STEP_MS = 10;

    private CpuSet() { }

    /** How many CPUs a list like "0-1,5-6" names; 0 for none that can be read. */
    static int count(String list) {
        int n = 0;
        for (String part : list.trim().split(",")) {
            String[] ends = part.trim().split("-");
            try {
                int first = Integer.parseInt(ends[0]), last = ends.length > 1 ? Integer.parseInt(ends[1]) : first;
                if (last < first) return 0;
                n += last - first + 1;
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return n;
    }

    /** The value of a field of /proc/self/status, or "". */
    static String field(String status, String name) {
        for (String line : status.split("\n"))
            if (line.startsWith(name + ":")) return line.substring(name.length() + 1).trim();
        return "";
    }

    /** Waits until this process may use every CPU, or, behind another app, for WAIT_MS. */
    static boolean awaitAll() {
        long end = System.nanoTime() + WAIT_MS * 1_000_000;
        try {
            while (true) {
                int online = count(read("/sys/devices/system/cpu/online"));
                int allowed = count(field(read("/proc/self/status"), "Cpus_allowed_list"));
                if (online == 0 || allowed == 0 || allowed >= online) return true;
                if (System.nanoTime() >= end) return false;
                Thread.sleep(STEP_MS);
            }
        } catch (IOException e) {
            return true;  // not to be known here: as before
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.US_ASCII);
    }
}
