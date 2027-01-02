package com.limelight.binding.input.controls;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.TypedValue;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.R;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Edits the on-screen controls while streaming. Every change is saved right away, and
 * can be undone until the stream ends.
 */
final class LayoutEditor {
    /** Where buttons are lined up. */
    enum Edge {START, MIDDLE, END}

    /** A change to a single control. */
    interface Change {
        Control apply(Control control);
    }

    private static final float MIN_SCALE = 0.1f;
    private static final float MAX_SCALE = 10;
    // A step for buttons that are not moved along the grid, as a fraction of the screen
    private static final float SMALL_STEP = 0.001f;

    private static final String PREFERENCES = "KeyboardLayoutEditor";
    private static final String SNAP_TO_GRID = "snap_to_grid";

    private final Activity context;
    private final FrameLayout screen;
    private final OnScreenControls controller;
    private final SharedPreferences preferences;

    private final LayoutHistory history = new LayoutHistory();
    // IDs, because the views are replaced whenever a layout is loaded. The first one is what the other
    // ones are compared to.
    private final Set<String> selection = new LinkedHashSet<>();
    // The controls before the change that is being made, if any
    private List<Control> before;
    private final Map<String, Control> beforeById = new HashMap<>();
    private boolean snapToGrid;
    private boolean keepShape = true;

    private LayoutGridView gridView;
    private FrameLayout container;
    private LayoutEditorView editorView;
    private LayoutEditorToolbar toolbar;

    LayoutEditor(Activity context, FrameLayout screen, OnScreenControls controller) {
        this.context = context;
        this.screen = screen;
        this.controller = controller;
        this.preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        this.snapToGrid = preferences.getBoolean(SNAP_TO_GRID, true);
    }

    boolean isOpen() {
        return container != null;
    }

    void open() {
        if (isOpen()) {
            return;
        }

        FrameLayout.LayoutParams fullScreen = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);

        // Below the buttons
        gridView = new LayoutGridView(context);
        gridView.setGridVisible(snapToGrid);
        int lowest = screen.getChildCount();
        for (ControlView button : controller.getViews()) {
            lowest = Math.min(lowest, screen.indexOfChild(button));
        }
        screen.addView(gridView, lowest, fullScreen);

        // Above everything else, including the floating buttons
        container = new FrameLayout(context);
        container.setElevation(toPixels(10000));
        // A second finger must not use the toolbar while the first one drags a button
        container.setMotionEventSplittingEnabled(false);
        editorView = new LayoutEditorView(context, this);
        container.addView(editorView, fullScreen);
        toolbar = new LayoutEditorToolbar(context, this, container);
        screen.addView(container, fullScreen);

        onControlsReplaced();
    }

    /** Closes the editor from its toolbar. */
    void finish() {
        controller.closeEditor();
    }

    void close() {
        endChange();
        screen.removeView(gridView);
        screen.removeView(container);
        gridView = null;
        container = null;
        editorView = null;
        toolbar = null;
        selection.clear();
        redrawButtons();
    }

    void onControlsReplaced() {
        redrawButtons();
        update();
    }

    void onScreenSizeChanged() {
        gridView.invalidate();
        update();
    }

    // Some of them look different while editing
    private void redrawButtons() {
        for (ControlView button : controller.getViews()) {
            button.invalidate();
        }
    }

    private void update() {
        if (!isOpen()) {
            return;
        }
        // Buttons can be gone after undoing a change or loading another layout
        selection.retainAll(getIds(getButtons()));
        editorView.update();
        toolbar.update(editorView.isDragging());
    }

    // ---- Buttons

    List<ControlView> getButtons() {
        return controller.getViews();
    }

    private ControlView getButton(String id) {
        for (ControlView button : controller.getViews()) {
            if (button.getControl().id.equals(id)) {
                return button;
            }
        }
        return null;
    }

    List<ControlView> getSelectedButtons() {
        List<ControlView> selected = new ArrayList<>();
        for (String id : selection) {
            selected.add(getButton(id));
        }
        return selected;
    }

    /** @return the controls that are selected, starting with the one that the others are compared to */
    List<Control> getSelectedControls() {
        List<Control> selected = new ArrayList<>();
        for (ControlView button : getSelectedButtons()) {
            selected.add(button.getControl());
        }
        return selected;
    }

    /** @return where the buttons are that are not selected */
    private List<Placement> getOtherButtons() {
        List<Placement> others = new ArrayList<>();
        for (ControlView button : getButtons()) {
            if (!isSelected(button)) {
                others.add(button.getControl().placement);
            }
        }
        return others;
    }

    private static Set<String> getIds(Collection<ControlView> buttons) {
        Set<String> ids = new LinkedHashSet<>();
        for (ControlView button : buttons) {
            ids.add(button.getControl().id);
        }
        return ids;
    }

    /** @return where a button is on the screen in pixels */
    static RectF getBounds(ControlView button) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) button.getLayoutParams();
        return new RectF(params.leftMargin, params.topMargin,
                params.leftMargin + params.width, params.topMargin + params.height);
    }

    // ---- Selection

    boolean isSelected(ControlView button) {
        return selection.contains(button.getControl().id);
    }

    void select(Collection<ControlView> buttons) {
        selection.clear();
        selection.addAll(getIds(buttons));
        update();
    }

    void toggleSelected(ControlView button) {
        if (!selection.remove(button.getControl().id)) {
            selection.add(button.getControl().id);
        }
        update();
    }

    // ---- Changes

    /**
     * Starts a change, unless there already is one. Until {@link #endChange} turns it into a step
     * that can be undone, buttons are moved and resized from where they were at this point.
     */
    void beginChange() {
        if (before == null) {
            before = controller.getControls();
            for (Control control : before) {
                beforeById.put(control.id, control);
            }
        }
    }

    void endChange() {
        if (before == null) {
            return;
        }
        List<Control> previous = before;
        before = null;
        beforeById.clear();
        if (!previous.equals(controller.getControls())) {
            history.add(previous);
            controller.save();
        }
        update();
    }

    /** Restores the layout from before the change. */
    void cancelChange() {
        if (before != null) {
            controller.setControls(before);
            before = null;
            beforeById.clear();
            update();
        }
    }

    boolean isChanging() {
        return before != null;
    }

    boolean canUndo() {
        return history.canUndo();
    }

    boolean canRedo() {
        return history.canRedo();
    }

    void undo() {
        endChange();
        if (history.canUndo()) {
            controller.setControls(history.undo(controller.getControls()));
            controller.save();
            update();
        }
    }

    void redo() {
        endChange();
        if (history.canRedo()) {
            controller.setControls(history.redo(controller.getControls()));
            controller.save();
            update();
        }
    }

    /** Changes the selected controls, as a part of the current change. */
    void preview(Change change) {
        beginChange();
        List<Control> controls = new ArrayList<>();
        for (Control control : controller.getControls()) {
            controls.add(selection.contains(control.id) ? change.apply(control) : control);
        }
        controller.setControls(controls);
        update();
    }

    /** Changes the selected controls. */
    void change(Change change) {
        preview(change);
        endChange();
    }

    private Placement getBefore(Control control) {
        return beforeById.get(control.id).placement;
    }

    // ---- Size

    boolean isKeepingShape() {
        return keepShape;
    }

    void toggleKeepShape() {
        keepShape = !keepShape;
        update();
    }

    /** Resizes the selected controls to a width. Their height follows, so that they keep their shape. */
    void setScale(float scale) {
        preview(control -> {
            Placement old = getBefore(control);
            return resize(control, scale, old.scaleY * scale / old.scaleX);
        });
    }

    void setWidth(float scale) {
        if (keepShape) {
            setScale(scale);
        } else {
            preview(control -> resize(control, scale, getBefore(control).scaleY));
        }
    }

    void setHeight(float scale) {
        preview(control -> {
            Placement old = getBefore(control);
            return resize(control, keepShape ? old.scaleX * scale / old.scaleY : old.scaleX, scale);
        });
    }

    /**
     * Resizes the selected control by dragging its corner.
     *
     * @param growX how much wider it gets, in pixels
     */
    void dragSize(float growX, float growY) {
        beginChange();
        Control control = getSelectedControls().get(0);
        Placement old = getBefore(control);
        float defaultSize = getDefaultSize(control);
        if (keepShape) {
            // Follow the movement along the diagonal
            float width = old.scaleX * defaultSize;
            float height = old.scaleY * defaultSize;
            float growth = (growX * width + growY * height) / (width * width + height * height);
            setScale(roundScale(old.scaleX * (1 + growth)));
        } else {
            float scaleX = roundScale(old.scaleX + growX / defaultSize);
            float scaleY = roundScale(old.scaleY + growY / defaultSize);
            preview(selected -> resize(selected, scaleX, scaleY));
        }
    }

    private float roundScale(float scale) {
        // Bigger steps make it easy to give buttons the same size
        float steps = snapToGrid ? 20 : 100;
        return Math.round(scale * steps) / steps;
    }

    void resetSize() {
        change(control -> resize(control, 1, 1));
    }

    /** Gives the selected controls the size of the first one. */
    void matchSizes() {
        Control first = getSelectedControls().get(0);
        change(control -> {
            // Sticks and touchpads have another default size than buttons
            float factor = getDefaultSize(first) / getDefaultSize(control);
            return resize(control, first.placement.scaleX * factor, first.placement.scaleY * factor);
        });
    }

    private float getDefaultSize(Control control) {
        return controller.getDefaultButtonSize() * control.type.sizeFactor;
    }

    private Control resize(Control control, float scaleX, float scaleY) {
        Placement old = getBefore(control);
        Placement resized = old.withScale(limitScale(scaleX), limitScale(scaleY));
        // Controls grow in all directions, which would push ones at the edge off the screen
        return control.withPlacement(resized.withPosition(
                keepInside(old.x, getHalfWidth(control, old), getHalfWidth(control, resized)),
                keepInside(old.y, getHalfHeight(control, old), getHalfHeight(control, resized))));
    }

    private static float limitScale(float scale) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    private static float keepInside(float position, float oldHalf, float newHalf) {
        float margin = 0.001f;
        boolean wasInside = position - oldHalf > -margin && position + oldHalf < 1 + margin;
        if (!wasInside) {
            return position;
        }
        return newHalf > 0.5f ? 0.5f : Math.max(newHalf, Math.min(1 - newHalf, position));
    }

    private float getHalfWidth(Control control, Placement placement) {
        return placement.getWidth(getDefaultSize(control)) / 2f / controller.getScreenWidth();
    }

    private float getHalfHeight(Control control, Placement placement) {
        return placement.getHeight(getDefaultSize(control)) / 2f / controller.getScreenHeight();
    }

    // ---- Position

    boolean isSnappingToGrid() {
        return snapToGrid;
    }

    void toggleSnapToGrid() {
        snapToGrid = !snapToGrid;
        preferences.edit().putBoolean(SNAP_TO_GRID, snapToGrid).apply();
        gridView.setGridVisible(snapToGrid);
        update();
    }

    private LayoutGrid getGrid() {
        return new LayoutGrid(controller.getScreenWidth(), controller.getScreenHeight());
    }

    /**
     * Drags the selected controls.
     *
     * @param button the one to line up with the grid
     * @param dx     how far it was dragged since the start of the change, as a fraction of the screen
     */
    void drag(ControlView button, float dx, float dy) {
        beginChange();
        Placement old = getBefore(button.getControl());
        float x = old.x + dx;
        float y = old.y + dy;
        if (snapToGrid) {
            LayoutGrid grid = getGrid();
            List<Placement> others = getOtherButtons();
            x = grid.snapX(x, others);
            y = grid.snapY(y, others);
        }
        move(limitMove(x - old.x, true), limitMove(y - old.y, false));
    }

    /** Moves the selected controls so that the first one is at a position, or at the closest grid line. */
    void slideX(float x) {
        setX(snapToGrid ? getGrid().snapX(x, getOtherButtons()) : x);
    }

    void slideY(float y) {
        setY(snapToGrid ? getGrid().snapY(y, getOtherButtons()) : y);
    }

    private void setX(float x) {
        move(limitMove(x - getFirstBefore().x, true), 0);
    }

    private void setY(float y) {
        move(0, limitMove(y - getFirstBefore().y, false));
    }

    /** Moves the selected controls to a typed position, which can also be at the very edge of the screen. */
    void setExactX(float x) {
        move(Math.max(0, Math.min(1, x)) - getFirstBefore().x, 0);
    }

    void setExactY(float y) {
        move(0, Math.max(0, Math.min(1, y)) - getFirstBefore().y);
    }

    /** Moves the selected controls one step to the left or right. */
    void stepX(int direction) {
        float x = getSelectedControls().get(0).placement.x;
        setX(snapToGrid ? getGrid().stepX(x, direction) : x + direction * SMALL_STEP);
    }

    void stepY(int direction) {
        float y = getSelectedControls().get(0).placement.y;
        setY(snapToGrid ? getGrid().stepY(y, direction) : y + direction * SMALL_STEP);
    }

    private Placement getFirstBefore() {
        beginChange();
        return beforeById.get(selection.iterator().next()).placement;
    }

    private void move(float dx, float dy) {
        preview(control -> {
            Placement old = getBefore(control);
            return control.withPlacement(old.withPosition(old.x + dx, old.y + dy));
        });
    }

    // Keeps the selected controls on the screen, except for ones that were already past its edge
    private float limitMove(float distance, boolean horizontal) {
        for (Control control : getSelectedControls()) {
            Placement old = getBefore(control);
            float position = horizontal ? old.x : old.y;
            float half = Math.min(0.5f, horizontal ? getHalfWidth(control, old) : getHalfHeight(control, old));
            distance = Math.max(distance, Math.min(0, half - position));
            distance = Math.min(distance, Math.max(0, 1 - half - position));
        }
        return distance;
    }

    /** Lines up the selected controls with the first one, or a single one with the screen. */
    void lineUp(boolean horizontal, Edge edge) {
        List<Control> selected = getSelectedControls();
        float start = 0;
        float end = 1;
        if (selected.size() > 1) {
            Control first = selected.get(0);
            float center = horizontal ? first.placement.x : first.placement.y;
            float half = horizontal ? getHalfWidth(first, first.placement) : getHalfHeight(first, first.placement);
            start = center - half;
            end = center + half;
        }
        float from = start;
        float to = end;
        change(control -> {
            Placement old = control.placement;
            float half = horizontal ? getHalfWidth(control, old) : getHalfHeight(control, old);
            float position = edge == Edge.START ? from + half : edge == Edge.END ? to - half : (from + to) / 2;
            return control.withPlacement(horizontal ? old.withPosition(position, old.y) : old.withPosition(old.x, position));
        });
    }

    /** Evens out the distances between the selected controls. The outer ones stay where they are. */
    void spaceEvenly(boolean horizontal) {
        List<Control> selected = getSelectedControls();
        Collections.sort(selected, (a, b) -> horizontal
                ? Float.compare(a.placement.x, b.placement.x)
                : Float.compare(a.placement.y, b.placement.y));
        int last = selected.size() - 1;
        Placement start = selected.get(0).placement;
        Placement end = selected.get(last).placement;
        change(control -> {
            Placement old = control.placement;
            float part = selected.indexOf(control) / (float) last;
            return control.withPlacement(horizontal
                    ? old.withPosition(start.x + (end.x - start.x) * part, old.y)
                    : old.withPosition(old.x, start.y + (end.y - start.y) * part));
        });
    }

    // ---- Adding and removing

    /** Adds controls where there is room for them, and selects them. */
    void add(List<Control> added) {
        if (!isOpen() || added.isEmpty()) {
            return;
        }
        beginChange();
        List<RectF> taken = new ArrayList<>();
        taken.add(toolbar.getBounds());
        for (ControlView button : getButtons()) {
            taken.add(getBounds(button));
        }
        List<Control> controls = new ArrayList<>(controller.getControls());
        selection.clear();
        for (Control control : added) {
            float defaultSize = getDefaultSize(control);
            float width = control.placement.getWidth(defaultSize);
            float height = control.placement.getHeight(defaultSize);
            PointF spot = getGrid().findFreeSpot(width, height, taken);
            float x = spot.x * controller.getScreenWidth();
            float y = spot.y * controller.getScreenHeight();
            taken.add(new RectF(x - width / 2, y - height / 2, x + width / 2, y + height / 2));
            controls.add(control.withPlacement(control.placement.withPosition(spot.x, spot.y)));
            selection.add(control.id);
        }
        controller.setControls(controls);
        endChange();
    }

    /** Adds the buttons of a gamepad, except for what the layout has already. */
    void addGamepad() {
        beginChange();
        List<Control> controls = new ArrayList<>(controller.getControls());
        Set<Binding> known = new HashSet<>();
        for (Control control : controls) {
            known.addAll(control.getBindings(0));
        }
        selection.clear();
        for (Control control : Layouts.createGamepad(context.getResources().getDisplayMetrics())) {
            if (!known.contains(control.getBindings(0).get(0))) {
                controls.add(control);
                selection.add(control.id);
            }
        }
        controller.setControls(controls);
        endChange();
    }

    void duplicateSelected() {
        List<Control> copies = new ArrayList<>();
        for (Control control : getSelectedControls()) {
            copies.add(control.copy());
        }
        add(copies);
    }

    void removeSelected() {
        beginChange();
        List<Control> controls = new ArrayList<>();
        for (Control control : controller.getControls()) {
            if (!selection.contains(control.id)) {
                controls.add(control);
            }
        }
        controller.setControls(controls);
        endChange();
    }

    // ---- Settings

    /** Shows the settings of the selected controls. */
    void showSettings() {
        if (!selection.isEmpty()) {
            new ControlSettings(context, this, isSelectionAtEnd()).show();
        }
    }

    /** @return whether the selected controls are mostly on the right side of the screen */
    private boolean isSelectionAtEnd() {
        float sum = 0;
        for (Control control : getSelectedControls()) {
            sum += control.placement.x;
        }
        return sum / selection.size() > 0.5f;
    }

    int getDefaultOpacity() {
        return controller.getDefaultOpacity();
    }

    /** Gives all controls the look of the first selected one. */
    void useLookForAll() {
        beginChange();
        Control first = getSelectedControls().get(0);
        List<Control> controls = new ArrayList<>();
        for (Control control : controller.getControls()) {
            // The shape only says something about other buttons
            controls.add(control.edit().look(first)
                    .shape(control.type == first.type ? first.shape : control.shape).build());
        }
        controller.setControls(controls);
        endChange();
    }

    // ---- Whole layouts

    LayoutProfiles getProfiles() {
        return controller.getProfiles();
    }

    /** Shows the layout that is now used for this app, after another one was chosen in the profiles. */
    void onLayoutChosen() {
        // Its steps belong to the other layout
        history.clear();
        selection.clear();
        controller.load();
    }

    private void replaceAll(List<Control> controls) {
        beginChange();
        selection.clear();
        controller.setControls(controls);
        endChange();
    }

    void removeAll() {
        replaceAll(Collections.emptyList());
    }

    /** Goes back to the layout that the app comes with. */
    void restoreOriginal() {
        replaceAll(Layouts.createGamepad(context.getResources().getDisplayMetrics()));
    }

    void copyLayout() {
        getClipboard().setPrimaryClip(ClipData.newPlainText(
                context.getString(R.string.layout_clip_name), LayoutFile.write(controller.getControls())));
        showMessage(R.string.layout_editor_copied);
    }

    void pasteLayout() {
        ClipData clip = getClipboard().getPrimaryClip();
        CharSequence text = clip == null || clip.getItemCount() == 0 ? "" : clip.getItemAt(0).coerceToText(context);
        try {
            replaceAll(LayoutFile.read(context, text.toString()));
        } catch (JSONException e) {
            showMessage(R.string.layout_editor_paste_failed);
        }
    }

    private ClipboardManager getClipboard() {
        return (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    }

    void importFile() {
        new AlertDialog.Builder(context)
                .setTitle(R.string.layout_editor_import)
                .setMessage(R.string.layout_editor_import_message)
                .setPositiveButton(android.R.string.ok,
                        (dialog, which) -> LayoutImportActivity.start(context, getProfiles().getActive()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showMessage(int text) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }

    private float toPixels(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics());
    }
}
