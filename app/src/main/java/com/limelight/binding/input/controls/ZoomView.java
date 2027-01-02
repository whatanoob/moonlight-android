package com.limelight.binding.input.controls;

import org.json.JSONArray;
import org.json.JSONException;

/** A part of the stream that is zoomed in on, independent of the size of the screen. */
public final class ZoomView {
    public final float scale;
    /** What is in the middle of the screen, as a fraction of the stream's width and height. */
    public final float x;
    public final float y;

    public ZoomView(float scale, float x, float y) {
        this.scale = scale;
        this.x = x;
        this.y = y;
    }

    /** @return null if there is no valid view */
    static ZoomView fromJson(JSONArray json) {
        if (json == null || json.length() != 3) {
            return null;
        }
        double scale = json.optDouble(0);
        double x = json.optDouble(1);
        double y = json.optDouble(2);
        return scale >= 1 && x >= 0 && x <= 1 && y >= 0 && y <= 1
                ? new ZoomView((float) scale, (float) x, (float) y) : null;
    }

    JSONArray toJson() throws JSONException {
        return new JSONArray().put(round(scale)).put(round(x)).put(round(y));
    }

    private static double round(float value) {
        return Math.round(value * 100000) / 100000.0;
    }

    /** @return whether both look the same on the screen */
    public boolean isCloseTo(ZoomView other) {
        return Math.abs(scale - other.scale) < 0.01f
                && Math.abs(x - other.x) < 0.005f && Math.abs(y - other.y) < 0.005f;
    }
}
