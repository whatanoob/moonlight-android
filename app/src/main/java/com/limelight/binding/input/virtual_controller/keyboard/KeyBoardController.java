/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.Game;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.nvstream.NvConnection;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class KeyBoardController {

    public boolean shown = false;

    private static final boolean _PRINT_DEBUG_INFORMATION = false;

    private final NvConnection conn;
    private final Context context;
    private final Handler handler;

    private FrameLayout frame_layout = null;

    private Map<Integer, Runnable> keyEventRunnableMap = new HashMap<>();

    private Button buttonConfigure = null;
    private final LayoutProfiles profiles;
    private LayoutEditor editor;

    private Vibrator vibrator;
    private List<keyBoardVirtualControllerElement> elements = new ArrayList<>();

    public KeyBoardController(final NvConnection conn, FrameLayout layout, final Context context, LayoutProfiles profiles) {
        this.conn = conn;
        this.frame_layout = layout;
        this.context = context;
        this.profiles = profiles;
        this.handler = new Handler(Looper.getMainLooper());

        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);

        // Configure button
        buttonConfigure = new Button(context);
        buttonConfigure.setAlpha(0.5f);
        buttonConfigure.setFocusable(false);
        buttonConfigure.setBackgroundResource(R.drawable.ic_keyboard_setting);

        // Add long click listener for moving the configure button
        buttonConfigure.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                Toast.makeText(context, context.getString(R.string.keyboard_configure_movable), Toast.LENGTH_SHORT).show();
                buttonConfigure.setTag("movable");
                vibrator.vibrate(100); // Give haptic feedback
                return true;
            }
        });

        // Add touch listener for moving
        buttonConfigure.setOnTouchListener(new View.OnTouchListener() {
            private float dX, dY;
            private float lastTouchX, lastTouchY;
            private boolean isMoving = false;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if ("movable".equals(view.getTag())) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            dX = view.getX() - event.getRawX();
                            dY = view.getY() - event.getRawY();
                            lastTouchX = event.getRawX();
                            lastTouchY = event.getRawY();
                            isMoving = false;
                            break;

                        case MotionEvent.ACTION_MOVE:
                            float newX = event.getRawX() + dX;
                            float newY = event.getRawY() + dY;
                            
                            // Check if actually moving (to differentiate from simple touch)
                            if (Math.abs(event.getRawX() - lastTouchX) > 5 || 
                                Math.abs(event.getRawY() - lastTouchY) > 5) {
                                isMoving = true;
                            }
                            
                            if (isMoving) {
                                // Keep button within screen bounds
                                newX = Math.max(0, Math.min(newX, frame_layout.getWidth() - view.getWidth()));
                                newY = Math.max(0, Math.min(newY, frame_layout.getHeight() - view.getHeight()));
                                
                                view.setX(newX);
                                view.setY(newY);
                            }
                            break;

                        case MotionEvent.ACTION_UP:
                            view.setTag(null);
                            if (!isMoving) {
                                // If not moving, trigger the click event
                                view.performClick();
                            }
                            break;
                    }
                    return true;
                }
                return false;
            }
        });

        buttonConfigure.setOnClickListener(v -> openEditor());

        layout.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                // A layout can't be changed from within a layout pass
                handler.post(this::onScreenSizeChanged);
            }
        });

        refreshLayout();
    }

    Handler getHandler() {
        return handler;
    }

    public void hide(boolean temporary) {
        closeEditor();

        for (keyBoardVirtualControllerElement element : elements) {
            element.setVisibility(View.GONE);
        }

        buttonConfigure.setVisibility(View.GONE);
        if (!temporary) {
            shown = false;
        }
    }

    public void hide() {
        hide(false);
    }

    public void show() {
        for (keyBoardVirtualControllerElement element : elements) {
            element.setVisibility(element.isShownInLayout() ? View.VISIBLE : View.GONE);
        }
        shown = true;
        updateConfigureButton();
    }

    void updateConfigureButton() {
        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);
        // Without the back menu, this button is the only way to open the editor
        boolean wanted = config.showLayoutGear || !config.enableBackMenu;
        buttonConfigure.setVisibility(shown && wanted && !isEditing() ? View.VISIBLE : View.GONE);
    }

    public void toggleVisibility() {
        if (shown) {
            hide();
        } else {
            show();
        }
    }

    public void openEditor() {
        if (editor == null) {
            editor = new LayoutEditor(context, frame_layout, this);
        }
        show();
        editor.open();
        updateConfigureButton();
    }

    public void closeEditor() {
        if (isEditing()) {
            editor.close();
            updateConfigureButton();
        }
    }

    public boolean isEditing() {
        return editor != null && editor.isOpen();
    }

    LayoutProfiles getProfiles() {
        return profiles;
    }

    int getScreenWidth() {
        // The view has no size until it was laid out for the first time
        int width = frame_layout.getWidth();
        return width > 0 ? width : context.getResources().getDisplayMetrics().widthPixels;
    }

    int getScreenHeight() {
        int height = frame_layout.getHeight();
        return height > 0 ? height : context.getResources().getDisplayMetrics().heightPixels;
    }

    int getDefaultButtonSize() {
        return KeyBoardControllerConfigurationLoader.getDefaultButtonSize(context.getResources().getDisplayMetrics());
    }

    private void onScreenSizeChanged() {
        for (keyBoardVirtualControllerElement element : elements) {
            element.updatePosition();
        }
        if (isEditing()) {
            editor.onScreenSizeChanged();
        }
    }

    public void removeElements() {
        for (keyBoardVirtualControllerElement element : elements) {
            frame_layout.removeView(element);
        }
        elements.clear();

        frame_layout.removeView(buttonConfigure);
    }

    public void setOpacity(int opacity) {
        for (keyBoardVirtualControllerElement element : elements) {
            element.setOpacity(opacity);
        }
    }

    public void addElement(keyBoardVirtualControllerElement element, int x, int y, int width, int height) {
        elements.add(element);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, height);
        layoutParams.setMargins(x, y, 0, 0);

        frame_layout.addView(element, layoutParams);
    }

    public List<keyBoardVirtualControllerElement> getElements() {
        return elements;
    }

    private static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
            LimeLog.info("VirtualController: " + text);
        }
    }

    public void refreshLayout() {
        removeElements();

        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int buttonSize = (int) (screen.heightPixels * 0.06f);

        // Configure button at original position
        FrameLayout.LayoutParams configParams = new FrameLayout.LayoutParams(buttonSize, buttonSize);
        configParams.leftMargin = 20 + buttonSize;
        configParams.topMargin = 15;
        frame_layout.addView(buttonConfigure, configParams);

        // Apply default layout
        KeyBoardControllerConfigurationLoader.createDefaultLayout(this, context, conn);
        KeyBoardControllerConfigurationLoader.loadFromPreferences(this, context);
        updateZoomKeys();
        if (!shown) {
            // The new buttons start out visible
            hide();
        } else if (isEditing()) {
            editor.onButtonsReplaced();
        }
    }

    // Keeps the zoom key whose view is shown highlighted
    public void updateZoomKeys() {
        String activeKey = ((Game) context).getActiveZoomKey();
        for (keyBoardVirtualControllerElement element : elements) {
            if (element instanceof KeyBoardDigitalButton && ((KeyBoardDigitalButton) element).isZoomKey()) {
                ((KeyBoardDigitalButton) element).setSticky(element.elementId.equals(activeKey));
            }
        }
    }

    public void sendKeyEvent(KeyEvent keyEvent) {
        if (Game.instance == null || !Game.instance.connected) {
            return;
        }
        //1-鼠标 0-按键 2-摇杆 3-十字键
        if (keyEvent.getSource() == 1) {
            Game.instance.mouseButtonEvent(keyEvent.getKeyCode(), KeyEvent.ACTION_DOWN == keyEvent.getAction());
        } else {
            Game.instance.onKey(null, keyEvent.getKeyCode(), keyEvent);
        }

        if (keyEvent.getSource() != 2) {
            vibrate(keyEvent.getAction());
        }
    }

    public void sendMouseMove(int x,int y){
        if (Game.instance == null || !Game.instance.connected) {
            return;
        }
        Game.instance.mouseMove(x,y);
    }

    public void vibrate(int action) {
        if (PreferenceConfiguration.readPreferences(context).enableKeyboardVibrate && vibrator.hasVibrator()) {
            switch (action) {
                case KeyEvent.ACTION_DOWN:
                    frame_layout.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    break;
                case KeyEvent.ACTION_UP:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        frame_layout.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE);
                    } else {
                        frame_layout.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    }
                    break;
                default:
                    frame_layout.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
        }
    }
}
