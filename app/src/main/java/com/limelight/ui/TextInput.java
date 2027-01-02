package com.limelight.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;

/** Asks for a line of text. */
public final class TextInput {
    public interface OnText {
        void onText(String text);
    }

    private TextInput() {
    }

    /** @param hint shown while there is no text */
    public static void show(Context context, String title, String text, String hint, OnText onText) {
        show(context, title, text, hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, onText);
    }

    /** @param type one of the constants of InputType */
    public static void show(Context context, String title, String text, String hint, int type, OnText onText) {
        EditText input = new EditText(context);
        input.setInputType(type);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        input.setSingleLine();
        input.setSelectAllOnFocus(true);
        input.setText(text);
        input.setHint(hint);

        int padding = Math.round(20 * context.getResources().getDisplayMetrics().density);
        FrameLayout frame = new FrameLayout(context);
        frame.setPadding(padding, padding / 2, padding, 0);
        frame.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(frame)
                .setPositiveButton(android.R.string.ok, (d, which) -> onText.onText(input.getText().toString().trim()))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        input.setOnEditorActionListener((v, action, event) -> {
            onText.onText(input.getText().toString().trim());
            dialog.dismiss();
            return true;
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        input.requestFocus();
    }
}
