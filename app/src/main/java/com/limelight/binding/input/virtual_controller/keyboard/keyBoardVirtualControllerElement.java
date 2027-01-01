/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import org.json.JSONException;
import org.json.JSONObject;

public abstract class keyBoardVirtualControllerElement extends View {
    protected static boolean _PRINT_DEBUG_INFORMATION = false;

    public static final int EID_DPAD = 1;
    public static final int EID_LT = 2;
    public static final int EID_RT = 3;
    public static final int EID_LB = 4;
    public static final int EID_RB = 5;
    public static final int EID_A = 6;
    public static final int EID_B = 7;
    public static final int EID_X = 8;
    public static final int EID_Y = 9;
    public static final int EID_BACK = 10;
    public static final int EID_START = 11;
    public static final int EID_LS = 12;
    public static final int EID_RS = 13;
    public static final int EID_LSB = 14;
    public static final int EID_RSB = 15;

    protected KeyBoardController virtualController;
    protected final String elementId;

    private int normalColor = 0xF0888888;
    protected int pressedColor = 0xA3DCDCDE;

    public boolean enabled = true;
    public boolean hidden = false;

    // Null while only the pixels are known, as in the default layout and in ones saved by older versions
    private ButtonLayout layout;
    // Default size of this element, compared to the one of a button
    private float defaultSizeFactor = 1;
    private String displayName;

    protected keyBoardVirtualControllerElement(KeyBoardController controller, Context context, String elementId) {
        super(context);

        this.virtualController = controller;
        this.elementId = elementId;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        onElementDraw(canvas);

        super.onDraw(canvas);
    }

    /*
    protected void actionShowNormalColorChooser() {
        AmbilWarnaDialog colorDialog = new AmbilWarnaDialog(getContext(), normalColor, true, new AmbilWarnaDialog.OnAmbilWarnaListener() {
            @Override
            public void onCancel(AmbilWarnaDialog dialog)
            {}

            @Override
            public void onOk(AmbilWarnaDialog dialog, int color) {
                normalColor = color;
                invalidate();
            }
        });
        colorDialog.show();
    }

    protected void actionShowPressedColorChooser() {
        AmbilWarnaDialog colorDialog = new AmbilWarnaDialog(getContext(), normalColor, true, new AmbilWarnaDialog.OnAmbilWarnaListener() {
            @Override
            public void onCancel(AmbilWarnaDialog dialog) {
            }

            @Override
            public void onOk(AmbilWarnaDialog dialog, int color) {
                pressedColor = color;
                invalidate();
            }
        });
        colorDialog.show();
    }
    */

    protected int getDefaultColor() {
        // Buttons can be set to be almost invisible, which would make them hard to edit
        return virtualController.isEditing() ? normalColor | 0xFF000000 : normalColor;
    }

    protected int getDefaultStrokeWidth() {
        DisplayMetrics screen = getResources().getDisplayMetrics();
        return (int)(Math.min(screen.widthPixels, screen.heightPixels)*0.004f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Ignore secondary touches on controls
        //
        // NB: We can get an additional pointer down if the user touches a non-StreamView area
        // while also touching an OSC control, even if that pointer down doesn't correspond to
        // an area of the OSC control.
        if (event.getActionIndex() != 0) {
            return true;
        }

        return onElementTouchEvent(event);
    }

    abstract protected void onElementDraw(Canvas canvas);

    abstract public boolean onElementTouchEvent(MotionEvent event);

    protected static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
//            System.out.println(text);
        }
    }

    public void setColors(int normalColor, int pressedColor) {
        this.normalColor = normalColor;
        this.pressedColor = pressedColor;

        invalidate();
    }


    public void setOpacity(int opacity) {
        int hexOpacity = opacity * 255 / 100;
        this.normalColor = (hexOpacity << 24) | (normalColor & 0x00FFFFFF);
        this.pressedColor = (hexOpacity << 24) | (pressedColor & 0x00FFFFFF);

        invalidate();
    }

    protected final float getPercent(float value, float percent) {
        return value / 100 * percent;
    }

    protected final int getCorrectWidth() {
        return getWidth() > getHeight() ? getHeight() : getWidth();
    }


    /** Sets how big this element is by default, compared to a button. */
    void setDefaultSizeFactor(float factor) {
        defaultSizeFactor = factor;
    }

    /** @return the size in pixels that is a scale of 1 for this element */
    float getDefaultSize() {
        return virtualController.getDefaultButtonSize() * defaultSizeFactor;
    }

    void setDisplayName(String name) {
        displayName = name;
    }

    /** @return the name shown for this element in the layout editor */
    public String getDisplayName() {
        return displayName != null ? displayName : elementId;
    }

    public boolean isShownInLayout() {
        return enabled && !hidden;
    }

    public ButtonLayout getButtonLayout() {
        if (layout != null) {
            return layout;
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) getLayoutParams();
        return ButtonLayout.fromPixels(params.leftMargin, params.topMargin, params.width, params.height,
                isShownInLayout(), virtualController.getScreenWidth(), virtualController.getScreenHeight(),
                getDefaultSize());
    }

    public void setButtonLayout(ButtonLayout layout) {
        this.layout = layout;
        enabled = enabled || layout.visible;
        hidden = !layout.visible;
        setVisibility(isShownInLayout() ? VISIBLE : GONE);
        updatePosition();
    }

    /** Places the element on the screen. Needed again whenever the size of the screen changes. */
    void updatePosition() {
        if (layout == null) {
            return;
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) getLayoutParams();
        float defaultSize = getDefaultSize();
        params.width = layout.getWidth(defaultSize);
        params.height = layout.getHeight(defaultSize);
        params.leftMargin = layout.getLeft(virtualController.getScreenWidth(), defaultSize);
        params.topMargin = layout.getTop(virtualController.getScreenHeight(), defaultSize);
        params.rightMargin = 0;
        params.bottomMargin = 0;
        requestLayout();
    }

    public JSONObject getConfiguration() throws JSONException {
        JSONObject configuration = new JSONObject();

        getButtonLayout().writeTo(configuration);

        // Older versions only know these, and need the same screen resolution to use them
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) getLayoutParams();
        configuration.put("LEFT", layoutParams.leftMargin);
        configuration.put("TOP", layoutParams.topMargin);
        configuration.put("WIDTH", layoutParams.width);
        configuration.put("HEIGHT", layoutParams.height);
        configuration.put("ENABLED", enabled);
        configuration.put("HIDDEN", hidden);
        return configuration;
    }

    public void loadConfiguration(JSONObject configuration) throws JSONException {
        enabled = configuration.optBoolean("ENABLED", true);
        hidden = configuration.optBoolean("HIDDEN", false);

        layout = ButtonLayout.fromJson(configuration, isShownInLayout());
        if (layout != null) {
            updatePosition();
        } else {
            FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) getLayoutParams();
            layoutParams.leftMargin = configuration.getInt("LEFT");
            layoutParams.topMargin = configuration.getInt("TOP");
            layoutParams.width = configuration.getInt("WIDTH");
            layoutParams.height = configuration.getInt("HEIGHT");
        }

        setVisibility(isShownInLayout() ? VISIBLE : GONE);
        requestLayout();
    }

}
