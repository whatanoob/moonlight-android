package com.limelight.binding.input.virtual_controller.keyboard;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;

import com.limelight.R;

import java.util.Locale;

/**
 * A value in the toolbar of the layout editor. It can be changed with a slider, with buttons for
 * small steps, or by typing it.
 */
abstract class EditorSlider {
    private static final int SLIDER_STEPS = 1000;

    protected final LayoutEditor editor;
    protected final View view;
    private final String name;
    private final SeekBar bar;
    private final TextView valueText;

    private float value;
    private boolean sliding;

    private EditorSlider(LayoutEditor editor, View view, int name) {
        this.editor = editor;
        this.view = view;
        this.name = view.getContext().getString(name);

        ((TextView) view.findViewById(R.id.sliderLabel)).setText(name);

        bar = view.findViewById(R.id.sliderBar);
        bar.setMax(SLIDER_STEPS);
        bar.setContentDescription(this.name);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                sliding = true;
                editor.beginChange();
            }

            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                onSlide(toValue(progress / (float) SLIDER_STEPS));
                // Accessibility services change the value without touching the slider
                if (!sliding) {
                    editor.endChange();
                }
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                sliding = false;
                editor.endChange();
            }
        });

        new RepeatingButton(view.findViewById(R.id.sliderLess), editor, () -> onStep(-1));
        new RepeatingButton(view.findViewById(R.id.sliderMore), editor, () -> onStep(1));

        valueText = view.findViewById(R.id.sliderValue);
        valueText.setOnClickListener(v -> showInput());
    }

    protected void setUpStepButton(int id, int icon, int rotation, int description) {
        ImageButton button = view.findViewById(id);
        button.setImageResource(icon);
        button.setRotation(rotation);
        button.setContentDescription(view.getContext().getString(description));
    }

    void hideLabel() {
        view.findViewById(R.id.sliderLabel).setVisibility(View.GONE);
    }

    void setValue(float value) {
        this.value = value;
        valueText.setText(format(value));
        if (!sliding) {
            bar.setProgress(Math.round(toFraction(value) * SLIDER_STEPS));
        }
    }

    float getValue() {
        return value;
    }

    private void showInput() {
        Context context = view.getContext();
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        input.setSingleLine();
        input.setSelectAllOnFocus(true);
        input.setText(toInput(value));

        int padding = Math.round(20 * context.getResources().getDisplayMetrics().density);
        FrameLayout frame = new FrameLayout(context);
        frame.setPadding(padding, padding / 2, padding, 0);
        frame.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(name + " (" + getUnit() + ")")
                .setView(frame)
                .setPositiveButton(android.R.string.ok, (d, which) -> onInput(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        input.setOnEditorActionListener((v, action, event) -> {
            onInput(input.getText().toString());
            dialog.dismiss();
            return true;
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        input.requestFocus();
    }

    private void onInput(String text) {
        try {
            float number = Float.parseFloat(text.trim().replace(',', '.'));
            // The stream can be gone or minimized by now
            if (editor.isOpen()) {
                onTyped(number);
                editor.endChange();
            }
        } catch (NumberFormatException e) {
            // Keep the current value
        }
    }

    /** @return the place of a value on the slider, from 0 to 1 */
    abstract float toFraction(float value);

    abstract float toValue(float fraction);

    abstract String format(float value);

    /** @return the number to start with when typing a value */
    abstract String toInput(float value);

    /** @return what a typed number stands for */
    abstract String getUnit();

    abstract void onSlide(float value);

    abstract void onStep(int direction);

    abstract void onTyped(float number);

    /** A size relative to the default one, which is in the middle of the slider. */
    abstract static class Scale extends EditorSlider {
        private static final float MIN = 0.25f;
        private static final float MAX = 4;
        // Big enough to make it easy to give several buttons the same size
        private static final float STEP = 0.05f;

        Scale(LayoutEditor editor, View view, int name) {
            super(editor, view, name);
            setUpStepButton(R.id.sliderLess, R.drawable.ic_editor_remove, 0, R.string.layout_editor_smaller);
            setUpStepButton(R.id.sliderMore, R.drawable.ic_editor_add, 0, R.string.layout_editor_bigger);
        }

        abstract void onChange(float scale);

        @Override
        float toFraction(float value) {
            float fraction = (float) (Math.log(value / MIN) / Math.log(MAX / MIN));
            return Math.max(0, Math.min(1, fraction));
        }

        @Override
        float toValue(float fraction) {
            return Math.round(MIN * Math.pow(MAX / MIN, fraction) / STEP) * STEP;
        }

        @Override
        String format(float value) {
            return String.format(Locale.getDefault(), "%.2f×", value);
        }

        @Override
        String toInput(float value) {
            return String.format(Locale.ROOT, "%.2f", value);
        }

        @Override
        String getUnit() {
            return "×";
        }

        @Override
        void onSlide(float value) {
            onChange(value);
        }

        @Override
        void onStep(int direction) {
            onChange(getNextStep(getValue(), direction));
        }

        @Override
        void onTyped(float number) {
            onChange(number);
        }

        /** @return the next multiple of the step, also from a value in between */
        static float getNextStep(float value, int direction) {
            double steps = value / STEP;
            return (float) (direction > 0 ? Math.floor(steps + 1.01) : Math.ceil(steps - 1.01)) * STEP;
        }
    }

    /** A position on the screen, as a percentage of its width or height. */
    abstract static class Position extends EditorSlider {
        Position(LayoutEditor editor, View view, boolean horizontal) {
            super(editor, view, horizontal ? R.string.layout_editor_x : R.string.layout_editor_y);
            view.findViewById(R.id.sliderMiddle).setVisibility(View.GONE);
            // The icon points down
            setUpStepButton(R.id.sliderLess, R.drawable.ic_editor_arrow, horizontal ? 90 : 180,
                    horizontal ? R.string.layout_editor_move_left : R.string.layout_editor_move_up);
            setUpStepButton(R.id.sliderMore, R.drawable.ic_editor_arrow, horizontal ? -90 : 0,
                    horizontal ? R.string.layout_editor_move_right : R.string.layout_editor_move_down);
        }

        static String toPercent(float value) {
            return String.format(Locale.getDefault(), "%.1f%%", value * 100);
        }

        @Override
        float toFraction(float value) {
            return Math.max(0, Math.min(1, value));
        }

        @Override
        float toValue(float fraction) {
            return fraction;
        }

        @Override
        String format(float value) {
            return toPercent(value);
        }

        @Override
        String toInput(float value) {
            return String.format(Locale.ROOT, "%.1f", value * 100);
        }

        @Override
        String getUnit() {
            return "%";
        }
    }
}
