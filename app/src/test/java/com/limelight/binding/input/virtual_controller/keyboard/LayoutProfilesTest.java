package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33})
public class LayoutProfilesTest {
    private static final String SHARED = "OSC_Keyboard";

    private Context context;
    private LayoutProfiles game;
    private LayoutProfiles otherGame;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        game = new LayoutProfiles(context, "D9ED33A1-5D52", "Game");
        otherGame = new LayoutProfiles(context, "pc_12", "Other game");
        context.getSharedPreferences(SHARED, Context.MODE_PRIVATE).edit().putString("key_29", "A").commit();
    }

    private String getButton(String layout) {
        return context.getSharedPreferences(layout, Context.MODE_PRIVATE).getString("key_29", null);
    }

    private void setButton(String layout, String value) {
        context.getSharedPreferences(layout, Context.MODE_PRIVATE).edit().putString("key_29", value).commit();
    }

    @Test
    public void appsShareTheDefaultLayout() {
        assertTrue(game.usesDefault());
        assertEquals(SHARED, game.getActive());
        assertEquals(SHARED, otherGame.getActive());
    }

    @Test
    public void ownLayoutStartsAsACopyAndIsSeparateFromThen() {
        game.useOwnLayout();
        assertTrue(game.usesOwnLayout());
        assertEquals("A", getButton(game.getActive()));

        setButton(game.getActive(), "B");
        assertEquals("A", getButton(otherGame.getActive()));

        // Kept for when it is used again
        game.useDefault();
        assertEquals("A", getButton(game.getActive()));
        game.useOwnLayout();
        assertEquals("B", getButton(game.getActive()));
        assertNotEquals(SHARED, game.getActive());
    }

    @Test
    public void appCanUseAnotherProfile() {
        game.useProfile("OSC_Keyboard_3");

        assertEquals("OSC_Keyboard_3", new LayoutProfiles(context, "D9ED33A1-5D52", "Game").getActive());
        assertFalse(game.usesDefault());
        assertFalse(game.usesOwnLayout());
        assertEquals("Profile 3", game.getProfileName(game.getActive()));
        assertEquals(SHARED, otherGame.getActive());
    }

    @Test
    public void unknownAppAlwaysUsesTheDefaultLayout() {
        LayoutProfiles unknown = new LayoutProfiles(context, null, null);

        assertFalse(unknown.canChoose());
        assertEquals(SHARED, unknown.getActive());
    }

    @Test
    public void ownLayoutsArePartOfBackups() {
        assertEquals(1, LayoutProfiles.getAppLayoutFiles(context).size());

        game.useOwnLayout();
        otherGame.useProfile("OSC_Keyboard_2");
        assertEquals(2, LayoutProfiles.getAppLayoutFiles(context).size());
        for (String file : LayoutProfiles.getAppLayoutFiles(context)) {
            assertTrue(LayoutProfiles.isAppLayoutFile(file));
        }
        assertFalse(LayoutProfiles.isAppLayoutFile(SHARED));
    }
}
