package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.core.content.ContextCompat;

import com.limelight.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Covers the screen while the layout is edited. Shows which buttons are selected, and lets them be
 * selected, moved and resized by touch.
 */
final class LayoutEditorView extends View {
    private enum Touch {NONE, PRESSED, MOVING, RESIZING, SELECTING}

    private final LayoutEditor editor;
    private final float density;
    private final int touchSlop;
    private final Paint selectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint firstSelectionPaint;
    private final Paint areaPaint = new Paint();
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint();

    private Touch touch = Touch.NONE;
    private int pointerId;
    private float downX;
    private float downY;
    private float touchX;
    private float touchY;
    // The buttons at the place that was touched, starting with the most likely one
    private List<keyBoardVirtualControllerElement> touched = Collections.emptyList();
    // Which corner is used to resize, as 1 for the right and bottom side or -1 for the left and top one
    private int handleSideX;
    private int handleSideY;
    private boolean held;
    private final Runnable holdRunnable = this::onHold;

    LayoutEditorView(Context context, LayoutEditor editor) {
        super(context);
        this.editor = editor;
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        int accent = ContextCompat.getColor(context, R.color.layout_editor_accent);
        selectionPaint.setColor(accent);
        selectionPaint.setStyle(Paint.Style.STROKE);
        selectionPaint.setStrokeWidth(2 * density);
        // The first button is what the other ones are lined up with
        firstSelectionPaint = new Paint(selectionPaint);
        selectionPaint.setPathEffect(new DashPathEffect(new float[]{6 * density, 4 * density}, 0));
        areaPaint.setColor(accent & 0x00FFFFFF | 0x33000000);
        handlePaint.setColor(accent);
        handleBorderPaint.setColor(0xFFFFFFFF);
        guidePaint.setColor(0xFFF472B6);
        guidePaint.setStrokeWidth(density);
    }

    void update() {
        invalidate();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Without this, dragging a button at the edge of the screen can go back instead
            List<Rect> areas = new ArrayList<>();
            for (keyBoardVirtualControllerElement button : editor.getVisibleButtons()) {
                Rect area = new Rect();
                LayoutEditor.getBounds(button).round(area);
                areas.add(area);
            }
            setSystemGestureExclusionRects(areas);
        }
    }

    /** @return whether a button is moved or resized on the screen, and not with the toolbar */
    boolean isDragging() {
        return touch == Touch.MOVING || touch == Touch.RESIZING;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(holdRunnable);
        touch = Touch.NONE;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        List<keyBoardVirtualControllerElement> selected = editor.getSelectedButtons();

        if (touch == Touch.MOVING) {
            drawGuides(canvas, touched.get(0));
        } else if (editor.isChanging() && !selected.isEmpty()) {
            drawGuides(canvas, selected.get(0));
        }

        for (int i = selected.size() - 1; i >= 0; i--) {
            RectF bounds = LayoutEditor.getBounds(selected.get(i));
            bounds.inset(-3 * density, -3 * density);
            canvas.drawRoundRect(bounds, 4 * density, 4 * density, i == 0 ? firstSelectionPaint : selectionPaint);
        }

        if (selected.size() == 1) {
            float[] handle = getHandle(selected.get(0));
            canvas.drawCircle(handle[0], handle[1], 9 * density, handleBorderPaint);
            canvas.drawCircle(handle[0], handle[1], 7 * density, handlePaint);
        }

        if (touch == Touch.SELECTING) {
            RectF area = getSelectedArea();
            canvas.drawRect(area, areaPaint);
            canvas.drawRect(area, firstSelectionPaint);
        }
    }

    // Shows which other buttons the moved one is in a row or column with
    private void drawGuides(Canvas canvas, keyBoardVirtualControllerElement movedButton) {
        RectF moved = LayoutEditor.getBounds(movedButton);
        for (keyBoardVirtualControllerElement button : editor.getVisibleButtons()) {
            if (editor.isSelected(button)) {
                continue;
            }
            RectF other = LayoutEditor.getBounds(button);
            // Half a pixel is lost to rounding for buttons with an odd size
            if (Math.abs(other.centerX() - moved.centerX()) < 1) {
                canvas.drawLine(other.centerX(), Math.min(other.top, moved.top),
                        other.centerX(), Math.max(other.bottom, moved.bottom), guidePaint);
            }
            if (Math.abs(other.centerY() - moved.centerY()) < 1) {
                canvas.drawLine(Math.min(other.left, moved.left), other.centerY(),
                        Math.max(other.right, moved.right), other.centerY(), guidePaint);
            }
        }
    }

    // The corner that is the closest to the middle of the screen is the easiest to reach
    private float[] getHandle(keyBoardVirtualControllerElement button) {
        RectF bounds = LayoutEditor.getBounds(button);
        float offset = 5 * density;
        float margin = 10 * density;
        float x = bounds.centerX() < getWidth() / 2f ? bounds.right + offset : bounds.left - offset;
        float y = bounds.centerY() < getHeight() / 2f ? bounds.bottom + offset : bounds.top - offset;
        return new float[]{
                Math.max(margin, Math.min(getWidth() - margin, x)),
                Math.max(margin, Math.min(getHeight() - margin, y))
        };
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pointerId = event.getPointerId(0);
            onDown(event.getX(), event.getY());
            return true;
        }

        // Only follow the first finger
        int index = event.findPointerIndex(pointerId);
        if (touch == Touch.NONE || index < 0) {
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_MOVE:
                onMove(event.getX(index), event.getY(index));
                break;
            case MotionEvent.ACTION_UP:
                onUp();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getActionIndex() == index) {
                    onUp();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(holdRunnable);
                touch = Touch.NONE;
                editor.cancelChange();
                break;
        }
        return true;
    }

    private void onDown(float x, float y) {
        downX = touchX = x;
        downY = touchY = y;
        held = false;
        touched = findButtons(x, y);

        List<keyBoardVirtualControllerElement> selected = editor.getSelectedButtons();
        if (selected.size() == 1 && isOnHandle(selected.get(0), x, y)) {
            touch = Touch.RESIZING;
            RectF bounds = LayoutEditor.getBounds(selected.get(0));
            handleSideX = getHandle(selected.get(0))[0] > bounds.centerX() ? 1 : -1;
            handleSideY = getHandle(selected.get(0))[1] > bounds.centerY() ? 1 : -1;
            editor.beginChange();
        } else {
            touch = Touch.PRESSED;
            postDelayed(holdRunnable, ViewConfiguration.getLongPressTimeout());
        }
    }

    private boolean isOnHandle(keyBoardVirtualControllerElement button, float x, float y) {
        float[] handle = getHandle(button);
        double distance = Math.hypot(x - handle[0], y - handle[1]);
        // The middle of a small button is for moving it
        return distance < 24 * density && distance < getDistance(button, x, y);
    }

    private void onHold() {
        if (touch != Touch.PRESSED || touched.isEmpty() || isOnlySelection(touched.get(0))) {
            return;
        }
        held = true;
        editor.toggleSelected(touched.get(0));
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private boolean isOnlySelection(keyBoardVirtualControllerElement button) {
        return editor.isSelected(button) && editor.getSelectedButtons().size() == 1;
    }

    private void onMove(float x, float y) {
        if (touch == Touch.PRESSED && Math.hypot(x - downX, y - downY) > touchSlop) {
            removeCallbacks(holdRunnable);
            // Start from here, instead of jumping by the distance that it took to get here
            downX = x;
            downY = y;
            startDrag();
        }
        touchX = x;
        touchY = y;

        if (touch == Touch.MOVING) {
            editor.drag(touched.get(0), (x - downX) / getWidth(), (y - downY) / getHeight());
        } else if (touch == Touch.RESIZING) {
            resize(editor.getSelectedButtons().get(0));
        } else if (touch == Touch.SELECTING) {
            invalidate();
        }
    }

    private void startDrag() {
        List<keyBoardVirtualControllerElement> selected = editor.getSelectedButtons();
        List<keyBoardVirtualControllerElement> touchedSelection = new ArrayList<>(touched);
        touchedSelection.retainAll(selected);

        if (!touchedSelection.isEmpty()) {
            touched = touchedSelection;
        } else if (!touched.isEmpty()) {
            editor.select(Collections.singletonList(touched.get(0)));
        } else if (!selected.isEmpty()) {
            // Small buttons are easier to place when they are not below the finger
            touched = selected;
        } else {
            touch = Touch.SELECTING;
            return;
        }
        touch = Touch.MOVING;
        editor.beginChange();
    }

    private void resize(keyBoardVirtualControllerElement button) {
        // The button grows by the same amount on the other side
        editor.dragSize(button, 2 * (touchX - downX) * handleSideX, 2 * (touchY - downY) * handleSideY);
    }

    private void onUp() {
        removeCallbacks(holdRunnable);
        Touch finished = touch;
        touch = Touch.NONE;
        switch (finished) {
            case PRESSED:
                if (!held) {
                    editor.select(getTapped());
                }
                break;
            case SELECTING:
                editor.select(getButtonsInArea());
                break;
            default:
                editor.endChange();
                break;
        }
    }

    // Tapping the same place again selects the next button, to reach ones that are below another
    private List<keyBoardVirtualControllerElement> getTapped() {
        if (touched.isEmpty()) {
            return Collections.emptyList();
        }
        List<keyBoardVirtualControllerElement> selected = editor.getSelectedButtons();
        int next = selected.size() == 1 ? touched.indexOf(selected.get(0)) + 1 : 0;
        return Collections.singletonList(touched.get(next % touched.size()));
    }

    private RectF getSelectedArea() {
        return new RectF(Math.min(downX, touchX), Math.min(downY, touchY),
                Math.max(downX, touchX), Math.max(downY, touchY));
    }

    private List<keyBoardVirtualControllerElement> getButtonsInArea() {
        RectF area = getSelectedArea();
        List<keyBoardVirtualControllerElement> buttons = new ArrayList<>();
        for (keyBoardVirtualControllerElement button : editor.getVisibleButtons()) {
            RectF bounds = LayoutEditor.getBounds(button);
            if (area.contains(bounds.centerX(), bounds.centerY())) {
                buttons.add(button);
            }
        }
        sortByDistance(buttons, downX, downY);
        return buttons;
    }

    /** Finds the buttons at a position. Small ones can also be touched right next to them. */
    private List<keyBoardVirtualControllerElement> findButtons(float x, float y) {
        float minimum = 22 * density;
        List<keyBoardVirtualControllerElement> buttons = new ArrayList<>();
        for (keyBoardVirtualControllerElement button : editor.getVisibleButtons()) {
            RectF bounds = LayoutEditor.getBounds(button);
            if (Math.abs(x - bounds.centerX()) <= Math.max(minimum, bounds.width() / 2)
                    && Math.abs(y - bounds.centerY()) <= Math.max(minimum, bounds.height() / 2)) {
                buttons.add(button);
            }
        }
        sortByDistance(buttons, x, y);
        // Small buttons can be on top of a touchpad
        Collections.sort(buttons, (a, b) -> Long.compare(getSizeClass(a), getSizeClass(b)));
        return buttons;
    }

    private static void sortByDistance(List<keyBoardVirtualControllerElement> buttons, float x, float y) {
        Collections.sort(buttons, (a, b) -> Double.compare(getDistance(a, x, y), getDistance(b, x, y)));
    }

    private static double getDistance(keyBoardVirtualControllerElement button, float x, float y) {
        RectF bounds = LayoutEditor.getBounds(button);
        return Math.hypot(x - bounds.centerX(), y - bounds.centerY());
    }

    // Buttons are in the same class unless one of them is several times bigger than the other one
    private static long getSizeClass(keyBoardVirtualControllerElement button) {
        RectF bounds = LayoutEditor.getBounds(button);
        return Math.round(Math.log(bounds.width() * bounds.height()) / Math.log(4));
    }
}
