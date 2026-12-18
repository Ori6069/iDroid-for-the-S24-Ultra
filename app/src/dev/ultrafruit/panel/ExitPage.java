// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import java.nio.charset.StandardCharsets;

/**
 * The page the exit icon on iOS's Home Screen opens (ExitIcon), and what its button asks for.
 * Any app on the phone can connect to a port of 127.0.0.1, so the address has a secret in it,
 * and a request without it is told nothing.
 */
final class ExitPage {
    /** An answer, and whether iOS is to be shut down once it is sent. */
    static final class Answer {
        final byte[] bytes;
        final boolean exit;

        Answer(String status, String html, boolean exit) {
            byte[] body = html.getBytes(StandardCharsets.UTF_8);
            byte[] head = ("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
                    + body.length + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            bytes = java.util.Arrays.copyOf(head, head.length + body.length);
            System.arraycopy(body, 0, bytes, head.length, body.length);
            this.exit = exit;
        }
    }

    private ExitPage() { }

    /** The answer to a request by its first line; `text`: title, explanation, button, farewell. */
    static Answer answer(String request, String secret, String[] text) {
        String[] part = request == null ? new String[0] : request.split(" ");
        if (part.length == 3 && part[0].equals("GET") && part[1].equals("/" + secret))
            return new Answer("200 OK", page(text[0], text[1],
                    "<form method=post action=\"/" + secret + "/exit\"><button>" + escape(text[2]) + "</button></form>"), false);
        if (part.length == 3 && part[0].equals("POST") && part[1].equals("/" + secret + "/exit"))
            return new Answer("200 OK", page(text[0], text[3], ""), true);
        return new Answer("404 Not Found", "", false);
    }

    private static String page(String title, String detail, String action) {
        return "<!doctype html><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1,viewport-fit=cover\">"
                + "<meta name=apple-mobile-web-app-capable content=yes><title>" + escape(title) + "</title><style>"
                + "body{margin:0;min-height:100vh;display:flex;flex-direction:column;justify-content:center;align-items:center;"
                + "background:#101418;color:#fff;font:17px -apple-system,sans-serif;text-align:center}"
                + "h1{font-size:28px;margin:0 24px 12px}p{margin:0 32px 32px;color:#b5bcc4;line-height:1.4}"
                + "button{font:600 18px -apple-system,sans-serif;color:#fff;background:#d93a35;border:0;border-radius:14px;padding:16px 36px}"
                + "</style><h1>" + escape(title) + "</h1><p>" + escape(detail) + "</p>" + action;
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
