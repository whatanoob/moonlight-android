package com.limelight.binding.input.controls;

import java.util.ArrayDeque;
import java.util.List;

/** Undo and redo steps of the layout editor. A step is what the controls were at that point. */
final class LayoutHistory {
    private static final int MAX_STEPS = 100;

    private final ArrayDeque<List<Control>> undoSteps = new ArrayDeque<>();
    private final ArrayDeque<List<Control>> redoSteps = new ArrayDeque<>();

    /** Call after a change, with the layout from before it. */
    void add(List<Control> before) {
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

    List<Control> undo(List<Control> current) {
        redoSteps.push(current);
        return undoSteps.pop();
    }

    List<Control> redo(List<Control> current) {
        undoSteps.push(current);
        return redoSteps.pop();
    }

    void clear() {
        undoSteps.clear();
        redoSteps.clear();
    }
}
