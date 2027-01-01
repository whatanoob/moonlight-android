package com.limelight.binding.input.virtual_controller.keyboard;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Position, size and visibility of an on-screen button, independent of the screen it is shown on.
 *
 * <p>x and y are the center of the button as a fraction of the screen's width and height. The
 * scales are relative to the button's default size, so a newly added button has a scale of 1.</p>
 */
public final class ButtonLayout {
    private static final String X = "X", Y = "Y", SCALE_X = "SCALE_X", SCALE_Y = "SCALE_Y";

    public final float x;
    public final float y;
    public final float scaleX;
    public final float scaleY;
    public final boolean visible;

    public ButtonLayout(float x, float y, float scaleX, float scaleY, boolean visible) {
        // Much finer than a pixel on any screen, and keeps the saved numbers short
        this.x = Math.round(x * 10000) / 10000f;
        this.y = Math.round(y * 10000) / 10000f;
        this.scaleX = Math.round(scaleX * 1000) / 1000f;
        this.scaleY = Math.round(scaleY * 1000) / 1000f;
        this.visible = visible;
    }

    public static ButtonLayout fromPixels(int left, int top, int width, int height, boolean visible,
                                          int screenWidth, int screenHeight, float defaultSize) {
        return new ButtonLayout(
                (left + width / 2f) / screenWidth,
                (top + height / 2f) / screenHeight,
                width / defaultSize,
                height / defaultSize,
                visible);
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

    public ButtonLayout withPosition(float x, float y) {
        return new ButtonLayout(x, y, scaleX, scaleY, visible);
    }

    public ButtonLayout withScale(float scaleX, float scaleY) {
        return new ButtonLayout(x, y, scaleX, scaleY, visible);
    }

    public ButtonLayout withVisible(boolean visible) {
        return new ButtonLayout(x, y, scaleX, scaleY, visible);
    }

    /** @return null if the button was saved by a version that only stored pixels */
    public static ButtonLayout fromJson(JSONObject json, boolean visible) throws JSONException {
        if (!json.has(X) || !json.has(Y)) {
            return null;
        }
        return new ButtonLayout(
                (float) json.getDouble(X),
                (float) json.getDouble(Y),
                (float) json.optDouble(SCALE_X, 1),
                (float) json.optDouble(SCALE_Y, 1),
                visible);
    }

    public void writeTo(JSONObject json) throws JSONException {
        json.put(X, Math.round(x * 10000) / 10000.0);
        json.put(Y, Math.round(y * 10000) / 10000.0);
        json.put(SCALE_X, Math.round(scaleX * 1000) / 1000.0);
        json.put(SCALE_Y, Math.round(scaleY * 1000) / 1000.0);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ButtonLayout)) {
            return false;
        }
        ButtonLayout other = (ButtonLayout) o;
        return x == other.x && y == other.y && scaleX == other.scaleX && scaleY == other.scaleY
                && visible == other.visible;
    }

    @Override
    public int hashCode() {
        return Float.floatToIntBits(x) * 31 + Float.floatToIntBits(y);
    }

    @Override
    public String toString() {
        return x + "," + y + " " + scaleX + "x" + scaleY + (visible ? "" : " hidden");
    }
}
