package com.limelight.binding.input.controls;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.limelight.R;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The controls on top of the stream: buttons, sticks and touchpads for the keyboard, mouse and gamepad. */
public final class OnScreenControls {
    /** What the controls need from the stream. */
    public interface Host extends ControlInput.Output {
        void onZoomKeyTapped(String id);

        void onZoomKeyHeld(String id);

        /** @return the zoom key whose view is shown, or null */
        String getActiveZoomKey();

        /** Called when other controls are on the screen than before. */
        void onControlsChanged();
    }

    private final Activity activity;
    private final FrameLayout screen;
    private final Host host;
    private final PreferenceConfiguration config;
    private final LayoutProfiles profiles;
    private final ControlInput input;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ImageView gear;

    private List<Control> controls = Collections.emptyList();
    private final List<ControlView> views = new ArrayList<>();
    private LayoutEditor editor;
    private boolean shown;
    private boolean gamepadConnected;

    public OnScreenControls(Activity activity, FrameLayout screen, Host host, PreferenceConfiguration config, LayoutProfiles profiles) {
        this.activity = activity;
        this.screen = screen;
        this.host = host;
        this.config = config;
        this.profiles = profiles;
        input = new ControlInput(host);

        gear = new ImageView(activity);
        gear.setImageResource(R.drawable.ic_keyboard_setting);
        gear.setAlpha(0.5f);
        gear.setContentDescription(activity.getString(R.string.game_menu_edit_layout));
        gear.setVisibility(View.GONE);
        gear.setOnClickListener(v -> openEditor());
        float density = activity.getResources().getDisplayMetrics().density;
        int size = Math.round(28 * density);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
        params.leftMargin = size;
        params.topMargin = Math.round(6 * density);
        screen.addView(gear, params);

        screen.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                // A layout can't be changed from within a layout pass
                handler.post(this::onScreenSizeChanged);
            }
        });
        load();
    }

    /** Shows the layout that is saved for this app. */
    public void load() {
        setControls(LayoutStore.load(activity, profiles.getActive()));
        if (isEditing()) {
            editor.onControlsReplaced();
        }
    }

    public void show() {
        shown = true;
        update();
    }

    public void hide() {
        closeEditor();
        shown = false;
        update();
    }

    /** Hides the controls for a while, like in a small window. */
    public void setSuspended(boolean suspended) {
        if (suspended) {
            closeEditor();
        }
        for (ControlView view : views) {
            view.setVisibility(!suspended && isVisible(view.getControl()) ? View.VISIBLE : View.GONE);
        }
        if (suspended) {
            input.releaseAll();
            gear.setVisibility(View.GONE);
        } else {
            updateGear();
        }
    }

    public boolean isShown() {
        return shown;
    }

    /** Hides what a real gamepad can do, while the setting for that is on. */
    public void setGamepadConnected(boolean connected) {
        gamepadConnected = connected;
        update();
    }

    /** @return whether any of the controls is for the gamepad */
    public boolean usesGamepad() {
        for (Control control : controls) {
            if (control.usesGamepad()) {
                return true;
            }
        }
        return false;
    }

    private boolean isVisible(Control control) {
        return shown && (isEditing() || !(gamepadConnected && config.hideOSCWhenHasGamepad && control.isOnlyGamepad()));
    }

    private void update() {
        for (ControlView view : views) {
            boolean visible = isVisible(view.getControl());
            if (!visible) {
                view.cancelTouch();
            }
            view.setVisibility(visible ? View.VISIBLE : View.GONE);
            view.invalidate();
        }
        updateGear();
        host.onControlsChanged();
    }

    private void updateGear() {
        // Without the back menu, this button is the only way to open the editor
        boolean wanted = config.showLayoutGear || !config.enableBackMenu;
        gear.setVisibility(shown && wanted && !isEditing() ? View.VISIBLE : View.GONE);
    }

    /** Releases everything that is held, because the stream ends or something else takes over. */
    public void releaseAll() {
        for (ControlView view : views) {
            view.cancelTouch();
        }
        input.releaseAll();
    }

    // ---- Editing

    public void openEditor() {
        if (isEditing()) {
            return;
        }
        releaseAll();
        if (editor == null) {
            editor = new LayoutEditor(activity, screen, this);
        }
        shown = true;
        editor.open();
        update();
    }

    public void closeEditor() {
        if (isEditing()) {
            editor.close();
            update();
        }
    }

    public boolean isEditing() {
        return editor != null && editor.isOpen();
    }

    public LayoutProfiles getProfiles() {
        return profiles;
    }

    List<Control> getControls() {
        return controls;
    }

    List<ControlView> getViews() {
        return views;
    }

    /** Shows other controls. Views are kept for the ones that were there before. */
    void setControls(List<Control> controls) {
        Map<String, ControlView> known = new HashMap<>();
        for (ControlView view : views) {
            known.put(view.getControl().id, view);
        }
        boolean added = false;
        views.clear();
        for (Control control : controls) {
            ControlView view = known.remove(control.id);
            if (view == null) {
                view = new ControlView(activity, this, control);
                screen.addView(view, new FrameLayout.LayoutParams(0, 0));
                added = true;
                view.updatePosition();
            } else if (view.getControl() != control) {
                view.setControl(control);
                view.updatePosition();
            }
            view.setVisibility(isVisible(control) ? View.VISIBLE : View.GONE);
            views.add(view);
        }
        for (ControlView view : known.values()) {
            screen.removeView(view);
        }
        this.controls = Collections.unmodifiableList(new ArrayList<>(controls));
        if (added || !known.isEmpty()) {
            updateZoomKeys();
            host.onControlsChanged();
        }
    }

    void save() {
        LayoutStore.save(activity, profiles.getActive(), controls);
    }

    private void onScreenSizeChanged() {
        for (ControlView view : views) {
            view.updatePosition();
        }
        if (isEditing()) {
            editor.onScreenSizeChanged();
        }
    }

    // ---- For the controls

    ControlInput getInput() {
        return input;
    }

    void slide(ControlView from, float x, float y) {
        for (ControlView view : views) {
            if (view != from && view.getVisibility() == View.VISIBLE) {
                view.onSlide(from, x, y);
            }
        }
    }

    void onZoomKeyTapped(String id) {
        host.onZoomKeyTapped(id);
    }

    void onZoomKeyHeld(String id) {
        host.onZoomKeyHeld(id);
    }

    /** Keeps the zoom key whose view is shown highlighted. */
    public void updateZoomKeys() {
        String active = host.getActiveZoomKey();
        for (ControlView view : views) {
            if (view.getControl().isZoomKey()) {
                view.setZoomShown(view.getControl().id.equals(active));
            }
        }
    }

    /** @return the IDs of the zoom keys in the layout */
    public List<String> getZoomKeys() {
        List<String> ids = new ArrayList<>();
        for (Control control : controls) {
            if (control.isZoomKey()) {
                ids.add(control.id);
            }
        }
        return ids;
    }

    void vibrate(boolean down) {
        if (!config.enableKeyboardVibrate) {
            return;
        }
        screen.performHapticFeedback(!down && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                ? HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
                : HapticFeedbackConstants.VIRTUAL_KEY);
    }

    int getDefaultOpacity() {
        return config.oscOpacity;
    }

    float getTouchpadSpeedX() {
        return config.touchPadSensitivity / 100f;
    }

    float getTouchpadSpeedY() {
        return config.touchPadYSensitity / 100f;
    }

    int getScreenWidth() {
        // The view has no size until it was laid out for the first time
        int width = screen.getWidth();
        return width > 0 ? width : activity.getResources().getDisplayMetrics().widthPixels;
    }

    int getScreenHeight() {
        int height = screen.getHeight();
        return height > 0 ? height : activity.getResources().getDisplayMetrics().heightPixels;
    }

    /** @return the size of a button that was not resized, which doesn't depend on how the screen is rotated */
    int getDefaultButtonSize() {
        return Layouts.getButtonSize(activity.getResources().getDisplayMetrics());
    }
}
