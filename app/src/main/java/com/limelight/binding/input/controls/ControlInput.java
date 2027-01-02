package com.limelight.binding.input.controls;

import android.os.Handler;
import android.os.Looper;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns what the on-screen controls do into input for the PC. Several controls can hold the same
 * key, which is released with the last one of them.
 */
public final class ControlInput {
    /** Where the input goes. */
    public interface Output {
        void key(short code, boolean down, byte modifiers);

        void mouseButton(int button, boolean down);

        void mouseMove(int x, int y);

        void scroll(int clicks, boolean horizontal);

        /** @param buttons flags of ControllerPacket. Sticks go from -1 to 1, right and up, and triggers from 0 to 1. */
        void gamepad(int buttons, float leftX, float leftY, float rightX, float rightY, float leftTrigger, float rightTrigger);

        void app(Binding action);
    }

    private static final int PRESS_LENGTH = 50;
    private static final int SCROLL_DELAY = 350;
    private static final int SCROLL_INTERVAL = 80;
    private static final int MOVE_INTERVAL = 10;
    // At full tilt, in pixels per second
    private static final int MOVE_SPEED = 1100;
    // Packets can be dropped when they follow each other closely, which would leave a stick tilted
    private static final int[] GAMEPAD_REPEATS = {25, 50, 75};

    private final Output output;
    private final Handler handler = new Handler(Looper.getMainLooper());
    // How far every held binding is pressed, by who holds it
    private final Map<Binding, Map<Object, Float>> held = new EnumMap<>(Binding.class);
    private byte modifiers;
    private boolean gamepadChanged;
    private boolean moving;
    private float moveRestX;
    private float moveRestY;

    private final Runnable repeatGamepad = this::sendGamepad;
    private final Runnable repeatScroll = this::scrollAgain;
    private final Runnable repeatMove = this::moveMouse;

    public ControlInput(Output output) {
        this.output = output;
    }

    /** Presses or releases a binding. Call {@link #flush} after the last one that belongs together. */
    void set(Object source, Binding binding, float value) {
        float before = getValue(binding);
        Map<Object, Float> sources = held.get(binding);
        if (value > 0) {
            if (sources == null) {
                sources = new HashMap<>();
                held.put(binding, sources);
            }
            sources.put(source, value);
        } else if (sources != null) {
            sources.remove(source);
            if (sources.isEmpty()) {
                held.remove(binding);
            }
        }
        float after = getValue(binding);
        if (before != after) {
            onChange(binding, before, after);
        }
    }

    void press(Object source, List<Binding> bindings) {
        for (Binding binding : bindings) {
            set(source, binding, 1);
        }
        flush();
    }

    void release(Object source, List<Binding> bindings) {
        for (int i = bindings.size() - 1; i >= 0; i--) {
            set(source, bindings.get(i), 0);
        }
        flush();
    }

    /** Presses bindings together, and releases them again right away. */
    public void pressBriefly(List<Binding> bindings) {
        Object source = new Object();
        press(source, bindings);
        handler.postDelayed(() -> release(source, bindings), PRESS_LENGTH);
    }

    /** Releases everything. */
    void releaseAll() {
        for (Binding binding : Binding.values()) {
            // Modifiers come last, like when a shortcut is released
            if (held.containsKey(binding) && binding.modifier == 0) {
                releaseFully(binding);
            }
        }
        for (Binding binding : Binding.values()) {
            if (held.containsKey(binding)) {
                releaseFully(binding);
            }
        }
        flush();
    }

    private void releaseFully(Binding binding) {
        float before = getValue(binding);
        held.remove(binding);
        onChange(binding, before, 0);
    }

    private float getValue(Binding binding) {
        Map<Object, Float> sources = held.get(binding);
        return sources == null ? 0 : Collections.max(sources.values());
    }

    private void onChange(Binding binding, float before, float after) {
        boolean down = after > 0;
        boolean toggled = (before > 0) != down;
        switch (binding.group) {
            case MOUSE_BUTTONS:
                if (toggled) {
                    output.mouseButton(binding.code, down);
                }
                break;
            case MOUSE_WHEEL:
                if (toggled && down) {
                    scroll(binding);
                    handler.removeCallbacks(repeatScroll);
                    handler.postDelayed(repeatScroll, SCROLL_DELAY);
                }
                break;
            case MOUSE_MOVE:
                if (!moving) {
                    moving = true;
                    handler.postDelayed(repeatMove, MOVE_INTERVAL);
                }
                break;
            case APP:
                if (toggled && down) {
                    output.app(binding);
                }
                break;
            default:
                if (binding.isGamepad()) {
                    gamepadChanged = true;
                } else if (toggled) {
                    sendKey(binding, down);
                }
                break;
        }
    }

    private void sendKey(Binding key, boolean down) {
        // A modifier doesn't count for itself
        if (!down) {
            modifiers = getModifiers();
        }
        output.key((short) (0x8000 | key.code), down, modifiers);
        modifiers = getModifiers();
    }

    private byte getModifiers() {
        int flags = 0;
        for (Binding binding : held.keySet()) {
            flags |= binding.modifier;
        }
        return (byte) flags;
    }

    // ---- Mouse

    private void scroll(Binding wheel) {
        boolean horizontal = Math.abs(wheel.code) == 2;
        output.scroll(horizontal ? wheel.code / 2 : wheel.code, horizontal);
    }

    private void scrollAgain() {
        boolean any = false;
        for (Binding binding : held.keySet()) {
            if (binding.group == Binding.Group.MOUSE_WHEEL) {
                scroll(binding);
                any = true;
            }
        }
        if (any) {
            handler.postDelayed(repeatScroll, SCROLL_INTERVAL);
        }
    }

    private void moveMouse() {
        float x = getValue(Binding.MOUSE_MOVE_RIGHT) - getValue(Binding.MOUSE_MOVE_LEFT);
        float y = getValue(Binding.MOUSE_MOVE_DOWN) - getValue(Binding.MOUSE_MOVE_UP);
        if (x == 0 && y == 0) {
            moving = false;
            moveRestX = moveRestY = 0;
            return;
        }
        moveMouse(x * MOVE_SPEED * MOVE_INTERVAL / 1000, y * MOVE_SPEED * MOVE_INTERVAL / 1000);
        handler.postDelayed(repeatMove, MOVE_INTERVAL);
    }

    /** Moves the mouse. Parts of a pixel are added to the next movement. */
    void moveMouse(float x, float y) {
        moveRestX += x;
        moveRestY += y;
        int pixelsX = (int) moveRestX;
        int pixelsY = (int) moveRestY;
        moveRestX -= pixelsX;
        moveRestY -= pixelsY;
        if (pixelsX != 0 || pixelsY != 0) {
            output.mouseMove(pixelsX, pixelsY);
        }
    }

    // ---- Gamepad

    void flush() {
        if (gamepadChanged) {
            gamepadChanged = false;
            handler.removeCallbacks(repeatGamepad);
            sendGamepad();
            for (int delay : GAMEPAD_REPEATS) {
                handler.postDelayed(repeatGamepad, delay);
            }
        }
    }

    private void sendGamepad() {
        int buttons = 0;
        for (Binding binding : held.keySet()) {
            if (binding.isGamepad()) {
                buttons |= binding.code;
            }
        }
        output.gamepad(buttons,
                getAxis(Binding.LEFT_STICK_LEFT, Binding.LEFT_STICK_RIGHT),
                getAxis(Binding.LEFT_STICK_DOWN, Binding.LEFT_STICK_UP),
                getAxis(Binding.RIGHT_STICK_LEFT, Binding.RIGHT_STICK_RIGHT),
                getAxis(Binding.RIGHT_STICK_DOWN, Binding.RIGHT_STICK_UP),
                Math.min(1, getValue(Binding.PAD_LT)),
                Math.min(1, getValue(Binding.PAD_RT)));
    }

    private float getAxis(Binding negative, Binding positive) {
        return Math.max(-1, Math.min(1, getValue(positive) - getValue(negative)));
    }
}
