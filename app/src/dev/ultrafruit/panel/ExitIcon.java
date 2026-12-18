// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * "Exit iOS" on iOS's Home Screen: a web clip, as Safari's Add to Home Screen makes, put into
 * the Data volume before a boot. It opens a page this app serves on 127.0.0.1 (ExitPage), whose
 * button shuts iOS and its services down and closes iDroid, which leaves Android.
 */
final class ExitIcon {
    private static final String TAG = "iDroid";
    private static final String PREFS = "exit-icon", PORT = "port", SECRET = "secret";
    private static final String CLIP = "private/var/mobile/Library/WebClips/1D401DE0-0E81-4C05-9A11-1D401D0E0001.webclip";
    private static final int ICON = 180;
    private static ServerSocket server;

    private ExitIcon() { }

    /** Serves the page, for as long as the app's process lives; before install, which names its port. */
    static synchronized void serve(Context c) {
        if (server != null) return;
        Context app = c.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            InetAddress self = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
            ServerSocket s;
            try {  // the port of the icon a running iOS already has
                s = new ServerSocket(prefs.getInt(PORT, 0), 4, self);
            } catch (IOException taken) {
                s = new ServerSocket(0, 4, self);
            }
            String secret = prefs.getString(SECRET, null);
            if (secret == null) {
                byte[] b = new byte[16];
                new java.security.SecureRandom().nextBytes(b);
                secret = String.format("%032x", new java.math.BigInteger(1, b));
            }
            prefs.edit().putInt(PORT, s.getLocalPort()).putString(SECRET, secret).commit();
            server = s;
            final ServerSocket listening = s;
            final String path = secret;
            Thread t = new Thread(() -> run(app, listening, path), "exit-icon");
            t.setDaemon(true);
            t.start();
        } catch (IOException e) {
            Log.w(TAG, "no page for the exit icon", e);
        }
    }

    private static void run(Context c, ServerSocket listening, String secret) {
        while (true) {
            try (Socket s = listening.accept()) {
                s.setSoTimeout(2000);
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII), 2048);
                ExitPage.Answer answer = ExitPage.answer(line(in), secret, new String[]{
                        c.getString(R.string.exit_ios), c.getString(R.string.exit_ios_detail),
                        c.getString(R.string.exit_ios_action),
                        c.getString(busy() ? R.string.exit_ios_busy : R.string.exit_ios_bye)});
                OutputStream out = s.getOutputStream();
                out.write(answer.bytes);
                out.flush();
                if (answer.exit) exit(c);
            } catch (IOException e) {
                if (listening.isClosed()) return;
                Log.i(TAG, "exit icon: " + e.getMessage());
            }
        }
    }

    /** The request's first line, not more than an address of this page's takes. */
    private static String line(BufferedReader in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int ch; b.length() < 256 && (ch = in.read()) >= 0 && ch != '\r' && ch != '\n'; ) b.append((char) ch);
        return b.toString();
    }

    /** A firmware or an app is being installed: stopping now would leave it half done. */
    private static boolean busy() {
        return DownloadService.running() || Installer.busy();
    }

    /** iOS and its services end, and iDroid's window closes: what was under it is Android. */
    static void exit(Context c) {
        if (busy()) {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> android.widget.Toast.makeText(
                    c, R.string.exit_ios_busy, android.widget.Toast.LENGTH_LONG).show());
            return;
        }
        LocationLink.stop(c);
        Kernel.shutdownAll();
        MainActivity.closeTask();
    }

    /** Puts the icon into the root, with the page's address as it is now. Before iOS boots. */
    static void install(Context c, File root) {
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String secret = prefs.getString(SECRET, null);
        int port = prefs.getInt(PORT, 0);
        File mobile = new File(root, "private/var/mobile/Library");
        if (secret == null || port == 0 || !mobile.isDirectory()) return;
        File clip = new File(root, CLIP);
        try {
            if (!clip.isDirectory() && !clip.mkdirs()) throw new IOException("no " + clip);
            File icon = new File(clip, "icon.png");
            if (!icon.exists()) {
                File fresh = new File(clip, "icon.png.new");
                try (FileOutputStream out = new FileOutputStream(fresh)) {
                    if (!picture().compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("no icon");
                }
                if (!fresh.renameTo(icon)) throw new IOException("cannot put " + icon + " in place");
            }
            String plist = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                    + "<plist version=\"1.0\">\n<dict>\n"
                    + "\t<key>Title</key>\n\t<string>" + ExitPage.escape(c.getString(R.string.exit_ios)) + "</string>\n"
                    + "\t<key>URL</key>\n\t<string>http://127.0.0.1:" + port + "/" + secret + "</string>\n"
                    + "\t<key>FullScreen</key>\n\t<true/>\n"
                    + "\t<key>Precomposed</key>\n\t<true/>\n"
                    + "</dict>\n</plist>\n";
            File info = new File(clip, "Info.plist"), fresh = new File(clip, "Info.plist.new");
            try (FileOutputStream out = new FileOutputStream(fresh)) {
                out.write(plist.getBytes(StandardCharsets.UTF_8));
            }
            if (!fresh.renameTo(info)) throw new IOException("cannot put " + info + " in place");
        } catch (IOException e) {
            Log.w(TAG, "no exit icon", e);
        }
    }

    /** A power sign on red. */
    private static Bitmap picture() {
        Bitmap b = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        canvas.drawColor(0xffd93a35);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(14);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xffffffff);
        canvas.drawArc(45, 48, 135, 138, -60, 300, false, p);
        canvas.drawLine(90, 38, 90, 88, p);
        return b;
    }
}
