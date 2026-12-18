// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * What the panel shows while iOS is not there yet: Ultra Fruit's picture, a slice of orange,
 * put together. The rind draws itself round, the pith fills in, and the nine segments pop in
 * one after another, clockwise from the top, and there it stays. The app's icon is the finished picture (tools/gen_logo.py, with the same shapes).
 *
 * The picture is a function of the time alone and is drawn in its own units: the slice is 200
 * wide, its middle at the origin, y grows downwards.
 */
final class BootAnimation {
    /** Seconds after which the story has been told; PanelView holds the picture there. */
    static final float INTRO = 2.6f;
    /** The picture's width and how far it reaches above and below the origin. */
    static final float WIDTH = 232, TOP = -116, BOTTOM = 116;

    private static final int RIND = 0xFFFF7A00, PITH = 0xFFFFF1DC, FLESH = 0xFFFFAE1F;
    private static final float R_RIND = 100, R_PITH = 89, R_FLESH = 80, GAP = 6, ROUND = 6;
    private static final int SEGMENTS = 9;

    // The story, in seconds.
    private static final float RIND_IN = 0.1f, RIND_DONE = 0.8f;   // the rind draws itself round
    private static final float PITH_IN = 0.55f, PITH_DONE = 0.95f;  // the pith fills in
    private static final float FIRST = 0.8f, EVERY = 0.13f, POP = 0.35f;  // a segment pops in each EVERY

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] segments = new Path[SEGMENTS];
    private final RectF rind = new RectF(-R_RIND + 5.5f, -R_RIND + 5.5f, R_RIND - 5.5f, R_RIND - 5.5f);

    BootAnimation() {
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        float step = (float) (2 * Math.PI / SEGMENTS);
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (-Math.PI / 2) + i * step, a1 = a0 + step, mid = a0 + step / 2;
            float apex = GAP / (float) Math.sin(step / 2), turn = (float) Math.asin(GAP / R_FLESH);
            Path p = new Path();
            p.moveTo(apex * (float) Math.cos(mid), apex * (float) Math.sin(mid));
            p.lineTo(R_FLESH * (float) Math.cos(a0 + turn), R_FLESH * (float) Math.sin(a0 + turn));
            p.arcTo(new RectF(-R_FLESH, -R_FLESH, R_FLESH, R_FLESH), (float) Math.toDegrees(a0 + turn),
                    (float) Math.toDegrees(step - 2 * turn));
            p.close();
            segments[i] = p;
        }
    }

    /** Draws the picture at `t` seconds, its origin at (cx, cy), `unit` pixels to a unit. */
    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);
        // The rind: a ring drawn round from the top, then filled.
        float drawn = smooth(seg(t, RIND_IN, RIND_DONE));
        if (drawn > 0) {
            stroke.setColor(RIND);
            stroke.setStrokeWidth(11);
            c.drawArc(rind, -90, 360 * drawn, false, stroke);
        }
        // The pith grows out from the middle.
        float pith = cubicOut(seg(t, PITH_IN, PITH_DONE));
        if (pith > 0) {
            fill.setColor(PITH);
            c.drawCircle(0, 0, R_PITH * pith, fill);
        }
        // The segments, each from its point in the middle.
        for (int i = 0; i < SEGMENTS; i++) {
            float start = FIRST + i * EVERY, u = seg(t, start, start + POP);
            if (u <= 0) continue;
            float s = backOut(u);
            c.save();
            c.scale(s, s);
            int alpha = (int) (255 * Math.min(1, u * 3));
            fill.setColor(FLESH);
            fill.setAlpha(alpha);
            c.drawPath(segments[i], fill);
            stroke.setColor(FLESH);
            stroke.setAlpha(alpha);
            stroke.setStrokeWidth(ROUND);
            c.drawPath(segments[i], stroke);
            c.restore();
        }
        c.restore();
    }

    private static float seg(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    private static float smooth(float u) {
        return u * u * (3 - 2 * u);
    }

    private static float cubicOut(float u) {
        float v = 1 - u;
        return 1 - v * v * v;
    }

    private static float backOut(float u) {
        float v = u - 1;
        return 1 + v * v * (2.7f * v + 1.7f);
    }
}
