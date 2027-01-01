package com.limelight;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Toast;

import com.limelight.binding.input.GameInputDevice;
import com.limelight.binding.input.KeyboardTranslator;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.SideMenu;
import com.limelight.utils.KeyConfigHelper;
import com.limelight.utils.KeyMapper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Provide options for ongoing Game Stream.
 * <p>
 * Shown on back action in game activity.
 */
public class GameMenu implements Game.GameMenuCallbacks {

    public static final long KEY_UP_DELAY = 25;
    private static final long TEST_GAME_FOCUS_DELAY = 10;
    private static final int MAX_BUTTON_LENGTH = 18;

    public static final String PREF_NAME = "specialPrefs"; // SharedPreferences的名称

    public static final String KEY_NAME = "special_key"; // 要保存的键名称

    public static class MenuOption {
        private final String label;
        private final boolean withGameFocus;
        private final Runnable runnable;

        public MenuOption(String label, boolean withGameFocus, Runnable runnable) {
            this.label = label;
            this.withGameFocus = withGameFocus;
            this.runnable = runnable;
        }

        public MenuOption(String label, Runnable runnable) {
            this(label, false, runnable);
        }
    }

    private final Game game;
    private final Context dialogScreenContext;

    private SideMenu currentMenu;

    public GameMenu(Game game, Context dialogScreenContext) {
        this.game = game;
        this.dialogScreenContext = dialogScreenContext;
    }

    public GameMenu(Game game) {
        this.game = game;
        this.dialogScreenContext = game;
    }

    private String getString(int id) {
        return game.getResources().getString(id);
    }


    private void sendKeys(short[] keys) {
        game.sendKeys(keys);
    }

    private void runWithGameFocus(Runnable runnable) {
        // Ensure that the Game activity is still active (not finished)
        if (game.isFinishing()) {
            return;
        }
        // Check if the game window has focus again, if not try again after delay
        if (!game.hasWindowFocus() && dialogScreenContext instanceof Game) {
            new Handler().postDelayed(() -> runWithGameFocus(runnable), TEST_GAME_FOCUS_DELAY);
            return;
        }
        // Game Activity has focus, run runnable
        runnable.run();
    }

    /** @return what to do when an entry of the menu is chosen that needs the stream to be in front */
    private Runnable onStream(SideMenu menu, Runnable action) {
        return () -> menu.close(() -> runWithGameFocus(action));
    }

    private boolean isOnGameScreen() {
        return dialogScreenContext == game;
    }

    @Override
    public void showMenu(GameInputDevice device) {
        if (isMenuOpen()) {
            currentMenu.close(null);
            return;
        }

        SideMenu menu = new SideMenu((Activity) dialogScreenContext, game.getAppName(), game.getPcName());
        addStreamPage(menu);
        addControlsPage(menu, device);
        addMousePage(menu);
        addKeysPage(menu);
        addPcPage(menu);
        currentMenu = menu;
        menu.show();
    }

    private void addStreamPage(SideMenu menu) {
        SideMenu.Page page = menu.addPage(R.drawable.ic_side_menu_stream, R.string.side_menu_stream);

        page.addAction(R.drawable.ic_side_menu_disconnect, getString(R.string.game_menu_disconnect),
                getString(R.string.side_menu_disconnect_summary), () -> menu.close(game::disconnect));
        page.addAction(R.drawable.ic_side_menu_quit, getString(R.string.game_menu_quit_session),
                getString(R.string.side_menu_quit_summary), () -> menu.close(game::quit));
        page.addAction(R.drawable.ic_side_menu_zoom,
                getString(game.isZoomModeEnabled() ? R.string.game_menu_disable_zoom_mode : R.string.game_menu_enable_zoom_mode),
                getString(R.string.side_menu_zoom_summary), onStream(menu, game::toggleZoomMode));
        if (isOnGameScreen()) {
            page.addAction(R.drawable.ic_side_menu_rotate, getString(R.string.game_menu_rotate_screen), null,
                    onStream(menu, game::rotateScreen));
        }
        page.addSwitch(R.drawable.ic_side_menu_performance, getString(R.string.side_menu_performance_overlay), null,
                game::isPerformanceOverlayEnabled, game::toggleHUD);
    }

    private void addControlsPage(SideMenu menu, GameInputDevice device) {
        SideMenu.Page page = menu.addPage(R.drawable.ic_side_menu_controls, R.string.side_menu_controls);

        if (isOnGameScreen()) {
            page.addAction(R.drawable.ic_side_menu_edit, getString(R.string.game_menu_edit_layout),
                    getString(R.string.side_menu_edit_layout_summary), onStream(menu, game::editKeyboardLayout));
        }
        page.addSwitch(R.drawable.ic_side_menu_special_keys, getString(R.string.side_menu_special_keys), null,
                game::isKeyboardControllerVisible, game::toggleKeyboardController);
        if (!game.isOnExternalDisplay()) {
            page.addSwitch(R.drawable.ic_side_menu_controls, getString(R.string.side_menu_controller), null,
                    game::isVirtualControllerVisible, game::toggleVirtualController);
            page.addSwitch(R.drawable.ic_side_menu_keyboard, getString(R.string.side_menu_full_keyboard), null,
                    game::isKeyboardLayoutVisible, game::toggleFullKeyboard);
        } else {
            page.addAction(R.drawable.ic_side_menu_keyboard, getString(R.string.side_menu_full_keyboard), null,
                    onStream(menu, game::toggleFullKeyboard));
        }
        page.addAction(R.drawable.ic_side_menu_phone_keyboard, getString(R.string.game_menu_toggle_keyboard), null,
                onStream(menu, game::toggleKeyboard));
        page.addSwitch(R.drawable.ic_side_menu_floating, getString(R.string.side_menu_floating_button),
                getString(R.string.side_menu_floating_button_summary),
                game::isFloatingButtonVisible, game::toggleFloatingButtonVisibility);
        if (device != null) {
            for (MenuOption option : device.getGameMenuOptions()) {
                page.addAction(R.drawable.ic_side_menu_mouse, option.label, null, onStream(menu, option.runnable));
            }
        }
    }

    private void addMousePage(SideMenu menu) {
        SideMenu.Page page = menu.addPage(R.drawable.ic_side_menu_mouse, R.string.side_menu_mouse);

        if (game.allowChangeMouseMode) {
            String[] names = game.getResources().getStringArray(R.array.mouse_mode_names);
            for (int mode : game.getMouseModes()) {
                page.addOption(names[mode], () -> game.getMouseMode() == mode, () -> game.setMouseMode(mode));
            }
        }
        page.addSwitch(R.drawable.ic_side_menu_sensitivity, getString(R.string.side_menu_touch_sensitivity),
                getString(R.string.side_menu_touch_sensitivity_summary),
                game::isTouchSensitivityEnabled, game::switchTouchSensitivity);
        page.addSwitch(R.drawable.ic_side_menu_cursor, getString(R.string.side_menu_local_cursor),
                getString(R.string.side_menu_local_cursor_summary),
                game::isMouseLocalCursorVisible, game::toggleMouseLocalCursor);
    }

    private void addKeysPage(SideMenu menu) {
        SideMenu.Page page = menu.addPage(R.drawable.ic_side_menu_keys, R.string.side_menu_keys);

        List<MenuOption> customKeys = getCustomKeys();
        if (!customKeys.isEmpty()) {
            ViewGroup area = page.addButtonArea();
            for (MenuOption key : customKeys) {
                page.addButton(area, key.label, key.withGameFocus ? onStream(menu, key.runnable) : () -> menu.close(key.runnable));
            }
        }

        if (!PreferenceConfiguration.readPreferences(game).disableDefaultExtraKeys) {
            ViewGroup area = page.addButtonArea();
            for (MenuOption key : getDefaultKeys()) {
                // Some have an explanation, like "Win + G (Xbox Game Bar)"
                int split = key.label.indexOf(" (");
                if (split < 0 || key.label.length() <= MAX_BUTTON_LENGTH) {
                    page.addButton(area, key.label, () -> menu.close(key.runnable));
                } else {
                    page.addAction(R.drawable.ic_side_menu_keys, key.label.substring(0, split),
                            key.label.substring(split + 2).replace(")", ""), () -> menu.close(key.runnable));
                }
            }
        }
    }

    private List<MenuOption> getDefaultKeys() {
        List<MenuOption> options = new ArrayList<>();
        options.add(new MenuOption(getString(R.string.game_menu_send_keys_esc),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_ESCAPE})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_f11),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_F11})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_f4),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_F4})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_enter),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_RETURN})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_v),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_V})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_win),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_d),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_D})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_g),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_G})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_tab),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_TAB})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_shift_tab),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_TAB})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_shift_left),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_LEFT})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_shift_f1),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL,KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_F1})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_shift_f12),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL,KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_F12})));

        options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_b),
                () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_B})));
        return options;
    }

    private List<MenuOption> getCustomKeys() {
        List<MenuOption> options = new ArrayList<>();
        SharedPreferences preferences = game.getSharedPreferences(PREF_NAME, Activity.MODE_PRIVATE);
        String value = preferences.getString(KEY_NAME,"");

        if(!TextUtils.isEmpty(value)){
            try {
                KeyConfigHelper.ShortcutFile shortcutFile = KeyConfigHelper.parseShortcutFile(value);
                if (shortcutFile != null && shortcutFile.data != null && !shortcutFile.data.isEmpty()) {
                    List<KeyConfigHelper.Shortcut> data = shortcutFile.data;
                    for (int idx = 0; idx < data.size(); idx++) {
                        KeyConfigHelper.Shortcut sc = data.get(idx);
                        if (KeyConfigHelper.ACTION_TOGGLE_ZOOM.equals(sc.action)) {
                            // Same ID as the on-screen key, so that both use the same view
                            String id = (sc.id == null || sc.id.isEmpty()) ? Integer.toString(idx) : sc.id;
                            options.add(new MenuOption(sc.name, true, () -> game.onZoomKeyTapped("custom_" + id)));
                            continue;
                        }

                        List<String> keys = sc.keys;
                        short[] keyCodes = new short[keys.size()];

                        for (int i = 0; i < keys.size(); i++) {
                            String code = keys.get(i);
                            int keycode;

                            if (code.startsWith("0x")) {               // literal hex value
                                keycode = Integer.parseInt(code.substring(2), 16);
                            } else if (code.startsWith("VK_")) {       // symbolic constant in KeyMapper
                                Field field = KeyMapper.class.getDeclaredField(code);
                                keycode = field.getInt(null);
                            } else {                                   // unsupported
                                throw new IllegalArgumentException("Unknown key code: " + code);
                            }
                            keyCodes[i] = (short) keycode;
                        }

                        // Whatever MenuOption looks like in your project
                        MenuOption option = new MenuOption(sc.name, () -> sendKeys(keyCodes));
                        options.add(option);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(game,getString(R.string.wrong_import_format),Toast.LENGTH_SHORT).show();
            }
        }
        return options;
    }

    private void addPcPage(SideMenu menu) {
        SideMenu.Page page = menu.addPage(R.drawable.ic_side_menu_pc, R.string.side_menu_pc);

        page.addAction(R.drawable.ic_side_menu_upload, getString(R.string.game_menu_upload_clipboard),
                getString(R.string.side_menu_upload_clipboard_summary), onStream(menu, () -> game.sendClipboard(true)));
        page.addAction(R.drawable.ic_side_menu_download, getString(R.string.game_menu_fetch_clipboard),
                getString(R.string.side_menu_fetch_clipboard_summary), onStream(menu, () -> game.getClipboard(0)));
        page.addAction(R.drawable.ic_side_menu_tasks, getString(R.string.game_menu_task_manager), null,
                onStream(menu, () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_ESCAPE})));

        page.addTitle(getString(R.string.game_menu_server_cmd));
        List<String> commands = game.getServerCmds();
        if (commands.isEmpty()) {
            page.addText(getString(R.string.game_dialog_message_server_cmd_empty));
        }
        for (int i = 0; i < commands.size(); i++) {
            int command = i;
            page.addAction(R.drawable.ic_side_menu_command, commands.get(i), null,
                    onStream(menu, () -> game.sendExecServerCmd(command)));
        }
    }

    @Override
    public void hideMenu() {
        if (isMenuOpen()) {
            currentMenu.dismiss();
        }
    }

    @Override
    public boolean isMenuOpen() {
        return currentMenu != null && currentMenu.isShowing();
    }
}
