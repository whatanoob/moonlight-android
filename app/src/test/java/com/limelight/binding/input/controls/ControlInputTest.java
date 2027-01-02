package com.limelight.binding.input.controls;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class ControlInputTest {
    private final List<String> sent = new ArrayList<>();
    private final ControlInput input = new ControlInput(new ControlInput.Output() {
        @Override
        public void key(short code, boolean down, byte modifiers) {
            sent.add((down ? "+" : "-") + Integer.toHexString(code & 0xFF) + "/" + modifiers);
        }

        @Override
        public void mouseButton(int button, boolean down) {
            sent.add((down ? "+" : "-") + "mouse" + button);
        }

        @Override
        public void mouseMove(int x, int y) {
            sent.add("move " + x + "," + y);
        }

        @Override
        public void scroll(int clicks, boolean horizontal) {
            sent.add((horizontal ? "hscroll " : "scroll ") + clicks);
        }

        @Override
        public void gamepad(int buttons, float leftX, float leftY, float rightX, float rightY, float leftTrigger, float rightTrigger) {
            sent.add(String.format(Locale.ROOT, "pad %x %.1f,%.1f %.1f,%.1f %.1f %.1f",
                    buttons, leftX, leftY, rightX, rightY, leftTrigger, rightTrigger));
        }

        @Override
        public void app(Binding action) {
            sent.add(action.name());
        }
    });

    private void assertSent(String... expected) {
        assertEquals(Arrays.asList(expected), sent);
        sent.clear();
    }

    private static void waitFor(int milliseconds) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(milliseconds));
    }

    @Test
    public void shortcutIsPressedInOrderAndReleasedBackwards() {
        List<Binding> shortcut = Arrays.asList(Binding.KEY_CTRL, Binding.KEY_SHIFT, Binding.KEY_ESC);
        input.press("a", shortcut);
        assertSent("+a2/0", "+a0/2", "+1b/3");
        input.release("a", shortcut);
        assertSent("-1b/3", "-a0/2", "-a2/0");
    }

    @Test
    public void heldModifierCountsForOtherControls() {
        input.press("shift", Collections.singletonList(Binding.KEY_SHIFT));
        input.press("w", Collections.singletonList(Binding.KEY_W));
        input.release("shift", Collections.singletonList(Binding.KEY_SHIFT));
        input.release("w", Collections.singletonList(Binding.KEY_W));
        assertSent("+a0/0", "+57/1", "-a0/0", "-57/0");
    }

    @Test
    public void keyIsReleasedWithTheLastControlThatHoldsIt() {
        input.press("a", Collections.singletonList(Binding.KEY_W));
        input.press("b", Collections.singletonList(Binding.KEY_W));
        input.release("a", Collections.singletonList(Binding.KEY_W));
        assertSent("+57/0");
        // Releasing it twice does nothing
        input.release("a", Collections.singletonList(Binding.KEY_W));
        assertSent();
        input.release("b", Collections.singletonList(Binding.KEY_W));
        assertSent("-57/0");
    }

    @Test
    public void gamepadStateIsSentAsAWholeAndRepeated() {
        input.set("stick", Binding.LEFT_STICK_RIGHT, 0.5f);
        input.set("stick", Binding.LEFT_STICK_UP, 1);
        input.set("b", Binding.PAD_A, 1);
        input.set("t", Binding.PAD_RT, 1);
        input.flush();
        String state = "pad 1000 0.5,1.0 0.0,0.0 0.0 1.0";
        assertSent(state);
        waitFor(200);
        assertSent(state, state, state);

        input.releaseAll();
        assertSent("pad 0 0.0,0.0 0.0,0.0 0.0 0.0");
    }

    @Test
    public void wheelKeepsTurningWhileItIsHeld() {
        input.press("a", Collections.singletonList(Binding.WHEEL_DOWN));
        assertSent("scroll -1");
        waitFor(520);
        assertSent("scroll -1", "scroll -1", "scroll -1");
        input.release("a", Collections.singletonList(Binding.WHEEL_DOWN));
        waitFor(500);
        assertSent();
        input.press("a", Collections.singletonList(Binding.WHEEL_LEFT));
        assertSent("hscroll -1");
    }

    @Test
    public void mouseMovesForAsLongAsItIsPushed() {
        input.set("a", Binding.MOUSE_MOVE_LEFT, 1);
        input.set("a", Binding.MOUSE_MOVE_UP, 0.5f);
        waitFor(1000);
        int x = 0;
        int y = 0;
        for (String move : sent) {
            String[] parts = move.substring("move ".length()).split(",");
            x += Integer.parseInt(parts[0]);
            y += Integer.parseInt(parts[1]);
        }
        assertEquals(-1100, x, 15);
        assertEquals(-550, y, 15);

        input.set("a", Binding.MOUSE_MOVE_LEFT, 0);
        input.set("a", Binding.MOUSE_MOVE_UP, 0);
        waitFor(50);
        sent.clear();
        waitFor(500);
        assertSent();
    }

    @Test
    public void releasingEverythingLeavesNothingHeld() {
        input.press("a", Arrays.asList(Binding.KEY_CTRL, Binding.KEY_C, Binding.MOUSE_LEFT));
        sent.clear();
        input.releaseAll();
        assertEquals(3, sent.size());
        assertTrue(sent.contains("-43/2"));
        assertTrue(sent.contains("-mouse1"));
        assertEquals("-a2/0", sent.get(2));
    }
}
