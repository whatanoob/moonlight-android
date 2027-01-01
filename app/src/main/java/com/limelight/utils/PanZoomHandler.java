package com.limelight.utils;

import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.limelight.Game;
import com.limelight.LimeLog;
import com.limelight.preferences.PreferenceConfiguration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class PanZoomHandler {
    static private final float MAX_SCALE = 10.0f;

    private final Game game;
    private final View streamView;
    private final PreferenceConfiguration prefConfig;
    private final boolean isTopMode;
    private final ScaleGestureDetector scaleGestureDetector;
    private final GestureDetector gestureDetector;
    private View parent;
    private float scaleFactor = 1.0f;
    private float childX, childY = 0;
    private float parentWidth, parentHeight = 0;
    private float childWidth, childHeight = 0;

    // Views are { scale, x, y }. Each zoom key has its own zoomed view once one has been chosen.
    private final Map<String, float[]> zoomedViews = new HashMap<>();
    private String activeZoomKey; // The key whose view is shown, or null for the normal view
    private float[] normalView = { 1, 0, 0 };

    public PanZoomHandler(Context context, Game game, View streamView, View parent, PreferenceConfiguration prefConfig) {
        this.game = game;
        this.streamView = streamView;
        this.parent = parent;
        this.prefConfig = prefConfig;
        this.isTopMode = prefConfig.alignDisplayTopCenter;
        scaleGestureDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());

        // Everything gets easier with 0,0 as the pivot point
        streamView.setPivotX(0);
        streamView.setPivotY(0);
    }

    public void handleTouchEvent(MotionEvent motionEvent) {
        scaleGestureDetector.onTouchEvent(motionEvent);
        gestureDetector.onTouchEvent(motionEvent);
    }

    private void updateDimensions() {
        childHeight = streamView.getHeight() * scaleFactor;
        childWidth = streamView.getWidth() * scaleFactor;
        parentWidth = parent.getWidth();
        parentHeight = parent.getHeight();
    }

    private void constrainToBounds() {
        updateDimensions();

        if (parentWidth >= childWidth) {
            childX = (parentWidth - childWidth) / 2;
        } else {
            float boundaryX = parentWidth - childWidth;
            childX = Math.max(boundaryX, Math.min(childX, 0));
        }

        if (parentHeight >= childHeight) {
            if (isTopMode) {
                childY = 0;
            } else {
                childY = (parentHeight - childHeight) / 2;
            }
        } else {
            float boundaryY = parentHeight - childHeight;
            childY = Math.max(boundaryY, Math.min(childY, 0));
        }

        streamView.setX(childX);
        streamView.setY(childY);
    }

    public void handleSurfaceChange() {
        if (childWidth == 0 || parent == null) {
            // Retrieve parent, should handle both built-in display and external display
            parent = (View)streamView.getParent();
            return;
        }

        float prevChildWidth = childWidth;
        float prevChildHeight = childHeight;
        float prevParentWidth = parentWidth;
        float prevParentHeight = parentHeight;

        updateDimensions();

        float viewScaleX = childWidth / prevChildWidth;
        float viewScaleY = childHeight / prevChildHeight;

        float dPivotX1 = childX - prevParentWidth / 2;
        float dPivotY1 = childY - prevParentHeight / 2;

        float dPivotX2 = dPivotX1 * viewScaleX;
        float dPivotY2 = dPivotY1 * viewScaleY;

        childX = dPivotX2 + parentWidth / 2;
        childY = dPivotY2 + parentHeight / 2;

        streamView.setX(childX);
        streamView.setY(childY);

        constrainToBounds();
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            float newScaleFactor = scaleFactor * detector.getScaleFactor();
            newScaleFactor = Math.max(1, Math.min(newScaleFactor, MAX_SCALE)); // Apply minimum scale

            // Calculate pivot point
            float focusX = detector.getFocusX();
            float focusY = detector.getFocusY();

            float dPivotX = (childX - focusX) / scaleFactor * newScaleFactor;
            float dPivotY = (childY - focusY) / scaleFactor * newScaleFactor;

            childX = focusX + dPivotX;
            childY = focusY + dPivotY;

            scaleFactor = newScaleFactor;

            streamView.setScaleX(scaleFactor);
            streamView.setScaleY(scaleFactor);

            streamView.setX(childX);
            streamView.setY(childY);

            constrainToBounds();
            return true;
        }

        @Override
        public void onScaleEnd(ScaleGestureDetector detector) {
            game.updatePipAutoEnter();
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
            childX = streamView.getX() - distanceX;
            childY = streamView.getY() - distanceY;

            streamView.setX(childX);
            streamView.setY(childY);

            constrainToBounds();
            return true;
        }
    }

    public void setInitialZoomAndPan(float scale, float offsetX, float offsetY) {
        this.scaleFactor = scale;
        // apply to view
        streamView.setScaleX(scaleFactor);
        streamView.setScaleY(scaleFactor);
        this.childX = offsetX;
        this.childY = offsetY;
        streamView.setX(childX);
        streamView.setY(childY);
    }

    /**
     * Starts choosing a new zoomed view for a zoom key, remembering the normal view to go back to.
     */
    public void beginZoomedView(String key) {
        if (activeZoomKey == null) {
            normalView = getCurrentView();
        } else {
            zoomedViews.put(activeZoomKey, getCurrentView());
        }
        activeZoomKey = key;
    }

    /**
     * Switches to the zoomed view of a zoom key, or back to the normal view if it is already shown.
     * @return false if no zoomed view has been chosen for this key yet
     */
    public boolean toggleView(String key) {
        if (activeZoomKey == null && zoomedViews.get(key) == null && scaleFactor > 1) {
            // Zoomed in without a zoom key: use that as the key's view, so it can zoom back out
            activeZoomKey = key;
        }

        if (key.equals(activeZoomKey)) {
            zoomedViews.put(key, getCurrentView());
            activeZoomKey = null;
            applyView(normalView);
            return true;
        }

        float[] zoomedView = zoomedViews.get(key);
        if (zoomedView == null) {
            return false;
        }
        beginZoomedView(key);
        applyView(zoomedView);
        return true;
    }

    /** @return the zoom key whose view is shown or being chosen, or null in the normal view */
    public String getActiveZoomKey() {
        return activeZoomKey;
    }

    /** @return the zoomed views of all zoom keys as JSON, for restoreZoomedViews() */
    public String saveZoomedViews() {
        if (activeZoomKey != null) {
            zoomedViews.put(activeZoomKey, getCurrentView());
        }

        JSONObject json = new JSONObject();
        try {
            for (Map.Entry<String, float[]> entry : zoomedViews.entrySet()) {
                JSONArray view = new JSONArray();
                for (float value : entry.getValue()) {
                    view.put((double) value);
                }
                json.put(entry.getKey(), view);
            }
        } catch (JSONException e) {
            LimeLog.warning("Unable to save zoomed views: " + e);
        }
        return json.toString();
    }

    public void restoreZoomedViews(String savedViews) {
        try {
            JSONObject json = new JSONObject(savedViews);
            for (Iterator<String> keys = json.keys(); keys.hasNext(); ) {
                String key = keys.next();
                JSONArray values = json.getJSONArray(key);
                float[] view = {
                        (float) values.getDouble(0),
                        (float) values.getDouble(1),
                        (float) values.getDouble(2)
                };
                zoomedViews.put(key, view);
                if (view[0] > 1 && Arrays.equals(view, getCurrentView())) {
                    activeZoomKey = key;
                }
            }
        } catch (JSONException e) {
            LimeLog.warning("Unable to restore zoomed views: " + e);
        }
    }

    private float[] getCurrentView() {
        return new float[] { scaleFactor, childX, childY };
    }

    private void applyView(float[] view) {
        setInitialZoomAndPan(view[0], view[1], view[2]);
        constrainToBounds();
    }

    /**
     * Maps a position inside the stream container to the matching position on the unzoomed stream,
     * by undoing the pan and zoom applied to the stream view (which pivots around 0,0).
     */
    public float[] toStreamCoordinates(float x, float y) {
        return new float[] {
                (x - streamView.getX()) / streamView.getScaleX(),
                (y - streamView.getY()) / streamView.getScaleY()
        };
    }

    public float getScaleFactor() { return scaleFactor; }
    public float getChildX() { return childX; }
    public float getChildY() { return childY; }
}
