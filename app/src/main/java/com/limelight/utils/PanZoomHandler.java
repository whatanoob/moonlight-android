package com.limelight.utils;

import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.limelight.Game;
import com.limelight.binding.input.controls.ZoomView;
import com.limelight.preferences.PreferenceConfiguration;

public class PanZoomHandler {
    /** Where the view of each zoom key is saved, once one has been chosen. */
    public interface ZoomedViews {
        /** @return null if there is none */
        ZoomView get(String key);

        void set(String key, ZoomView view);
    }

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

    private final ZoomedViews zoomedViews;
    private String activeZoomKey; // The key whose view is shown, or null for the normal view
    private ZoomView normalView = new ZoomView(1, 0.5f, 0.5f);

    public PanZoomHandler(Context context, Game game, View streamView, View parent, PreferenceConfiguration prefConfig, ZoomedViews zoomedViews) {
        this.game = game;
        this.streamView = streamView;
        this.parent = parent;
        this.prefConfig = prefConfig;
        this.zoomedViews = zoomedViews;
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

    // ---- Zoom keys

    /**
     * Starts choosing a new zoomed view for a zoom key, remembering the normal view to go back to.
     */
    public void beginZoomedView(String key) {
        if (activeZoomKey == null) {
            normalView = getCurrentView();
        } else {
            saveZoomedView();
        }
        activeZoomKey = key;
    }

    /**
     * Starts choosing the view of a zoom key with the one it already has, unless the stream was
     * zoomed in on something else before.
     */
    public void startChoosingView(String key) {
        ZoomView zoomedView = zoomedViews.get(key);
        boolean showsSomethingElse = activeZoomKey == null && isZoomedIn();
        beginZoomedView(key);
        if (zoomedView != null && !showsSomethingElse) {
            showView(zoomedView);
        }
    }

    /** @return false if it is not zoomed in, so that there is no view for the key */
    public boolean finishChoosingView() {
        if (!isZoomedIn()) {
            activeZoomKey = null;
        }
        saveZoomedView();
        return activeZoomKey != null;
    }

    private boolean isZoomedIn() {
        return scaleFactor > 1.01f;
    }

    /** Saves what is shown as the view of the active zoom key, if it isn't already. */
    public void saveZoomedView() {
        if (activeZoomKey == null || !isZoomedIn()) {
            return;
        }
        ZoomView current = getCurrentView();
        ZoomView saved = zoomedViews.get(activeZoomKey);
        if (saved == null || !saved.isCloseTo(current)) {
            zoomedViews.set(activeZoomKey, current);
        }
    }

    /**
     * Switches to the zoomed view of a zoom key, or back to the normal view if it is already shown.
     * @return false if no zoomed view has been chosen for this key yet
     */
    public boolean toggleView(String key) {
        ZoomView zoomedView = zoomedViews.get(key);
        if (activeZoomKey == null && zoomedView == null && scaleFactor > 1) {
            // Zoomed in without a zoom key: use that as the key's view, so it can zoom back out
            activeZoomKey = key;
        }

        if (key.equals(activeZoomKey)) {
            saveZoomedView();
            activeZoomKey = null;
            showView(normalView);
            return true;
        }

        if (zoomedView == null) {
            return false;
        }
        beginZoomedView(key);
        showView(zoomedView);
        return true;
    }

    /** @return the zoom key whose view is shown or being chosen, or null in the normal view */
    public String getActiveZoomKey() {
        return activeZoomKey;
    }

    /** Finds out which zoom key the current view belongs to, after it was restored. */
    public void findActiveZoomKey(Iterable<String> keys) {
        for (String key : keys) {
            ZoomView view = zoomedViews.get(key);
            if (scaleFactor > 1 && view != null && view.isCloseTo(getCurrentView())) {
                activeZoomKey = key;
                return;
            }
        }
    }

    public ZoomView getCurrentView() {
        updateDimensions();
        return new ZoomView(scaleFactor, (parentWidth / 2 - childX) / childWidth, (parentHeight / 2 - childY) / childHeight);
    }

    public void showView(ZoomView view) {
        scaleFactor = view.scale;
        streamView.setScaleX(scaleFactor);
        streamView.setScaleY(scaleFactor);
        updateDimensions();
        childX = parentWidth / 2 - view.x * childWidth;
        childY = parentHeight / 2 - view.y * childHeight;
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
}
