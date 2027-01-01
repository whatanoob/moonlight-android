package com.limelight.binding.input.virtual_controller.keyboard;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Makes a button repeat a change to the layout while it is held. All of it is one step to undo. */
final class RepeatingButton implements View.OnTouchListener, Runnable {
    private static final int INTERVAL = 70;

    private final View view;
    private final LayoutEditor editor;
    private final Runnable action;

    RepeatingButton(View view, LayoutEditor editor, Runnable action) {
        this.view = view;
        this.editor = editor;
        this.action = action;

        view.setOnTouchListener(this);
        // Used by accessibility services
        view.setOnClickListener(v -> {
            action.run();
            editor.endChange();
        });
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                view.setPressed(true);
                action.run();
                view.postDelayed(this, ViewConfiguration.getLongPressTimeout());
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                view.setPressed(false);
                view.removeCallbacks(this);
                editor.endChange();
                break;
        }
        return true;
    }

    @Override
    public void run() {
        if (view.isPressed() && view.isAttachedToWindow()) {
            action.run();
            view.postDelayed(this, INTERVAL);
        }
    }
}
