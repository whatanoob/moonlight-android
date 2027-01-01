package com.limelight.binding.input.virtual_controller.keyboard;

import org.junit.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LayoutHistoryTest {
    private final LayoutHistory history = new LayoutHistory();

    private static Map<String, ButtonLayout> layout(int x) {
        return Collections.singletonMap("key", new ButtonLayout(x, 0, 1, 1, true));
    }

    @Test
    public void stepsAreUndoneAndRedoneInOrder() {
        assertFalse(history.canUndo());

        history.add(layout(0));
        history.add(layout(1));
        assertEquals(layout(1), history.undo(layout(2)));
        assertEquals(layout(0), history.undo(layout(1)));
        assertFalse(history.canUndo());

        assertEquals(layout(1), history.redo(layout(0)));
        assertEquals(layout(2), history.redo(layout(1)));
        assertFalse(history.canRedo());
        assertTrue(history.canUndo());
    }

    @Test
    public void aNewChangeReplacesTheUndoneOnes() {
        history.add(layout(0));
        history.undo(layout(1));
        assertTrue(history.canRedo());

        history.add(layout(0));
        assertFalse(history.canRedo());
        assertEquals(layout(0), history.undo(layout(5)));
    }

    @Test
    public void onlyTheLatestStepsAreKept() {
        for (int i = 0; i < 1000; i++) {
            history.add(layout(i));
        }

        int steps = 0;
        while (history.canUndo()) {
            history.undo(layout(0));
            steps++;
        }
        assertEquals(100, steps);
    }
}
