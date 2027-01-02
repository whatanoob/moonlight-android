package com.limelight.binding.input.controls;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import com.limelight.R;

/** Mixes a color, or takes one as text. */
final class ColorDialog {
    interface OnColor {
        void onColor(int rgb);
    }

    private static final int[] CHANNEL_COLORS = {0xFFF87171, 0xFF4ADE80, 0xFF60A5FA};
    private static final int[] CHANNEL_NAMES = {R.string.color_red, R.string.color_green, R.string.color_blue};

    private final SeekBar[] channels = new SeekBar[3];
    private final EditText text;
    private final GradientDrawable preview = new GradientDrawable();
    private int color;
    private boolean updating;

    private ColorDialog(Context context, int title, int initial, OnColor onColor) {
        float density = context.getResources().getDisplayMetrics().density;
        int padding = Math.round(20 * density);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding / 2, padding, 0);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        View sample = new View(context);
        preview.setCornerRadius(10 * density);
        sample.setBackground(preview);
        header.addView(sample, new LinearLayout.LayoutParams(Math.round(56 * density), Math.round(36 * density)));
        text = new EditText(context);
        text.setSingleLine();
        text.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        text.setContentDescription(context.getString(R.string.color_code));
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        textParams.setMarginStart(padding / 2);
        header.addView(text, textParams);
        content.addView(header);

        for (int i = 0; i < channels.length; i++) {
            SeekBar bar = new SeekBar(context);
            bar.setMax(255);
            bar.setContentDescription(context.getString(CHANNEL_NAMES[i]));
            bar.setProgressTintList(ColorStateList.valueOf(CHANNEL_COLORS[i]));
            bar.setThumbTintList(ColorStateList.valueOf(CHANNEL_COLORS[i]));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        setColor(channels[0].getProgress() << 16 | channels[1].getProgress() << 8 | channels[2].getProgress());
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            channels[i] = bar;
            content.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.round(44 * density)));
        }
        text.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int typed = Control.parseColor(s.toString(), -1);
                if (!updating && typed != -1) {
                    color = typed;
                    showColor();
                }
            }
        });
        setColor(initial);

        new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(content)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> onColor.onColor(color))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    static void show(Context context, int title, int initial, OnColor onColor) {
        new ColorDialog(context, title, initial, onColor);
    }

    private void setColor(int rgb) {
        color = rgb & 0xFFFFFF;
        updating = true;
        text.setText(Control.formatColor(color));
        updating = false;
        showColor();
    }

    private void showColor() {
        preview.setColor(color | 0xFF000000);
        for (int i = 0; i < channels.length; i++) {
            channels[i].setProgress(color >> (16 - 8 * i) & 0xFF);
        }
    }
}
