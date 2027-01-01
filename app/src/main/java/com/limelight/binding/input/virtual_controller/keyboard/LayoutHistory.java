package com.limelight.binding.input.virtual_controller.keyboard;

import java.util.ArrayDeque;
import java.util.Map;

/** Undo and redo steps of the layout editor. A step is the layout of every button at that point. */
final class LayoutHistory {
    private static final int MAX_STEPS = 100;

    private final ArrayDeque<Map<String, ButtonLayout>> undoSteps = new ArrayDeque<>();
    private final ArrayDeque<Map<String, ButtonLayout>> redoSteps = new ArrayDeque<>();

    /** Call after a change, with the layout from before it. */
    void add(Map<String, ButtonLayout> before) {
        undoSteps.push(before);
        if (undoSteps.size() > MAX_STEPS) {
            undoSteps.removeLast();
        }
        redoSteps.clear();
    }

    boolean canUndo() {
        return !undoSteps.isEmpty();
    }

    boolean canRedo() {
        return !redoSteps.isEmpty();
    }

    Map<String, ButtonLayout> undo(Map<String, ButtonLayout> current) {
        redoSteps.push(current);
        return undoSteps.pop();
    }

    Map<String, ButtonLayout> redo(Map<String, ButtonLayout> current) {
        undoSteps.push(current);
        return redoSteps.pop();
    }

    void clear() {
        undoSteps.clear();
        redoSteps.clear();
    }
}
