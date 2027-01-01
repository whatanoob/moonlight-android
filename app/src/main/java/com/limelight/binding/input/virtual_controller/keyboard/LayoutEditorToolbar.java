package com.limelight.binding.input.virtual_controller.keyboard;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.RectF;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.appcompat.widget.TooltipCompat;

import com.limelight.R;

import java.util.ArrayList;
import java.util.List;

/** The floating toolbar of the layout editor. Dragging it moves it out of the way. */
final class LayoutEditorToolbar {
    private static final float SEE_THROUGH_ALPHA = 0.25f;

    private final LayoutEditor editor;
    private final FrameLayout parent;
    private final Context context;
    private final View view;
    private final float margin;

    private final View undo;
    private final View redo;
    private final View grid;
    private final TextView layoutName;
    private final TextView selectionName;
    private final View sizeTool;
    private final View positionTool;
    private final View expand;
    private final View keepShape;
    private final View sameSize;
    private final View spaceAcross;
    private final View spaceDown;
    private final TextView position;
    private final EditorSlider size;
    private final EditorSlider width;
    private final EditorSlider height;
    private final EditorSlider x;
    private final EditorSlider y;

    private boolean positionToolActive;
    private boolean expanded;

    LayoutEditorToolbar(LayoutEditor editor, FrameLayout parent) {
        this.editor = editor;
        this.parent = parent;
        context = parent.getContext();
        margin = 8 * context.getResources().getDisplayMetrics().density;

        view = LayoutInflater.from(context).inflate(R.layout.layout_editor_toolbar, parent, false);
        ((FrameLayout.LayoutParams) view.getLayoutParams()).topMargin = Math.round(margin);
        view.setOnTouchListener(new DragListener());
        // Expanding it must not push it off the screen
        view.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) ->
                moveTo(view.getTranslationX(), view.getTranslationY()));

        undo = setUpButton(R.id.editorUndo, editor::undo);
        redo = setUpButton(R.id.editorRedo, editor::redo);
        setUpButton(R.id.editorAdd, () -> LayoutButtonsDialog.show(context, editor));
        grid = setUpButton(R.id.editorGrid, editor::toggleSnapToGrid);
        setUpButton(R.id.editorMore, this::showMore);
        view.findViewById(R.id.editorDone).setOnClickListener(v -> editor.finish());

        layoutName = view.findViewById(R.id.editorLayout);
        layoutName.setOnClickListener(v -> chooseLayout());

        selectionName = view.findViewById(R.id.editorName);
        sizeTool = setUpButton(R.id.editorSizeTool, () -> setTool(false));
        positionTool = setUpButton(R.id.editorPositionTool, () -> setTool(true));
        setUpButton(R.id.editorRemove, editor::removeSelected);
        expand = setUpButton(R.id.editorExpand, this::toggleExpanded);

        size = new EditorSlider.Scale(editor, view.findViewById(R.id.editorSize), R.string.layout_editor_size) {
            @Override
            void onChange(float scale) {
                editor.setScale(scale);
            }
        };
        size.hideLabel();
        width = new EditorSlider.Scale(editor, view.findViewById(R.id.editorWidth), R.string.layout_editor_width) {
            @Override
            void onChange(float scale) {
                editor.setWidth(scale);
            }
        };
        height = new EditorSlider.Scale(editor, view.findViewById(R.id.editorHeight), R.string.layout_editor_height) {
            @Override
            void onChange(float scale) {
                editor.setHeight(scale);
            }
        };
        keepShape = view.findViewById(R.id.editorKeepShape);
        keepShape.setOnClickListener(v -> editor.toggleKeepShape());
        view.findViewById(R.id.editorResetSize).setOnClickListener(v -> editor.resetSize());
        sameSize = view.findViewById(R.id.editorSameSize);
        sameSize.setOnClickListener(v -> editor.matchSizes());

        position = view.findViewById(R.id.editorPositionText);
        position.setOnClickListener(v -> toggleExpanded());
        setUpStepButton(R.id.editorMoveLeft, () -> editor.stepX(-1));
        setUpStepButton(R.id.editorMoveRight, () -> editor.stepX(1));
        setUpStepButton(R.id.editorMoveUp, () -> editor.stepY(-1));
        setUpStepButton(R.id.editorMoveDown, () -> editor.stepY(1));
        x = new EditorSlider.Position(editor, view.findViewById(R.id.editorX), true) {
            @Override
            void onSlide(float value) {
                editor.slideX(value);
            }

            @Override
            void onStep(int direction) {
                editor.stepX(direction);
            }

            @Override
            void onTyped(float number) {
                editor.setExactX(number / 100);
            }
        };
        y = new EditorSlider.Position(editor, view.findViewById(R.id.editorY), false) {
            @Override
            void onSlide(float value) {
                editor.slideY(value);
            }

            @Override
            void onStep(int direction) {
                editor.stepY(direction);
            }

            @Override
            void onTyped(float number) {
                editor.setExactY(number / 100);
            }
        };
        setUpButton(R.id.editorAlignLeft, () -> editor.lineUp(true, LayoutEditor.Edge.START));
        setUpButton(R.id.editorAlignCenter, () -> editor.lineUp(true, LayoutEditor.Edge.MIDDLE));
        setUpButton(R.id.editorAlignRight, () -> editor.lineUp(true, LayoutEditor.Edge.END));
        setUpButton(R.id.editorAlignTop, () -> editor.lineUp(false, LayoutEditor.Edge.START));
        setUpButton(R.id.editorAlignMiddle, () -> editor.lineUp(false, LayoutEditor.Edge.MIDDLE));
        setUpButton(R.id.editorAlignBottom, () -> editor.lineUp(false, LayoutEditor.Edge.END));
        spaceAcross = setUpButton(R.id.editorSpaceAcross, () -> editor.spaceEvenly(true));
        spaceDown = setUpButton(R.id.editorSpaceDown, () -> editor.spaceEvenly(false));

        parent.addView(view);
    }

    private View setUpButton(int id, Runnable action) {
        View button = view.findViewById(id);
        button.setOnClickListener(v -> action.run());
        // Explains the icon while it is held
        TooltipCompat.setTooltipText(button, button.getContentDescription());
        return button;
    }

    private void setUpStepButton(int id, Runnable action) {
        new RepeatingButton(view.findViewById(id), editor, action);
    }

    private void setTool(boolean position) {
        positionToolActive = position;
        update(false);
    }

    private void toggleExpanded() {
        expanded = !expanded;
        update(false);
    }

    /** @param dragging whether a button is being dragged, which could be below the toolbar */
    void update(boolean dragging) {
        List<keyBoardVirtualControllerElement> selected = editor.getSelectedButtons();
        boolean any = !selected.isEmpty();

        undo.setEnabled(editor.canUndo());
        redo.setEnabled(editor.canRedo());
        grid.setActivated(editor.isSnappingToGrid());
        view.setAlpha(dragging && isCovering(selected) ? SEE_THROUGH_ALPHA : 1);

        setVisible(R.id.editorNothingSelected, !any);
        setVisible(R.id.editorSelected, any);
        if (!any) {
            layoutName.setText(getLayoutName());
            layoutName.setEnabled(editor.getProfiles().canChoose());
            return;
        }

        sizeTool.setActivated(!positionToolActive);
        positionTool.setActivated(positionToolActive);
        expand.setActivated(expanded);
        expand.setRotation(expanded ? 180 : 0);
        setVisible(R.id.editorSize, !positionToolActive && !expanded);
        setVisible(R.id.editorSizeDetails, !positionToolActive && expanded);
        setVisible(R.id.editorPosition, positionToolActive && !expanded);
        setVisible(R.id.editorPositionDetails, positionToolActive && expanded);

        ButtonLayout layout = selected.get(0).getButtonLayout();
        selectionName.setText(selected.size() == 1
                ? selected.get(0).getDisplayName()
                : context.getString(R.string.layout_editor_several, selected.size()));
        size.setValue(layout.scaleX);
        width.setValue(layout.scaleX);
        height.setValue(layout.scaleY);
        x.setValue(layout.x);
        y.setValue(layout.y);
        position.setText(context.getString(R.string.layout_editor_position_value,
                EditorSlider.Position.toPercent(layout.x), EditorSlider.Position.toPercent(layout.y)));
        keepShape.setActivated(editor.isKeepingShape());
        sameSize.setVisibility(selected.size() > 1 ? View.VISIBLE : View.GONE);
        spaceAcross.setEnabled(selected.size() > 2);
        spaceDown.setEnabled(selected.size() > 2);
    }

    private void setVisible(int id, boolean visible) {
        view.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** @return where the toolbar is on the screen in pixels */
    RectF getBounds() {
        return new RectF(view.getX(), view.getY(), view.getX() + view.getWidth(), view.getY() + view.getHeight());
    }

    private boolean isCovering(List<keyBoardVirtualControllerElement> buttons) {
        for (keyBoardVirtualControllerElement button : buttons) {
            if (RectF.intersects(getBounds(), LayoutEditor.getBounds(button))) {
                return true;
            }
        }
        return false;
    }

    private String getLayoutName() {
        LayoutProfiles profiles = editor.getProfiles();
        if (profiles.usesDefault()) {
            return context.getString(R.string.layout_editor_layout_shared, profiles.getProfileName(profiles.getDefault()));
        } else if (profiles.usesOwnLayout()) {
            return context.getString(R.string.layout_editor_layout_own, profiles.getAppName());
        } else {
            return context.getString(R.string.layout_editor_layout_profile, profiles.getProfileName(profiles.getActive()));
        }
    }

    private void chooseLayout() {
        LayoutProfiles profiles = editor.getProfiles();
        List<String> names = new ArrayList<>();
        List<Runnable> choices = new ArrayList<>();
        names.add(context.getString(R.string.layout_editor_choose_shared, profiles.getProfileName(profiles.getDefault())));
        choices.add(profiles::useDefault);
        names.add(context.getString(R.string.layout_editor_choose_own));
        choices.add(profiles::useOwnLayout);
        int current = profiles.usesDefault() ? 0 : 1;
        for (String profile : profiles.getProfiles()) {
            boolean active = !profiles.usesDefault() && profile.equals(profiles.getActive());
            if (active) {
                current = names.size();
            }
            // The shared layout is already in the list
            if (active || !profile.equals(profiles.getDefault())) {
                names.add(profiles.getProfileName(profile));
                choices.add(() -> profiles.useProfile(profile));
            }
        }

        new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.layout_editor_choose_layout, profiles.getAppName()))
                .setSingleChoiceItems(names.toArray(new String[0]), current, (dialog, which) -> {
                    choices.get(which).run();
                    editor.onLayoutChosen();
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showMore() {
        PopupMenu menu = new PopupMenu(context, view.findViewById(R.id.editorMore));
        if (editor.getProfiles().canChoose()) {
            addItem(menu, context.getString(R.string.layout_editor_choose_layout, editor.getProfiles().getAppName()), this::chooseLayout);
        }
        addItem(menu, context.getString(R.string.layout_editor_copy), editor::copyLayout);
        addItem(menu, context.getString(R.string.layout_editor_paste), editor::pasteLayout);
        addItem(menu, context.getString(R.string.layout_editor_import), editor::importFile);
        addItem(menu, context.getString(R.string.layout_editor_remove_all), editor::removeAll);
        addItem(menu, context.getString(R.string.layout_editor_restore), editor::restoreOriginal);
        menu.show();
    }

    private static void addItem(PopupMenu menu, String text, Runnable action) {
        menu.getMenu().add(text).setOnMenuItemClickListener(item -> {
            action.run();
            return true;
        });
    }

    private void moveTo(float translationX, float translationY) {
        view.setTranslationX(limit(translationX, view.getLeft(), view.getWidth(), parent.getWidth()));
        view.setTranslationY(limit(translationY, view.getTop(), view.getHeight(), parent.getHeight()));
    }

    private float limit(float translation, int start, int length, int available) {
        float min = margin - start;
        float max = available - margin - length - start;
        return Math.max(min, Math.min(max, translation));
    }

    private final class DragListener implements View.OnTouchListener {
        private float startX;
        private float startY;

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = event.getRawX() - view.getTranslationX();
                startY = event.getRawY() - view.getTranslationY();
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                moveTo(event.getRawX() - startX, event.getRawY() - startY);
            }
            return true;
        }
    }
}
