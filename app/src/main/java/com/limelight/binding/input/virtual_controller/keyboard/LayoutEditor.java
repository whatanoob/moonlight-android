package com.limelight.binding.input.virtual_controller.keyboard;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RectF;
import android.util.TypedValue;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.Game;
import com.limelight.R;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Edits the layout of the on-screen buttons while streaming. Every change is saved right away, and
 * can be undone until the editor is closed.
 */
final class LayoutEditor {
    /** Where buttons are lined up. */
    enum Edge {START, MIDDLE, END}

    private static final float MIN_SCALE = 0.1f;
    private static final float MAX_SCALE = 10;
    // A step for buttons that are not moved along the grid, as a fraction of the screen
    private static final float SMALL_STEP = 0.001f;

    private static final String PREFERENCES = "KeyboardLayoutEditor";
    private static final String SNAP_TO_GRID = "snap_to_grid";

    private final Context context;
    private final FrameLayout screen;
    private final KeyBoardController controller;
    private final SharedPreferences preferences;

    private final LayoutHistory history = new LayoutHistory();
    // IDs, because the buttons are replaced whenever a layout is loaded. The first one is what the
    // other ones are compared to.
    private final Set<String> selection = new LinkedHashSet<>();
    // The layout before the change that is being made, if any
    private Map<String, ButtonLayout> before;
    private boolean snapToGrid;
    private boolean keepShape = true;

    private LayoutGridView gridView;
    private FrameLayout container;
    private LayoutEditorView editorView;
    private LayoutEditorToolbar toolbar;

    LayoutEditor(Context context, FrameLayout screen, KeyBoardController controller) {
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
        history.clear();
        selection.clear();

        FrameLayout.LayoutParams fullScreen = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);

        // Below the buttons
        gridView = new LayoutGridView(context);
        gridView.setGridVisible(snapToGrid);
        List<keyBoardVirtualControllerElement> buttons = controller.getElements();
        screen.addView(gridView, buttons.isEmpty() ? -1 : screen.indexOfChild(buttons.get(0)), fullScreen);

        // Above everything else, including the floating buttons
        container = new FrameLayout(context);
        container.setElevation(toPixels(10000));
        // A second finger must not use the toolbar while the first one drags a button
        container.setMotionEventSplittingEnabled(false);
        editorView = new LayoutEditorView(context, this);
        container.addView(editorView, fullScreen);
        toolbar = new LayoutEditorToolbar(this, container);
        screen.addView(container, fullScreen);

        onButtonsReplaced();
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

    void onButtonsReplaced() {
        redrawButtons();
        update();
    }

    void onScreenSizeChanged() {
        gridView.invalidate();
        update();
    }

    // Some of them look different while editing
    private void redrawButtons() {
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            button.invalidate();
        }
    }

    private void update() {
        if (!isOpen()) {
            return;
        }
        // Buttons can be gone after undoing a change or loading another layout
        selection.retainAll(getIds(getVisibleButtons()));
        editorView.update();
        toolbar.update(editorView.isDragging());
    }

    // ---- Buttons

    private keyBoardVirtualControllerElement getButton(String id) {
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            if (button.elementId.equals(id)) {
                return button;
            }
        }
        return null;
    }

    List<keyBoardVirtualControllerElement> getAllButtons() {
        return controller.getElements();
    }

    List<keyBoardVirtualControllerElement> getVisibleButtons() {
        List<keyBoardVirtualControllerElement> visible = new ArrayList<>();
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            if (button.isShownInLayout()) {
                visible.add(button);
            }
        }
        return visible;
    }

    List<keyBoardVirtualControllerElement> getSelectedButtons() {
        List<keyBoardVirtualControllerElement> selected = new ArrayList<>();
        for (String id : selection) {
            selected.add(getButton(id));
        }
        return selected;
    }

    /** @return the layout of the visible buttons that are not selected */
    private List<ButtonLayout> getOtherButtons() {
        List<ButtonLayout> others = new ArrayList<>();
        for (keyBoardVirtualControllerElement button : getVisibleButtons()) {
            if (!isSelected(button)) {
                others.add(button.getButtonLayout());
            }
        }
        return others;
    }

    private static Set<String> getIds(Collection<keyBoardVirtualControllerElement> buttons) {
        Set<String> ids = new LinkedHashSet<>();
        for (keyBoardVirtualControllerElement button : buttons) {
            ids.add(button.elementId);
        }
        return ids;
    }

    /** @return where a button is on the screen in pixels */
    static RectF getBounds(keyBoardVirtualControllerElement button) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) button.getLayoutParams();
        return new RectF(params.leftMargin, params.topMargin,
                params.leftMargin + params.width, params.topMargin + params.height);
    }

    // ---- Selection

    boolean isSelected(keyBoardVirtualControllerElement button) {
        return selection.contains(button.elementId);
    }

    void select(Collection<keyBoardVirtualControllerElement> buttons) {
        selection.clear();
        selection.addAll(getIds(buttons));
        update();
    }

    void toggleSelected(keyBoardVirtualControllerElement button) {
        if (!selection.remove(button.elementId)) {
            selection.add(button.elementId);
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
            before = getLayout();
        }
    }

    void endChange() {
        if (before == null) {
            return;
        }
        Map<String, ButtonLayout> previous = before;
        before = null;
        if (!previous.equals(getLayout())) {
            history.add(previous);
            save();
        }
        update();
    }

    /** Restores the layout from before the change. */
    void cancelChange() {
        if (before != null) {
            setLayout(before);
            before = null;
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
            setLayout(history.undo(getLayout()));
            save();
            update();
        }
    }

    void redo() {
        endChange();
        if (history.canRedo()) {
            setLayout(history.redo(getLayout()));
            save();
            update();
        }
    }

    private Map<String, ButtonLayout> getLayout() {
        Map<String, ButtonLayout> layout = new LinkedHashMap<>();
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            layout.put(button.elementId, button.getButtonLayout());
        }
        return layout;
    }

    private void setLayout(Map<String, ButtonLayout> layout) {
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            ButtonLayout current = button.getButtonLayout();
            ButtonLayout wanted = layout.get(button.elementId);
            if (wanted == null) {
                // Added by a custom key that did not exist at that point
                wanted = current.withVisible(false);
            }
            if (!wanted.equals(current)) {
                button.setButtonLayout(wanted);
            }
        }
    }

    private void save() {
        KeyBoardControllerConfigurationLoader.saveProfile(controller, context);
    }

    // ---- Size

    boolean isKeepingShape() {
        return keepShape;
    }

    void toggleKeepShape() {
        keepShape = !keepShape;
        update();
    }

    /** Resizes the selected buttons to a width. Their height follows, so that they keep their shape. */
    void setScale(float scale) {
        beginChange();
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            ButtonLayout old = before.get(button.elementId);
            resize(button, scale, old.scaleY * scale / old.scaleX);
        }
        update();
    }

    void setWidth(float scale) {
        if (keepShape) {
            setScale(scale);
            return;
        }
        beginChange();
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            resize(button, scale, before.get(button.elementId).scaleY);
        }
        update();
    }

    void setHeight(float scale) {
        beginChange();
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            ButtonLayout old = before.get(button.elementId);
            resize(button, keepShape ? old.scaleX * scale / old.scaleY : old.scaleX, scale);
        }
        update();
    }

    /**
     * Resizes a button by dragging its corner.
     *
     * @param growX how much wider it gets, in pixels
     */
    void dragSize(keyBoardVirtualControllerElement button, float growX, float growY) {
        beginChange();
        ButtonLayout old = before.get(button.elementId);
        float defaultSize = button.getDefaultSize();
        if (keepShape) {
            // Follow the movement along the diagonal
            float width = old.scaleX * defaultSize;
            float height = old.scaleY * defaultSize;
            float growth = (growX * width + growY * height) / (width * width + height * height);
            setScale(roundScale(old.scaleX * (1 + growth)));
        } else {
            resize(button, roundScale(old.scaleX + growX / defaultSize), roundScale(old.scaleY + growY / defaultSize));
            update();
        }
    }

    private float roundScale(float scale) {
        // Bigger steps make it easy to give buttons the same size
        float steps = snapToGrid ? 20 : 100;
        return Math.round(scale * steps) / steps;
    }

    void resetSize() {
        beginChange();
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            resize(button, 1, 1);
        }
        endChange();
    }

    /** Gives the selected buttons the size of the first one. */
    void matchSizes() {
        beginChange();
        List<keyBoardVirtualControllerElement> buttons = getSelectedButtons();
        keyBoardVirtualControllerElement first = buttons.get(0);
        ButtonLayout layout = first.getButtonLayout();
        for (keyBoardVirtualControllerElement button : buttons) {
            // Sticks and touchpads have another default size than buttons
            float factor = first.getDefaultSize() / button.getDefaultSize();
            resize(button, layout.scaleX * factor, layout.scaleY * factor);
        }
        endChange();
    }

    private void resize(keyBoardVirtualControllerElement button, float scaleX, float scaleY) {
        ButtonLayout old = before.get(button.elementId);
        ButtonLayout resized = old.withScale(limitScale(scaleX), limitScale(scaleY));
        // Buttons grow in all directions, which would push ones at the edge off the screen
        button.setButtonLayout(resized.withPosition(
                keepInside(old.x, getHalfWidth(button, old), getHalfWidth(button, resized)),
                keepInside(old.y, getHalfHeight(button, old), getHalfHeight(button, resized))));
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

    private float getHalfWidth(keyBoardVirtualControllerElement button, ButtonLayout layout) {
        return layout.getWidth(button.getDefaultSize()) / 2f / controller.getScreenWidth();
    }

    private float getHalfHeight(keyBoardVirtualControllerElement button, ButtonLayout layout) {
        return layout.getHeight(button.getDefaultSize()) / 2f / controller.getScreenHeight();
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
     * Drags the selected buttons.
     *
     * @param button the button to line up with the grid
     * @param dx     how far it was dragged since the start of the change, as a fraction of the screen
     */
    void drag(keyBoardVirtualControllerElement button, float dx, float dy) {
        beginChange();
        ButtonLayout old = before.get(button.elementId);
        float x = old.x + dx;
        float y = old.y + dy;
        if (snapToGrid) {
            LayoutGrid grid = getGrid();
            List<ButtonLayout> others = getOtherButtons();
            x = grid.snapX(x, others);
            y = grid.snapY(y, others);
        }
        move(limitMove(x - old.x, true), limitMove(y - old.y, false));
    }

    /** Moves the selected buttons so that the first one is at a position, or at the closest grid line. */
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

    /** Moves the selected buttons to a typed position, which can also be at the very edge of the screen. */
    void setExactX(float x) {
        move(Math.max(0, Math.min(1, x)) - getFirstBefore().x, 0);
    }

    void setExactY(float y) {
        move(0, Math.max(0, Math.min(1, y)) - getFirstBefore().y);
    }

    /** Moves the selected buttons one step to the left or right. */
    void stepX(int direction) {
        float x = getSelectedButtons().get(0).getButtonLayout().x;
        setX(snapToGrid ? getGrid().stepX(x, direction) : x + direction * SMALL_STEP);
    }

    void stepY(int direction) {
        float y = getSelectedButtons().get(0).getButtonLayout().y;
        setY(snapToGrid ? getGrid().stepY(y, direction) : y + direction * SMALL_STEP);
    }

    private ButtonLayout getFirstBefore() {
        beginChange();
        return before.get(selection.iterator().next());
    }

    private void move(float dx, float dy) {
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            ButtonLayout old = before.get(button.elementId);
            button.setButtonLayout(old.withPosition(old.x + dx, old.y + dy));
        }
        update();
    }

    // Keeps the selected buttons on the screen, except for ones that were already past its edge
    private float limitMove(float distance, boolean horizontal) {
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            ButtonLayout old = before.get(button.elementId);
            float position = horizontal ? old.x : old.y;
            float half = Math.min(0.5f, horizontal ? getHalfWidth(button, old) : getHalfHeight(button, old));
            distance = Math.max(distance, Math.min(0, half - position));
            distance = Math.min(distance, Math.max(0, 1 - half - position));
        }
        return distance;
    }

    /** Lines up the selected buttons with the first one, or a single one with the screen. */
    void lineUp(boolean horizontal, Edge edge) {
        beginChange();
        List<keyBoardVirtualControllerElement> buttons = getSelectedButtons();
        float start = 0;
        float end = 1;
        if (buttons.size() > 1) {
            ButtonLayout first = buttons.get(0).getButtonLayout();
            float center = horizontal ? first.x : first.y;
            float half = horizontal ? getHalfWidth(buttons.get(0), first) : getHalfHeight(buttons.get(0), first);
            start = center - half;
            end = center + half;
        }
        for (keyBoardVirtualControllerElement button : buttons) {
            ButtonLayout layout = button.getButtonLayout();
            float half = horizontal ? getHalfWidth(button, layout) : getHalfHeight(button, layout);
            float position = edge == Edge.START ? start + half
                    : edge == Edge.END ? end - half
                    : (start + end) / 2;
            button.setButtonLayout(horizontal
                    ? layout.withPosition(position, layout.y)
                    : layout.withPosition(layout.x, position));
        }
        endChange();
    }

    /** Evens out the distances between the selected buttons. The outer ones stay where they are. */
    void spaceEvenly(boolean horizontal) {
        beginChange();
        List<keyBoardVirtualControllerElement> buttons = getSelectedButtons();
        Collections.sort(buttons, (a, b) -> horizontal
                ? Float.compare(a.getButtonLayout().x, b.getButtonLayout().x)
                : Float.compare(a.getButtonLayout().y, b.getButtonLayout().y));
        int last = buttons.size() - 1;
        ButtonLayout start = buttons.get(0).getButtonLayout();
        ButtonLayout end = buttons.get(last).getButtonLayout();
        for (int i = 1; i < last; i++) {
            ButtonLayout layout = buttons.get(i).getButtonLayout();
            float part = i / (float) last;
            buttons.get(i).setButtonLayout(horizontal
                    ? layout.withPosition(start.x + (end.x - start.x) * part, layout.y)
                    : layout.withPosition(layout.x, start.y + (end.y - start.y) * part));
        }
        endChange();
    }

    // ---- Adding and removing

    void removeSelected() {
        beginChange();
        for (keyBoardVirtualControllerElement button : getSelectedButtons()) {
            button.setButtonLayout(button.getButtonLayout().withVisible(false));
        }
        endChange();
    }

    /** Adds and removes buttons, so that only the given ones are on the screen. */
    void setVisibleButtons(Set<String> ids) {
        beginChange();
        List<keyBoardVirtualControllerElement> added = new ArrayList<>();
        for (keyBoardVirtualControllerElement button : controller.getElements()) {
            boolean visible = ids.contains(button.elementId);
            if (button.isShownInLayout() && !visible) {
                button.setButtonLayout(button.getButtonLayout().withVisible(false));
            } else if (!button.isShownInLayout() && visible) {
                added.add(button);
            }
        }
        for (keyBoardVirtualControllerElement button : added) {
            List<float[]> taken = new ArrayList<>();
            for (keyBoardVirtualControllerElement other : getVisibleButtons()) {
                RectF bounds = getBounds(other);
                taken.add(new float[]{bounds.left, bounds.top, bounds.right, bounds.bottom});
            }
            float size = button.getDefaultSize();
            float[] spot = getGrid().findFreeSpot(size, size, taken);
            button.setButtonLayout(new ButtonLayout(spot[0], spot[1], 1, 1, true));
        }
        if (!added.isEmpty()) {
            selection.clear();
            selection.addAll(getIds(added));
        }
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
        controller.refreshLayout();
    }

    void removeAll() {
        setVisibleButtons(Collections.emptySet());
    }

    /** Goes back to the layout that the app comes with. */
    void restoreOriginal() {
        Map<String, ButtonLayout> previous = getLayout();
        context.getSharedPreferences(getProfiles().getActive(), Context.MODE_PRIVATE).edit().clear().apply();
        selection.clear();
        controller.refreshLayout();
        history.add(previous);
        update();
    }

    void copyLayout() {
        try {
            String text = LayoutFile.write(context, getLayout());
            getClipboard().setPrimaryClip(ClipData.newPlainText(context.getString(R.string.title_special_key_layout), text));
            showMessage(R.string.layout_editor_copied);
        } catch (JSONException e) {
            // Only happens for numbers that JSON doesn't have, which a position can't be
            throw new IllegalStateException(e);
        }
    }

    void pasteLayout() {
        ClipData clip = getClipboard().getPrimaryClip();
        CharSequence text = clip == null || clip.getItemCount() == 0 ? "" : clip.getItemAt(0).coerceToText(context);
        try {
            LayoutFile file = LayoutFile.read(text.toString());
            Map<String, ButtonLayout> previous = getLayout();
            file.saveTo(context, getProfiles().getActive());
            selection.clear();
            controller.refreshLayout();
            history.add(previous);
            update();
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
                        (dialog, which) -> LayoutImportActivity.start((Game) context, getProfiles().getActive()))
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
