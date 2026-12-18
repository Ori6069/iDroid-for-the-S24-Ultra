// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** The heat limits, the links' retries in a boot and the exit icon's page. */
public final class ComfortTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        check(HeatGuard.limit(0) == 0, "a cool phone has no limit");
        for (int s = 1; s < 6; s++)
            check(HeatGuard.limit(s + 1) <= HeatGuard.limit(s) && HeatGuard.limit(s) >= 15, "hotter is never faster");
        check(HeatGuard.limit(1) == HeatGuard.WARM_HZ, "a warm phone draws at 60");
        for (int s = 0; s <= 2; s++) check(HeatGuard.limit(s, true) == 0, "a touch is never held back on a warm phone");
        for (int s = 3; s <= 6; s++) check(HeatGuard.limit(s, true) >= HeatGuard.limit(s, false)
                && HeatGuard.limit(s, true) > 0, "a hot one still has a limit");
        check(HeatGuard.limit(2, false) == HeatGuard.limit(2), "untouched, as before");
        ByteBuffer r = ByteBuffer.wrap(HeatGuard.record(45)).order(ByteOrder.LITTLE_ENDIAN);
        check(r.remaining() == 8 && r.getInt() == 0x54484449 && r.getInt() == 45, "record");

        LinkRetry retry = new LinkRetry();
        check(retry.delay(0) == LinkRetry.IDLE_MS, "idle at first");
        retry.booting(1000);
        check(retry.delay(1000) == LinkRetry.BOOT_MS, "fast in a boot");
        check(retry.delay(1000 + LinkRetry.WINDOW_MS) == LinkRetry.IDLE_MS, "idle again after it");
        LinkRetry waiting = new LinkRetry();
        Thread t = new Thread(() -> {
            try { waiting.pause(0); } catch (InterruptedException e) { /* ended */ }
        });
        long began = System.nanoTime();
        t.start();
        Thread.sleep(100);
        waiting.booting(0);
        t.join();
        check(System.nanoTime() - began < 800_000_000L, "a boot ends an idle wait");

        String[] text = {"Exit <iOS>", "detail", "go", "bye"};
        ExitPage.Answer page = ExitPage.answer("GET /abc HTTP/1.1", "abc", text);
        String html = new String(page.bytes, StandardCharsets.UTF_8);
        check(!page.exit && html.startsWith("HTTP/1.1 200") && html.contains("Exit &lt;iOS&gt;")
                && html.contains("action=\"/abc/exit\""), "the page");
        check(ExitPage.answer("POST /abc/exit HTTP/1.1", "abc", text).exit, "the button");
        for (String bad : new String[]{null, "", "GET / HTTP/1.1", "GET /abc/exit HTTP/1.1", "POST /abc HTTP/1.1",
                "POST /abd/exit HTTP/1.1", "POST /exit HTTP/1.1"}) {
            ExitPage.Answer no = ExitPage.answer(bad, "abc", text);
            check(!no.exit && new String(no.bytes, StandardCharsets.UTF_8).startsWith("HTTP/1.1 404"), "refused: " + bad);
        }
        check(CpuSet.count("0-7\n") == 8 && CpuSet.count("0-1,5-6") == 4 && CpuSet.count("3") == 1, "CPU lists");
        check(CpuSet.count("") == 0 && CpuSet.count("x") == 0 && CpuSet.count("5-2") == 0, "not CPU lists");
        check(CpuSet.field("Name:\ta\nCpus_allowed:\tff\nCpus_allowed_list:\t0-6\n", "Cpus_allowed_list").equals("0-6"), "field");
        check(CameraPace.choose(new int[][]{{15, 15}, {15, 30}, {24, 30}, {30, 30}, {60, 60}}) == 3, "the steadiest at 30");
        check(CameraPace.choose(new int[][]{{7, 30}, {24, 30}, {15, 30}}) == 1, "the highest low end");
        check(CameraPace.choose(new int[][]{{15, 15}, {60, 60}}) == -1 && CameraPace.choose(new int[0][]) == -1, "none");
        java.io.File apk = java.io.File.createTempFile("key", ".zip");
        String[] keys = new String[4];
        for (int i = 0; i < 4; i++) {
            try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(apk))) {
                String[][] files = {{"classes.dex", "a" + i}, {"lib/arm64-v8a/libikernel.so", "k" + i},
                        {"lib/arm64-v8a/libgpuhost.so", i == 2 ? "other" : "host"},
                        {"assets/gpu/b.bundle/b", i == 3 ? "other" : "bundle"}, {"assets/gpu-mac/b.bundle/b", "m" + i}};
                for (String[] f : files) {
                    z.putNextEntry(new java.util.zip.ZipEntry(f[0]));
                    z.write(f[1].getBytes(StandardCharsets.UTF_8));
                }
            }
            keys[i] = GpuCacheKey.of(apk, "assets/gpu/b.bundle/", "android");
        }
        apk.delete();
        check(keys[0].equals(keys[1]), "an update of the rest keeps the GPU's work");
        check(!keys[0].equals(keys[2]) && !keys[0].equals(keys[3]), "other GPU libraries do not");
        check(keys[0].indexOf('\n') < 0, "one line");
        System.out.println("ComfortTest passed");
    }
}
