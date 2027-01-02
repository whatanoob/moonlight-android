package com.limelight.binding.input.controls;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import java.util.List;

/** Shows one of the on-screen controls, and turns touches on it into input. */
@SuppressLint("ViewConstructor")
final class ControlView extends View {
    private static final int HOLD_TIME = 300;
    private static final int DOUBLE_TAP_TIME = 350;
    private static final int TAP_TIME = 200;
    private static final int TAP_LENGTH = 60;
    private static final int DRAG_DELAY = 100;

    private static final int DARK_LABEL = 0xE6202020;
    private static final int MIN_EDITING_ALPHA = 150;

    // A stick, as fractions of its radius
    private static final float THUMB_SIZE = 0.35f;
    private static final float STICK_RANGE = 1 - THUMB_SIZE;
    // How far it has to be moved, unless it is touched for a while to make a small movement
    private static final float STICK_DEAD_ZONE = 0.2f;
    private static final int STICK_DEAD_ZONE_TIME = 150;
    private static final float KEY_DEAD_ZONE = 0.3f;
    // A direction covers 135 degrees, so that two of them are pressed in between: this is sin(22.5°)
    private static final float DIRECTION_LIMIT = 0.38f;
    // Swiping across a touchpad moves the mouse by this many pixels
    private static final float TOUCHPAD_WIDTH = 1280;
    private static final float TOUCHPAD_HEIGHT = 720;
    private static final int TOUCHPAD_STICK_TIMEOUT = 60;

    private final OnScreenControls controls;
    private final ControlInput input;
    private Control control;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF bounds = new RectF();

    private boolean touched;
    // Pressed by a tap or a long press, and not by a finger that is still there
    private boolean locked;
    private boolean unlocking;
    // The button that the finger on this one comes from, if it didn't touch this one first
    private ControlView slidFrom;
    private boolean zoomShown;
    private boolean zoomTapPending;

    private float startX;
    private float startY;
    private float lastX;
    private float lastY;
    private long startTime;
    private long lastMoveTime;
    private boolean doubleTap;
    private boolean moved;
    private boolean dragging;
    private float stickX;
    private float stickY;
    private final boolean[] directions = new boolean[4];

    private final Runnable holdRunnable = this::onHeld;
    private final Runnable endTap;
    private final Runnable restStick;

    ControlView(Context context, OnScreenControls controls, Control control) {
        super(context);
        this.controls = controls;
        this.input = controls.getInput();
        endTap = () -> input.release(getSource(Control.TAP), this.control.getBindings(Control.TAP));
        restStick = () -> moveRightStick(0, 0);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setControl(control);
    }

    Control getControl() {
        return control;
    }

    void setControl(Control control) {
        if (this.control != null) {
            cancelTouch();
        }
        this.control = control;
        setContentDescription(control.getName(getContext()));
        invalidate();
    }

    /** @return the size in pixels that is a scale of 1 for this control */
    float getDefaultSize() {
        return controls.getDefaultButtonSize() * control.type.sizeFactor;
    }

    /** Places the control on the screen. Needed again whenever the size of the screen changes. */
    void updatePosition() {
        Placement placement = control.placement;
        float defaultSize = getDefaultSize();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) getLayoutParams();
        params.width = placement.getWidth(defaultSize);
        params.height = placement.getHeight(defaultSize);
        params.leftMargin = placement.getLeft(controls.getScreenWidth(), defaultSize);
        params.topMargin = placement.getTop(controls.getScreenHeight(), defaultSize);
        requestLayout();
    }

    void setZoomShown(boolean shown) {
        zoomShown = shown;
        invalidate();
    }

    // ---- Input

    private Object getSource(int slot) {
        // IDs stay the same when the control is replaced while it is held
        return control.id + ":" + slot;
    }

    private void press(int slot) {
        input.press(getSource(slot), control.getBindings(slot));
    }

    private void release(int slot) {
        input.release(getSource(slot), control.getBindings(slot));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelTouch();
    }

    /** Releases everything that this control holds. */
    void cancelTouch() {
        removeCallbacks(holdRunnable);
        removeCallbacks(restStick);
        touched = locked = unlocking = dragging = doubleTap = zoomTapPending = false;
        slidFrom = null;
        stickX = stickY = 0;
        for (int i = 0; i < directions.length; i++) {
            directions[i] = false;
        }
        for (int slot = 0; slot < Control.getSlotCount(control.type); slot++) {
            release(slot);
        }
        if (control.type == Control.Type.TOUCHPAD && control.movesStick) {
            moveRightStick(0, 0);
        }
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Only the first finger on a control counts
        if (event.getActionIndex() != 0) {
            return true;
        }
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (control.type == Control.Type.STICK && !control.floating && !isInCircle(x, y)) {
                // The stream can use what is next to the circle
                return false;
            }
            startX = lastX = x;
            startY = lastY = y;
            doubleTap = !doubleTap && event.getEventTime() - startTime < DOUBLE_TAP_TIME;
            startTime = lastMoveTime = event.getEventTime();
            moved = false;
            touched = true;
        } else if (!touched) {
            return true;
        }
        if (Math.hypot(x - startX, y - startY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
            moved = true;
        }
        boolean ends = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (ends) {
            touched = false;
        }
        switch (control.type) {
            case BUTTON:
                onButtonTouch(action == MotionEvent.ACTION_DOWN, ends, getX() + x, getY() + y);
                break;
            case DPAD:
                onDpadTouch(ends, x, y);
                break;
            case STICK:
                onStickTouch(action == MotionEvent.ACTION_DOWN, ends, x, y, event.getEventTime());
                break;
            case TOUCHPAD:
                onTouchpadTouch(action, x, y, event.getEventTime());
                break;
        }
        lastX = x;
        lastY = y;
        invalidate();
        return true;
    }

    private void onButtonTouch(boolean starts, boolean ends, float screenX, float screenY) {
        if (control.isZoomKey()) {
            onZoomKeyTouch(starts, ends);
            return;
        }
        if (starts) {
            slidFrom = null;
            unlocking = locked;
            if (!locked) {
                press(Control.PRESS);
                controls.vibrate(true);
                if (control.mode == Control.Mode.LOCK) {
                    postDelayed(holdRunnable, HOLD_TIME);
                }
                locked = control.mode == Control.Mode.TOGGLE;
            }
        } else if (ends) {
            removeCallbacks(holdRunnable);
            if (!locked || unlocking) {
                locked = unlocking = false;
                release(Control.PRESS);
                controls.vibrate(false);
            }
        }
        if (canSlide()) {
            controls.slide(this, ends ? Float.NaN : screenX, screenY);
        }
    }

    private void onHeld() {
        if (control.isZoomKey()) {
            zoomTapPending = false;
            controls.onZoomKeyHeld(control.id);
        } else {
            locked = true;
        }
        controls.vibrate(true);
        invalidate();
    }

    /** A zoom key shows its view when it is tapped. Holding it chooses a new one. */
    private void onZoomKeyTouch(boolean starts, boolean ends) {
        if (starts) {
            zoomTapPending = true;
            postDelayed(holdRunnable, HOLD_TIME);
            controls.vibrate(true);
        } else if (ends) {
            removeCallbacks(holdRunnable);
            controls.vibrate(false);
            if (zoomTapPending) {
                zoomTapPending = false;
                controls.onZoomKeyTapped(control.id);
            }
        }
    }

    private boolean canSlide() {
        return control.type == Control.Type.BUTTON && control.mode == Control.Mode.HOLD && !control.isZoomKey();
    }

    /** Presses this button while a finger that touched another one first is on it. */
    void onSlide(ControlView from, float screenX, float screenY) {
        if (!canSlide() || touched) {
            return;
        }
        boolean inside = screenX > getX() && screenX < getX() + getWidth()
                && screenY > getY() && screenY < getY() + getHeight();
        if (inside && slidFrom == null) {
            slidFrom = from;
            press(Control.PRESS);
            controls.vibrate(true);
            invalidate();
        } else if (!inside && slidFrom == from) {
            slidFrom = null;
            release(Control.PRESS);
            controls.vibrate(false);
            invalidate();
        }
    }

    private void onDpadTouch(boolean ends, float x, float y) {
        boolean[] pressed = {
                !ends && y < getHeight() / 3f,
                !ends && x > getWidth() * 2 / 3f,
                !ends && y > getHeight() * 2 / 3f,
                !ends && x < getWidth() / 3f
        };
        boolean changed = false;
        for (int slot = 0; slot < pressed.length; slot++) {
            if (pressed[slot] != directions[slot]) {
                directions[slot] = pressed[slot];
                changed = true;
                for (Binding binding : control.getBindings(slot)) {
                    float value = binding.group == Binding.Group.MOUSE_MOVE ? control.speed / 100f : 1;
                    input.set(getSource(slot), binding, pressed[slot] ? value : 0);
                }
            }
        }
        if (changed) {
            input.flush();
            controls.vibrate(!ends);
        }
    }

    private float getRadius() {
        float size = Math.min(getWidth(), getHeight());
        if (control.floating) {
            // The area that can be touched is often much bigger than the stick
            size = Math.min(size, getDefaultSize());
        }
        return size / 2 - getOutlineWidth();
    }

    private boolean isInCircle(float x, float y) {
        return Math.hypot(x - getWidth() / 2f, y - getHeight() / 2f) <= Math.min(getWidth(), getHeight()) / 2f;
    }

    private void onStickTouch(boolean starts, boolean ends, float x, float y, long time) {
        if (starts && doubleTap && !control.getBindings(Control.DOUBLE_TAP).isEmpty()) {
            press(Control.DOUBLE_TAP);
            controls.vibrate(true);
        }
        float range = getRadius() * STICK_RANGE;
        float dx = ends ? 0 : (x - (control.floating ? startX : getWidth() / 2f)) / range;
        float dy = ends ? 0 : (y - (control.floating ? startY : getHeight() / 2f)) / range;
        float length = (float) Math.hypot(dx, dy);
        if (length > 1) {
            dx /= length;
            dy /= length;
            length = 1;
        }
        stickX = dx;
        stickY = dy;

        // Once it was moved, the whole range can be used
        dragging = !ends && (dragging || length > STICK_DEAD_ZONE || time - startTime > STICK_DEAD_ZONE_TIME);
        if (dragging || ends) {
            tilt(Control.UP, -dy, length);
            tilt(Control.RIGHT, dx, length);
            tilt(Control.DOWN, dy, length);
            tilt(Control.LEFT, -dx, length);
            input.flush();
        }
        if (ends) {
            release(Control.DOUBLE_TAP);
        }
    }

    private void tilt(int slot, float value, float length) {
        List<Binding> bindings = control.getBindings(slot);
        boolean pressed = length > KEY_DEAD_ZONE && value > length * DIRECTION_LIMIT;
        for (Binding binding : bindings) {
            float amount = !binding.isAnalog() ? (pressed ? 1 : 0)
                    : binding.group == Binding.Group.MOUSE_MOVE ? value * control.speed / 100
                    : value;
            input.set(getSource(slot), binding, Math.max(0, amount));
        }
    }

    private void onTouchpadTouch(int action, float x, float y, long time) {
        if (action == MotionEvent.ACTION_DOWN) {
            return;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (!dragging && (moved || time - startTime > DRAG_DELAY)) {
                dragging = true;
                press(Control.TOUCH);
            }
            float dx = (x - lastX) / getWidth();
            float dy = (y - lastY) / getHeight();
            if (control.movesStick) {
                // The faster the finger, the further the stick
                float seconds = Math.max(1, time - lastMoveTime) / 1000f;
                float factor = control.speed / 100f / 1.5f / seconds;
                moveRightStick((stickX + dx * factor) / 2, (stickY + dy * factor) / 2);
                removeCallbacks(restStick);
                postDelayed(restStick, TOUCHPAD_STICK_TIMEOUT);
            } else {
                float factor = control.speed / 100f;
                input.moveMouse(dx * TOUCHPAD_WIDTH * factor * controls.getTouchpadSpeedX(),
                        dy * TOUCHPAD_HEIGHT * factor * controls.getTouchpadSpeedY());
            }
            lastMoveTime = time;
            return;
        }

        if (dragging) {
            dragging = false;
            release(Control.TOUCH);
        } else if (action == MotionEvent.ACTION_UP && !moved && time - startTime <= TAP_TIME) {
            press(Control.TAP);
            controls.vibrate(true);
            postDelayed(endTap, TAP_LENGTH);
        }
        if (control.movesStick) {
            removeCallbacks(restStick);
            moveRightStick(0, 0);
        }
    }

    private void moveRightStick(float x, float y) {
        stickX = Math.max(-1, Math.min(1, x));
        stickY = Math.max(-1, Math.min(1, y));
        String source = getSource(Control.TOUCH) + ":stick";
        input.set(source, Binding.RIGHT_STICK_RIGHT, Math.max(0, stickX));
        input.set(source, Binding.RIGHT_STICK_LEFT, Math.max(0, -stickX));
        input.set(source, Binding.RIGHT_STICK_DOWN, Math.max(0, stickY));
        input.set(source, Binding.RIGHT_STICK_UP, Math.max(0, -stickY));
        input.flush();
    }

    // ---- Drawing

    private float getOutlineWidth() {
        DisplayMetrics screen = getResources().getDisplayMetrics();
        return Math.min(screen.widthPixels, screen.heightPixels) * 0.004f * control.outline;
    }

    private int getAlphaValue() {
        int percent = control.opacity == Control.DEFAULT_OPACITY ? controls.getDefaultOpacity() : control.opacity;
        int alpha = percent * 255 / 100;
        // Controls can be set to be almost invisible, which would make them hard to edit
        return controls.isEditing() ? Math.max(MIN_EDITING_ALPHA, alpha) : alpha;
    }

    private boolean isShownPressed() {
        return touched || locked || slidFrom != null || zoomShown;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = Math.max(1, getOutlineWidth());
        bounds.set(inset, inset, getWidth() - inset, getHeight() - inset);
        switch (control.type) {
            case BUTTON:
                drawButton(canvas);
                break;
            case DPAD:
                drawDpad(canvas);
                break;
            case STICK:
                drawStick(canvas);
                break;
            case TOUCHPAD:
                drawTouchpad(canvas);
                break;
        }
    }

    private void setFill(int rgb, int alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ColorUtils.setAlphaComponent(rgb, alpha));
    }

    private void setOutline(int rgb, int alpha) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(getOutlineWidth());
        paint.setColor(ColorUtils.setAlphaComponent(rgb, alpha));
    }

    /** Fills and outlines the current path. */
    private void drawPath(Canvas canvas, boolean pressed) {
        int alpha = getAlphaValue();
        if (pressed) {
            setFill(control.pressedColor, alpha);
            canvas.drawPath(path, paint);
        } else if (control.fillColor != Control.NO_FILL) {
            setFill(control.fillColor, alpha * control.fillOpacity / 100);
            canvas.drawPath(path, paint);
        }
        if (control.outline > 0) {
            setOutline(pressed ? control.pressedColor : control.color, alpha);
            canvas.drawPath(path, paint);
        }
    }

    private void drawButton(Canvas canvas) {
        boolean pressed = isShownPressed();
        addShape(path, control.shape, bounds);
        drawPath(canvas, pressed);
        drawFace(canvas, pressed, 1);
    }

    static void addShape(Path path, Control.Shape shape, RectF bounds) {
        path.reset();
        float shortSide = Math.min(bounds.width(), bounds.height());
        switch (shape) {
            case ROUND:
                path.addOval(bounds, Path.Direction.CW);
                break;
            case PILL:
                path.addRoundRect(bounds, shortSide / 2, shortSide / 2, Path.Direction.CW);
                break;
            case SOFT:
                path.addRoundRect(bounds, shortSide * 0.22f, shortSide * 0.22f, Path.Direction.CW);
                break;
            case SQUARE:
                path.addRect(bounds, Path.Direction.CW);
                break;
        }
    }

    private void drawFace(Canvas canvas, boolean pressed, float scale) {
        int alpha = getAlphaValue();
        int color = ColorUtils.setAlphaComponent(control.color, alpha);
        if (pressed && alpha >= 128) {
            // Keep the label readable on top of the filled button
            color = ColorUtils.calculateLuminance(control.pressedColor | 0xFF000000) > 0.35 ? DARK_LABEL : Color.WHITE;
        }
        int icon = ControlIcons.get(control.getFaceIcon());
        if (icon != 0) {
            Drawable drawable = ContextCompat.getDrawable(getContext(), icon).mutate();
            int half = Math.round(Math.min(getWidth(), getHeight()) * 0.28f * scale);
            drawable.setBounds(getWidth() / 2 - half, getHeight() / 2 - half, getWidth() / 2 + half, getHeight() / 2 + half);
            drawable.setTint(color);
            drawable.draw(canvas);
            return;
        }
        String text = control.getFace(getContext());
        if (text.isEmpty()) {
            return;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextAlign(Paint.Align.CENTER);
        float size = Math.min(getHeight() * 0.5f, getWidth() * 0.32f) * scale;
        paint.setTextSize(size);
        float available = getWidth() * (control.shape == Control.Shape.ROUND ? 0.78f : 0.84f);
        float width = paint.measureText(text);
        if (width > available) {
            paint.setTextSize(size * available / width);
        }
        canvas.drawText(text, getWidth() / 2f, getHeight() / 2f - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private void drawDpad(Canvas canvas) {
        float left = bounds.left;
        float top = bounds.top;
        float right = bounds.right;
        float bottom = bounds.bottom;
        float x1 = left + bounds.width() / 3;
        float x2 = right - bounds.width() / 3;
        float y1 = top + bounds.height() / 3;
        float y2 = bottom - bounds.height() / 3;
        float[][] cross = {{x1, top}, {x2, top}, {x2, y1}, {right, y1}, {right, y2}, {x2, y2},
                {x2, bottom}, {x1, bottom}, {x1, y2}, {left, y2}, {left, y1}, {x1, y1}};
        path.reset();
        path.moveTo(cross[0][0], cross[0][1]);
        for (int i = 1; i < cross.length; i++) {
            path.lineTo(cross[i][0], cross[i][1]);
        }
        path.close();
        paint.setStrokeJoin(Paint.Join.ROUND);
        drawPath(canvas, false);

        int alpha = getAlphaValue();
        RectF[] arms = {new RectF(x1, top, x2, y1), new RectF(x2, y1, right, y2),
                new RectF(x1, y2, x2, bottom), new RectF(left, y1, x1, y2)};
        for (int i = 0; i < arms.length; i++) {
            if (directions[i]) {
                setFill(control.pressedColor, alpha);
                canvas.drawRect(arms[i], paint);
            }
            setFill(directions[i] && alpha >= 128 ? DARK_LABEL & 0xFFFFFF : control.color, alpha);
            float size = Math.min(arms[i].width(), arms[i].height()) * 0.2f;
            canvas.save();
            canvas.translate(arms[i].centerX(), arms[i].centerY());
            canvas.rotate(90 * i);
            path.reset();
            path.moveTo(0, -size);
            path.lineTo(size, size * 0.7f);
            path.lineTo(-size, size * 0.7f);
            path.close();
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    private void drawStick(Canvas canvas) {
        float radius = getRadius();
        float centerX = control.floating && touched ? startX : getWidth() / 2f;
        float centerY = control.floating && touched ? startY : getHeight() / 2f;
        int alpha = getAlphaValue();
        if (control.floating && controls.isEditing()) {
            // Everything in this area can be touched
            setOutline(control.color, alpha / 2);
            canvas.drawRect(bounds, paint);
        }

        path.reset();
        path.addCircle(centerX, centerY, radius, Path.Direction.CW);
        if (doubleTap && touched) {
            setFill(control.pressedColor, alpha / 4);
            canvas.drawPath(path, paint);
        }
        drawPath(canvas, false);

        float range = radius * STICK_RANGE;
        float x = centerX + stickX * range;
        float y = centerY + stickY * range;
        setFill(touched ? control.pressedColor : control.color, touched ? alpha : alpha / 3);
        canvas.drawCircle(x, y, radius * THUMB_SIZE, paint);
        setOutline(touched ? control.pressedColor : control.color, alpha);
        canvas.drawCircle(x, y, radius * THUMB_SIZE, paint);
        if (!touched) {
            drawFace(canvas, false, 0.4f);
        }
    }

    private void drawTouchpad(Canvas canvas) {
        addShape(path, control.shape == Control.Shape.ROUND ? Control.Shape.SOFT : control.shape, bounds);
        if (touched) {
            setFill(control.pressedColor, getAlphaValue() / 6);
            canvas.drawPath(path, paint);
        }
        drawPath(canvas, false);
        drawFace(canvas, false, 0.4f);
    }
}
