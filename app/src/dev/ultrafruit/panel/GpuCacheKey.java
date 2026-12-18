// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import java.io.File;
import java.io.IOException;
import java.util.Enumeration;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * What the GPU host's kept work (translated shaders, pipelines) depends on in this package: the
 * contents of its graphics libraries and of iOS's Metal bundle. An update that changes only the
 * rest keeps that work; made again, it is what makes every app of iOS open slowly for a while.
 */
final class GpuCacheKey {
    private GpuCacheKey() { }

    /** Whether the package's entry `name` has a part in that work; `bundle` is the Metal bundle's folder. */
    static boolean counts(String name, String bundle) {
        if (name.startsWith(bundle)) return true;
        if (!name.startsWith("lib/") || !name.endsWith(".so")) return false;
        String file = name.substring(name.lastIndexOf('/') + 1);
        // The rest have none: iOS's kernel, the app's own drawing, firmware preparation. One not
        // known here counts, since work kept wrongly is worse than work made again.
        switch (file) {
            case "libikernel.so": case "libidroidpanel.so": case "libidroidrelay.so": case "libfwprep.so":
                return false;
            default:
                return true;
        }
    }

    static String of(File apk, String bundle, String system) throws IOException {
        TreeMap<String, String> parts = new TreeMap<>();
        try (ZipFile zip = new ZipFile(apk)) {
            for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
                ZipEntry entry = e.nextElement();
                if (counts(entry.getName(), bundle))
                    parts.put(entry.getName(), Long.toHexString(entry.getCrc()) + ":" + entry.getSize());
            }
        }
        StringBuilder key = new StringBuilder("2");
        for (java.util.Map.Entry<String, String> p : parts.entrySet())
            key.append('|').append(p.getKey().substring(p.getKey().lastIndexOf('/') + 1)).append('=').append(p.getValue());
        return key.append('|').append(system).toString();
    }
}
