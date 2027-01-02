package com.limelight;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.view.ViewGroup;

import com.limelight.binding.input.GameInputDevice;
import com.limelight.binding.input.controls.Binding;
import com.limelight.binding.input.controls.BindingPicker;
import com.limelight.binding.input.controls.Control;
import com.limelight.binding.input.controls.LayoutChooser;
import com.limelight.binding.input.controls.MenuKeys;
import com.limelight.ui.SideMenu;
import com.limelight.ui.TextInput;

import java.util.Arrays;
import java.util.List;

/**
 * Provide options for ongoing Game Stream.
 * <p>
 * Shown on back action in game activity.
 */
public class GameMenu implements Game.GameMenuCallbacks {
    private static final long TEST_GAME_FOCUS_DELAY = 10;

    // Indices of R.array.mouse_mode_names
    private static final int MULTI_TOUCH = 0;
    private static final int ABSOLUTE_TOUCH = 1;
    private static final int ABSOLUTE_TOUCH_SWAPPED = 5;
    private static final int TRACKPAD_DOUBLE_TAP = 2;
    private static final int TRACKPAD_LONG_PRESS = 3;
    private static final int TOUCH_DISABLED = 4;

    private static final int MIN_SPEED = 10;
    private static final int MAX_SPEED = 300;
    private static final int SPEED_STEP = 10;

    // The menu opens again on the page that was used last
    private static int lastPage;

    public static class MenuOption {
        private final String label;
        private final Runnable runnable;

        public MenuOption(String label, boolean withGameFocus, Runnable runnable) {
            this.label = label;
            this.runnable = runnable;
        }

        public MenuOption(String label, Runnable runnable) {
            this(label, false, runnable);
        }
    }

    private final Game game;
    private final Context dialogScreenContext;

    private SideMenu currentMenu;
    private boolean editingKeys;

    public GameMenu(Game game, Context dialogScreenContext) {
        this.game = game;
        this.dialogScreenContext = dialogScreenContext;
    }

    public GameMenu(Game game) {
        this(game, game);
    }

    private String getString(int id) {
        return game.getResources().getString(id);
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
        editingKeys = false;
        menu.addPage(R.drawable.ic_side_menu_stream, R.string.side_menu_stream, page -> addStreamPage(menu, page));
        menu.addPage(R.drawable.ic_side_menu_controls, R.string.side_menu_controls, page -> addControlsPage(menu, page, device));
        menu.addPage(R.drawable.ic_side_menu_mouse, R.string.side_menu_touch, this::addTouchPage);
        menu.addPage(R.drawable.ic_side_menu_keys, R.string.side_menu_keys, page -> addKeysPage(menu, page));
        menu.addPage(R.drawable.ic_side_menu_pc, R.string.side_menu_pc, page -> addPcPage(menu, page));
        menu.setOnDismissListener(dialog -> lastPage = menu.getCurrentPage());
        currentMenu = menu;
        menu.show(lastPage);
    }

    private void addStreamPage(SideMenu menu, SideMenu.Page page) {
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

    private void addControlsPage(SideMenu menu, SideMenu.Page page, GameInputDevice device) {
        page.addSwitch(R.drawable.ic_control_gamepad, getString(R.string.side_menu_on_screen_controls),
                getString(R.string.side_menu_on_screen_controls_summary),
                game::areOnScreenControlsShown, game::toggleOnScreenControls);
        if (isOnGameScreen()) {
            page.addAction(R.drawable.ic_side_menu_edit, getString(R.string.game_menu_edit_layout),
                    getString(R.string.side_menu_edit_layout_summary), onStream(menu, game::editOnScreenControls));
        }
        if (game.getControlLayouts().canChoose()) {
            page.addAction(R.drawable.ic_side_menu_layout, getString(R.string.side_menu_layout), game.getControlLayouts().getActiveName(),
                    () -> LayoutChooser.show(dialogScreenContext, game.getControlLayouts(), () -> {
                        game.onControlLayoutChosen();
                        page.refresh();
                    }));
        }
        if (!game.isOnExternalDisplay()) {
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

    // ---- Touch and mouse

    private void addTouchPage(SideMenu.Page page) {
        if (game.allowChangeMouseMode) {
            page.addTitle(getString(R.string.touch_title));
            addTouchMode(page, R.drawable.ic_side_menu_touch_multi, R.string.mouse_mode_multi_touch,
                    R.string.touch_multi_summary, MULTI_TOUCH);
            addTouchMode(page, R.drawable.ic_side_menu_touch_absolute, R.string.mouse_mode_absolute_touch,
                    R.string.touch_absolute_summary, ABSOLUTE_TOUCH, ABSOLUTE_TOUCH_SWAPPED);
            addTouchMode(page, R.drawable.ic_side_menu_touch_trackpad, R.string.touch_trackpad,
                    R.string.touch_trackpad_summary, TRACKPAD_DOUBLE_TAP, TRACKPAD_LONG_PRESS);
            addTouchMode(page, R.drawable.ic_side_menu_touch_off, R.string.touch_off,
                    R.string.touch_off_summary, TOUCH_DISABLED);
            addTouchModeSettings(page);
        }
        page.addTitle(getString(R.string.side_menu_mouse));
        if (game.hasMouse()) {
            page.addSwitch(R.drawable.ic_side_menu_cursor, getString(R.string.side_menu_local_cursor),
                    getString(R.string.side_menu_local_cursor_summary),
                    game::isMouseLocalCursorVisible, game::toggleMouseLocalCursor);
        } else {
            page.addDisabled(R.drawable.ic_side_menu_cursor, getString(R.string.side_menu_local_cursor),
                    getString(R.string.side_menu_local_cursor_no_mouse));
        }
    }

    /** @param variants the mouse modes that only differ in a detail, which is a setting of its own here */
    private void addTouchMode(SideMenu.Page page, int icon, int name, int summary, Integer... variants) {
        List<Integer> modes = Arrays.asList(variants);
        if (!game.getMouseModes().contains(modes.get(0))) {
            return;
        }
        page.addOption(icon, getString(name), getString(summary), () -> modes.contains(game.getMouseMode()), () -> {
            if (!modes.contains(game.getMouseMode())) {
                game.setMouseMode(modes.get(0));
                // Every mode has other settings
                page.refresh();
            }
        });
    }

    private void addTouchModeSettings(SideMenu.Page page) {
        switch (game.getMouseMode()) {
            case MULTI_TOUCH:
                page.addTitle(getString(R.string.mouse_mode_multi_touch));
                page.addSlider(getString(R.string.touch_swipe_speed), getString(R.string.touch_swipe_speed_summary),
                        MIN_SPEED, MAX_SPEED, SPEED_STEP, game::getSwipeSpeed, GameMenu::toPercent, game::setSwipeSpeed, () -> {
                            game.saveTouchSpeed();
                            page.refresh();
                        });
                if (game.getSwipeSpeed() != 100) {
                    page.addSwitch(0, getString(R.string.touch_only_right), getString(R.string.touch_only_right_summary),
                            game::isSwipeSpeedOnlyRight, game::toggleSwipeSpeedOnlyRight);
                }
                break;
            case ABSOLUTE_TOUCH:
            case ABSOLUTE_TOUCH_SWAPPED:
                page.addTitle(getString(R.string.mouse_mode_absolute_touch));
                page.addSwitch(0, getString(R.string.touch_swap_clicks), getString(R.string.touch_swap_clicks_summary),
                        () -> game.getMouseMode() == ABSOLUTE_TOUCH_SWAPPED,
                        () -> game.setMouseMode(game.getMouseMode() == ABSOLUTE_TOUCH ? ABSOLUTE_TOUCH_SWAPPED : ABSOLUTE_TOUCH));
                break;
            case TRACKPAD_DOUBLE_TAP:
            case TRACKPAD_LONG_PRESS:
                page.addTitle(getString(R.string.touch_trackpad));
                page.addSlider(getString(R.string.touch_trackpad_speed), null,
                        MIN_SPEED, MAX_SPEED, SPEED_STEP, game::getTrackpadSpeed, GameMenu::toPercent, game::setTrackpadSpeed, game::saveTouchSpeed);
                page.addTitle(getString(R.string.touch_drag));
                ViewGroup area = page.addButtonArea();
                page.addChip(area, getString(R.string.touch_drag_double_tap), () -> game.getMouseMode() == TRACKPAD_DOUBLE_TAP,
                        () -> game.setMouseMode(TRACKPAD_DOUBLE_TAP));
                page.addChip(area, getString(R.string.touch_drag_long_press), () -> game.getMouseMode() == TRACKPAD_LONG_PRESS,
                        () -> game.setMouseMode(TRACKPAD_LONG_PRESS));
                break;
        }
    }

    private static String toPercent(int value) {
        return value + "%";
    }

    // ---- Keys

    private void addKeysPage(SideMenu menu, SideMenu.Page page) {
        List<MenuKeys.Key> keys = MenuKeys.load(game);
        if (editingKeys) {
            addKeyEditor(page, keys);
            return;
        }

        ViewGroup area = null;
        for (MenuKeys.Key key : keys) {
            Runnable press = () -> pressKey(menu, key);
            if (key.note.isEmpty()) {
                area = area == null ? page.addButtonArea() : area;
                page.addButton(area, key.getName(game), press);
            } else {
                page.addAction(R.drawable.ic_side_menu_keys, key.getName(game), key.note, press);
                area = null;
            }
        }
        if (keys.isEmpty()) {
            page.addText(getString(R.string.menu_keys_empty));
        }
        page.addAction(R.drawable.ic_side_menu_edit, getString(R.string.menu_keys_edit), getString(R.string.menu_keys_edit_summary), () -> {
            editingKeys = true;
            page.refresh();
        });
    }

    private void pressKey(SideMenu menu, MenuKeys.Key key) {
        if (key.bindings.contains(Binding.APP_ZOOM)) {
            onStream(menu, () -> game.onZoomKeyTapped(key.id)).run();
        } else if (key.bindings.get(0).group.section == Binding.Section.EXTRA) {
            onStream(menu, () -> game.sendKeys(key.bindings)).run();
        } else {
            menu.close(() -> game.sendKeys(key.bindings));
        }
    }

    private void addKeyEditor(SideMenu.Page page, List<MenuKeys.Key> keys) {
        page.addAction(R.drawable.ic_side_menu_check, getString(R.string.layout_editor_done), null, () -> {
            editingKeys = false;
            page.refresh();
        });
        page.addAction(R.drawable.ic_side_menu_add, getString(R.string.menu_keys_add), null, () ->
                chooseKeys(MenuKeys.Key.create("", Arrays.asList()), added -> {
                    keys.add(0, added);
                    saveKeys(page, keys);
                }));
        page.addTitle(getString(R.string.menu_keys_tap_to_change));
        for (int i = 0; i < keys.size(); i++) {
            int index = i;
            MenuKeys.Key key = keys.get(i);
            String keyNames = Control.describe(game, key.bindings);
            String summary = key.label.isEmpty() ? key.note : keyNames;
            page.addEditable(0, key.getName(game), summary, () -> showKeyOptions(page, keys, index),
                    R.drawable.ic_side_menu_delete, R.string.layout_editor_remove, () -> {
                        keys.remove(index);
                        saveKeys(page, keys);
                    });
        }
        page.addAction(R.drawable.ic_editor_undo, getString(R.string.menu_keys_reset), getString(R.string.menu_keys_reset_summary), () -> {
            MenuKeys.reset(game);
            page.refresh();
        });
    }

    private void saveKeys(SideMenu.Page page, List<MenuKeys.Key> keys) {
        MenuKeys.save(game, keys);
        page.refresh();
    }

    private interface OnKey {
        void onKey(MenuKeys.Key key);
    }

    private void chooseKeys(MenuKeys.Key key, OnKey onKey) {
        BindingPicker.choose((Activity) dialogScreenContext, getString(R.string.menu_keys_pressed), key.bindings, false, bindings -> {
            if (!bindings.isEmpty()) {
                onKey.onKey(key.with(key.label, bindings));
            }
        });
    }

    /** Changes a single key, in a menu on top of this one. */
    private void showKeyOptions(SideMenu.Page page, List<MenuKeys.Key> keys, int index) {
        SideMenu options = new SideMenu((Activity) dialogScreenContext, keys.get(index).getName(game), null);
        options.addPage(R.drawable.ic_side_menu_keys, R.string.side_menu_keys, optionPage -> {
            MenuKeys.Key key = keys.get(index);
            OnKey onChanged = changed -> {
                keys.set(index, changed);
                saveKeys(page, keys);
                options.setTitle(changed.getName(game));
                optionPage.refresh();
            };
            optionPage.addAction(R.drawable.ic_side_menu_keys, getString(R.string.menu_keys_pressed), Control.describe(game, key.bindings),
                    () -> chooseKeys(key, onChanged));
            optionPage.addAction(R.drawable.ic_side_menu_edit, getString(R.string.menu_keys_name),
                    key.label.isEmpty() ? getString(R.string.menu_keys_no_name) : key.label,
                    () -> TextInput.show(dialogScreenContext, getString(R.string.menu_keys_name), key.label, Control.describe(game, key.bindings),
                            text -> onChanged.onKey(key.with(text, key.bindings))));
            if (index > 0) {
                optionPage.addAction(R.drawable.ic_side_menu_up, getString(R.string.menu_keys_up), null, () -> {
                    keys.add(index - 1, keys.remove(index));
                    saveKeys(page, keys);
                    options.close(null);
                });
            }
            if (index < keys.size() - 1) {
                optionPage.addAction(R.drawable.ic_side_menu_down, getString(R.string.menu_keys_down), null, () -> {
                    keys.add(index + 1, keys.remove(index));
                    saveKeys(page, keys);
                    options.close(null);
                });
            }
        });
        options.setButton(getString(R.string.layout_editor_done), () -> options.close(null));
        options.show(0);
    }

    // ---- PC

    private void addPcPage(SideMenu menu, SideMenu.Page page) {
        page.addAction(R.drawable.ic_side_menu_upload, getString(R.string.game_menu_upload_clipboard),
                getString(R.string.side_menu_upload_clipboard_summary), onStream(menu, () -> game.sendClipboard(true)));
        page.addAction(R.drawable.ic_side_menu_download, getString(R.string.game_menu_fetch_clipboard),
                getString(R.string.side_menu_fetch_clipboard_summary), onStream(menu, () -> game.getClipboard(0)));
        page.addAction(R.drawable.ic_side_menu_tasks, getString(R.string.game_menu_task_manager), null,
                onStream(menu, () -> game.sendKeys(Arrays.asList(Binding.KEY_CTRL, Binding.KEY_SHIFT, Binding.KEY_ESC))));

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
