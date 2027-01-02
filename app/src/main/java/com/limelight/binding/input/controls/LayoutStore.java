package com.limelight.binding.input.controls;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.LimeLog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Loads and saves layouts. Each one is a SharedPreferences file, with the controls and the zoomed
 * views of its zoom keys.
 */
public final class LayoutStore {
    static final String CONTROLS = "controls";
    static final String ZOOM = "zoom";
    /** The view of a zoom key in apps that it was not chosen for yet. */
    private static final String ANY_APP = "";
    private static final String LAST_VIEWS = "LastViews";

    private LayoutStore() {
    }

    private static SharedPreferences open(Context context, String layout) {
        return context.getSharedPreferences(layout, Context.MODE_PRIVATE);
    }

    static List<Control> load(Context context, String layout) {
        String saved = open(context, layout).getString(CONTROLS, null);
        if (saved != null) {
            try {
                return readControls(new JSONArray(saved));
            } catch (JSONException e) {
                LimeLog.warning("Invalid layout " + layout + ": " + e);
            }
        } else {
            List<Control> converted = OldLayouts.convertSaved(context, layout);
            if (converted != null) {
                save(context, layout, converted);
                return converted;
            }
        }
        return Layouts.createGamepad(context.getResources().getDisplayMetrics());
    }

    static void save(Context context, String layout, List<Control> controls) {
        open(context, layout).edit().putString(CONTROLS, writeControls(controls).toString()).apply();
    }

    /** Goes back to the layout that the app comes with. */
    public static void reset(Context context, String layout) {
        save(context, layout, Layouts.createGamepad(context.getResources().getDisplayMetrics()));
    }

    static List<Control> readControls(JSONArray json) throws JSONException {
        List<Control> controls = new ArrayList<>();
        for (int i = 0; i < json.length(); i++) {
            try {
                controls.add(Control.fromJson(json.getJSONObject(i)));
            } catch (JSONException e) {
                // The other controls can still be used
                LimeLog.warning("Ignoring a control: " + e);
            }
        }
        if (controls.isEmpty() && json.length() > 0) {
            throw new JSONException("No known controls");
        }
        return controls;
    }

    static JSONArray writeControls(List<Control> controls) {
        JSONArray json = new JSONArray();
        try {
            for (Control control : controls) {
                json.put(control.toJson());
            }
        } catch (JSONException e) {
            // Only happens for numbers that JSON doesn't have, which a position can't be
            throw new IllegalStateException(e);
        }
        return json;
    }

    // ---- Zoomed views

    /**
     * @param app the app that is streamed
     * @return the view of a zoom key, or null if none was chosen yet. Until one is chosen for an
     * app, it uses the one that was chosen first with this layout.
     */
    public static ZoomView getZoomView(Context context, String layout, String app, String key) {
        JSONObject views = readZoomViews(context, layout);
        ZoomView view = ZoomView.fromJson(getZoomViews(views, app).optJSONArray(key));
        return view != null ? view : ZoomView.fromJson(getZoomViews(views, ANY_APP).optJSONArray(key));
    }

    public static void setZoomView(Context context, String layout, String app, String key, ZoomView view) {
        JSONObject views = readZoomViews(context, layout);
        try {
            JSONObject forApp = getZoomViews(views, app);
            forApp.put(key, view.toJson());
            views.put(app, forApp);
            JSONObject forAny = getZoomViews(views, ANY_APP);
            if (!forAny.has(key)) {
                forAny.put(key, view.toJson());
                views.put(ANY_APP, forAny);
            }
            open(context, layout).edit().putString(ZOOM, views.toString()).apply();
        } catch (JSONException e) {
            LimeLog.warning("Unable to save a zoomed view: " + e);
        }
    }

    /** @return what was shown of an app when its stream ended, or null */
    public static ZoomView getLastView(Context context, String app) {
        try {
            return ZoomView.fromJson(new JSONArray(open(context, LAST_VIEWS).getString(app, "[]")));
        } catch (JSONException e) {
            return null;
        }
    }

    public static void setLastView(Context context, String app, ZoomView view) {
        try {
            open(context, LAST_VIEWS).edit().putString(app, view.toJson().toString()).apply();
        } catch (JSONException e) {
            LimeLog.warning("Unable to save the last view: " + e);
        }
    }

    private static JSONObject getZoomViews(JSONObject views, String app) {
        JSONObject forApp = views.optJSONObject(app);
        return forApp == null ? new JSONObject() : forApp;
    }

    private static JSONObject readZoomViews(Context context, String layout) {
        try {
            return new JSONObject(open(context, layout).getString(ZOOM, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }
}
