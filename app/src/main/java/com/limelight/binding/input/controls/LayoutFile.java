package com.limelight.binding.input.controls;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/** A layout as text, to share it or to import it. Layouts of older versions are converted. */
public final class LayoutFile {
    private static final String VERSION_KEY = "layoutVersion";
    private static final int VERSION = 3;

    private LayoutFile() {
    }

    static List<Control> read(Context context, String text) throws JSONException {
        JSONObject json = new JSONObject(text);
        int version = json.optInt(VERSION_KEY, 1);
        if (version > VERSION) {
            throw new JSONException("This layout needs a newer version of the app");
        }
        if (version < VERSION) {
            return OldLayouts.convertFile(context, json);
        }
        List<Control> controls = LayoutStore.readControls(json.getJSONArray(LayoutStore.CONTROLS));
        if (controls.isEmpty()) {
            throw new JSONException("No controls found");
        }
        return controls;
    }

    static String write(List<Control> controls) {
        try {
            return new JSONObject()
                    .put(VERSION_KEY, VERSION)
                    .put(LayoutStore.CONTROLS, LayoutStore.writeControls(controls))
                    .toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Replaces a saved layout with the one from a file. */
    public static void importTo(Context context, String layout, String text) throws JSONException {
        LayoutStore.save(context, layout, read(context, text));
    }

    /** @return the text for a file with a saved layout */
    public static String export(Context context, String layout) {
        return write(LayoutStore.load(context, layout));
    }
}
