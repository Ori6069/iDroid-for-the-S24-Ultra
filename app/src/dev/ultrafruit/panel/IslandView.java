// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ultrafruit.panel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * The black pill at the top of an iPhone with a Dynamic Island, over this device's own camera
 * hole. The app draws it: the firmware iDroid runs is a notched iPhone's, and leaves the middle
 * of its status bar empty. It takes no touches, and shows with the phone held upright only, as
 * that is where the camera is.
 */
final class IslandView extends View {
    static final String SHOWN = "island";
    static final boolean SHOWN_DEFAULT = true;
    // Of the screen's width: an iPhone's 125 by 37 of 393 points, level with the clock the status bar
    // of the iPhone 11's screen has, which is higher than a phone's with an island.
    private static final float WIDTH = 125f / 393, HEIGHT = 37f / 393, TOP = 5.3f / 393;
    private final Paint black = new Paint(Paint.ANTI_ALIAS_FLAG);

    IslandView(Context c) {
        super(c);
        black.setColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    static boolean shown(Context c) {
        return c.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean(SHOWN, SHOWN_DEFAULT);
    }

    /** Where the pill is on a screen this wide and tall: left, top, right, bottom; null: none. */
    static float[] pill(int width, int height) {
        if (width <= 0 || height <= width) return null;
        float w = width * WIDTH, left = (width - w) / 2, top = width * TOP;
        return new float[]{left, top, left + w, top + width * HEIGHT};
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // As tall as the pill needs, so the rest of the screen stays the panel's alone.
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int width = MeasureSpec.getSize(widthSpec), height = Math.max(MeasureSpec.getSize(heightSpec), m.heightPixels);
        float[] p = pill(width, height);
        setMeasuredDimension(width, p == null ? 0 : (int) Math.ceil(p[3]) + 1);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float[] p = pill(getWidth(), Integer.MAX_VALUE);
        if (p == null) return;
        float r = (p[3] - p[1]) / 2;
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], r, r, black);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        return false;
    }
}
