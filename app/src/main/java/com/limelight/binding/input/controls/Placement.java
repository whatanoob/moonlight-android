package com.limelight.binding.input.controls;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Position and size of an on-screen control, independent of the screen it is shown on.
 *
 * <p>x and y are the center of the control as a fraction of the screen's width and height. The
 * scales are relative to the default size of its type, so a newly added control has a scale of 1.</p>
 */
public final class Placement {
    private static final String X = "x", Y = "y", WIDTH = "width", HEIGHT = "height";

    public final float x;
    public final float y;
    public final float scaleX;
    public final float scaleY;

    public Placement(float x, float y, float scaleX, float scaleY) {
        // Much finer than a pixel on any screen, and keeps the saved numbers short
        this.x = Math.round(x * 10000) / 10000f;
        this.y = Math.round(y * 10000) / 10000f;
        this.scaleX = Math.round(scaleX * 1000) / 1000f;
        this.scaleY = Math.round(scaleY * 1000) / 1000f;
    }

    public static Placement fromPixels(int left, int top, int width, int height,
                                       int screenWidth, int screenHeight, float defaultSize) {
        return new Placement(
                (left + width / 2f) / screenWidth,
                (top + height / 2f) / screenHeight,
                width / defaultSize,
                height / defaultSize);
    }

    public int getWidth(float defaultSize) {
        return Math.max(1, Math.round(scaleX * defaultSize));
    }

    public int getHeight(float defaultSize) {
        return Math.max(1, Math.round(scaleY * defaultSize));
    }

    public int getLeft(int screenWidth, float defaultSize) {
        return Math.round(x * screenWidth - getWidth(defaultSize) / 2f);
    }

    public int getTop(int screenHeight, float defaultSize) {
        return Math.round(y * screenHeight - getHeight(defaultSize) / 2f);
    }

    public Placement withPosition(float x, float y) {
        return new Placement(x, y, scaleX, scaleY);
    }

    public Placement withScale(float scaleX, float scaleY) {
        return new Placement(x, y, scaleX, scaleY);
    }

    static Placement fromJson(JSONObject json) throws JSONException {
        return new Placement(
                (float) json.getDouble(X),
                (float) json.getDouble(Y),
                (float) json.optDouble(WIDTH, 1),
                (float) json.optDouble(HEIGHT, 1));
    }

    void writeTo(JSONObject json) throws JSONException {
        json.put(X, Math.round(x * 10000) / 10000.0);
        json.put(Y, Math.round(y * 10000) / 10000.0);
        json.put(WIDTH, Math.round(scaleX * 1000) / 1000.0);
        json.put(HEIGHT, Math.round(scaleY * 1000) / 1000.0);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Placement)) {
            return false;
        }
        Placement other = (Placement) o;
        return x == other.x && y == other.y && scaleX == other.scaleX && scaleY == other.scaleY;
    }

    @Override
    public int hashCode() {
        return Float.floatToIntBits(x) * 31 + Float.floatToIntBits(y);
    }

    @Override
    public String toString() {
        return x + "," + y + " " + scaleX + "x" + scaleY;
    }
}
