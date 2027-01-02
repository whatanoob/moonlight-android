package com.limelight.binding.input.controls;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.R;
import com.limelight.profiles.ProfilesManager;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Decides which saved layout an app uses. Every app uses the default profile from the settings,
 * unless another profile or a layout of its own was chosen for it in the layout editor.
 */
public final class LayoutProfiles {
    /** Maps apps to the layout chosen for them. Apps that use the default profile are not listed. */
    private static final String APP_LAYOUTS = "KeyboardAppLayouts";
    private static final String OWN_LAYOUT_PREFIX = "OSC_Keyboard_app_";
    /** The setting with the default profile. */
    private static final String DEFAULT_SETTING = "keyboard_axi_list";
    private static final String FIRST_PROFILE = "OSC_Keyboard";

    private final Context context;
    private final String appKey;
    private final String appName;

    /**
     * @param appId identifies the app, and should stay the same between streams
     */
    public LayoutProfiles(Context context, String appId, String appName) {
        this.context = context;
        this.appKey = appId == null ? "" : appId.replaceAll("[^A-Za-z0-9_-]", "_");
        this.appName = appName == null ? "" : appName;
    }

    /** @return what identifies the app, or an empty text if it isn't known */
    public String getAppKey() {
        return appKey;
    }

    /** @return the name of the SharedPreferences file with the layout of this app */
    public String getActive() {
        return appKey.isEmpty() ? getDefault() : getAppLayouts().getString(appKey, getDefault());
    }

    /** @return the layout of every app without a choice of its own */
    public String getDefault() {
        return ProfilesManager.getInstance().getOverlayingSharedPreferences(context).getString(
                DEFAULT_SETTING,
                FIRST_PROFILE);
    }

    public boolean usesDefault() {
        return appKey.isEmpty() || !getAppLayouts().contains(appKey);
    }

    public void useDefault() {
        getAppLayouts().edit().remove(appKey).apply();
    }

    /** Uses one of the profiles for this app. */
    public void useProfile(String profile) {
        getAppLayouts().edit().putString(appKey, profile).apply();
    }

    public boolean usesOwnLayout() {
        return getActive().equals(getOwnLayout());
    }

    /** Uses a layout that belongs to this app only. It starts as a copy of the current one. */
    public void useOwnLayout() {
        String current = getActive();
        String own = getOwnLayout();
        SharedPreferences ownLayout = context.getSharedPreferences(own, Context.MODE_PRIVATE);
        if (!current.equals(own) && ownLayout.getAll().isEmpty()) {
            copyLayout(context.getSharedPreferences(current, Context.MODE_PRIVATE), ownLayout);
        }
        useProfile(own);
    }

    /** @return whether a layout can be chosen for this app, which needs the app to be known */
    public boolean canChoose() {
        return !appKey.isEmpty();
    }

    public String getAppName() {
        return appName;
    }

    /** @return the name of the layout that is used */
    public String getActiveName() {
        return usesOwnLayout() ? context.getString(R.string.layout_only_for, appName) : getProfileName(getActive());
    }

    public String[] getProfiles() {
        return context.getResources().getStringArray(R.array.keyboard_axi_values);
    }

    public String getProfileName(String profile) {
        String[] profiles = getProfiles();
        String[] names = context.getResources().getStringArray(R.array.keyboard_axi_names);
        for (int i = 0; i < profiles.length; i++) {
            if (profiles[i].equals(profile)) {
                return names[i];
            }
        }
        return profile;
    }

    private String getOwnLayout() {
        return OWN_LAYOUT_PREFIX + appKey;
    }

    private SharedPreferences getAppLayouts() {
        return context.getSharedPreferences(APP_LAYOUTS, Context.MODE_PRIVATE);
    }

    private static void copyLayout(SharedPreferences from, SharedPreferences to) {
        SharedPreferences.Editor editor = to.edit().clear();
        for (Map.Entry<String, ?> entry : from.getAll().entrySet()) {
            if (entry.getValue() instanceof String) {
                editor.putString(entry.getKey(), (String) entry.getValue());
            }
        }
        editor.apply();
    }

    /** @return the SharedPreferences files used for apps with a layout of their own, for backups */
    public static Set<String> getAppLayoutFiles(Context context) {
        Set<String> files = new TreeSet<>();
        files.add(APP_LAYOUTS);
        for (Object layout : context.getSharedPreferences(APP_LAYOUTS, Context.MODE_PRIVATE).getAll().values()) {
            if (isAppLayoutFile(String.valueOf(layout))) {
                files.add((String) layout);
            }
        }
        return files;
    }

    public static boolean isAppLayoutFile(String file) {
        return APP_LAYOUTS.equals(file) || file.startsWith(OWN_LAYOUT_PREFIX);
    }
}
