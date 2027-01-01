package com.limelight.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.ChipGroup;
import com.limelight.R;

import java.util.ArrayList;
import java.util.List;

/**
 * A menu at the side of the screen, with a page for each of its tabs. It can be used by touch, and
 * with a game controller or a keyboard.
 */
public class SideMenu extends Dialog {
    /** Tells whether a switch is on, or an option is the chosen one. */
    public interface State {
        boolean isOn();
    }

    private static final int OPEN_DURATION = 200;
    private static final int CLOSE_DURATION = 150;

    // The menu opens again on the page that was used last
    private static int lastPage;

    private final Activity activity;
    private final View scrim;
    private final View panel;
    private final LinearLayout tabs;
    private final ScrollView pageView;
    private final List<Page> pages = new ArrayList<>();
    private boolean closing;

    public SideMenu(Activity activity, String title, String subtitle) {
        super(activity, R.style.SideMenuTheme);
        this.activity = activity;
        setContentView(R.layout.side_menu);

        scrim = findViewById(R.id.sideMenuScrim);
        scrim.setOnClickListener(v -> close(null));
        findViewById(R.id.sideMenuClose).setOnClickListener(v -> close(null));
        setText(findViewById(R.id.sideMenuTitle), title);
        setText(findViewById(R.id.sideMenuSubtitle), subtitle);
        tabs = findViewById(R.id.sideMenuTabs);
        pageView = findViewById(R.id.sideMenuPage);

        panel = findViewById(R.id.sideMenuPanel);
        ViewGroup.LayoutParams params = panel.getLayoutParams();
        int width = Math.min(params.width, activity.getResources().getDisplayMetrics().widthPixels * 9 / 10);
        params.width = width;
        // Only the background goes below the camera
        ViewCompat.setOnApplyWindowInsetsListener(panel, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            params.width = width + safe.left;
            view.setPadding(safe.left, safe.top, 0, safe.bottom);
            return insets;
        });
    }

    private static void setText(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    public Page addPage(int icon, int name) {
        Page page = new Page(icon, name);
        pages.add(page);
        return page;
    }

    @Override
    public void show() {
        Window window = getWindow();
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }

        // Hide the same system bars as the activity. They would show up for a moment if this window
        // got the focus before that.
        Window activityWindow = activity.getWindow();
        window.addFlags(activityWindow.getAttributes().flags & WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.getDecorView().setSystemUiVisibility(activityWindow.getDecorView().getSystemUiVisibility());
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        super.show();
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);

        Page page = pages.get(Math.min(lastPage, pages.size() - 1));
        selectPage(page);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            page.tab.setFocusedByDefault(true);
        }
        page.tab.requestFocus();

        scrim.setAlpha(0);
        scrim.animate().alpha(1).setDuration(OPEN_DURATION);
        panel.setTranslationX(-panel.getLayoutParams().width);
        panel.animate().translationX(0).setDuration(OPEN_DURATION);
    }

    @Override
    public void onBackPressed() {
        close(null);
    }

    /** @param afterwards what to do once the menu is gone, if anything */
    public void close(Runnable afterwards) {
        if (closing) {
            return;
        }
        closing = true;
        scrim.animate().alpha(0).setDuration(CLOSE_DURATION);
        panel.animate().translationX(-panel.getWidth()).setDuration(CLOSE_DURATION).withEndAction(() -> {
            dismiss();
            if (afterwards != null) {
                afterwards.run();
            }
        });
    }

    private void selectPage(Page selected) {
        lastPage = pages.indexOf(selected);
        for (Page page : pages) {
            page.tab.setActivated(page == selected);
        }
        if (selected.content.getParent() == null) {
            selected.updateStates();
            pageView.removeAllViews();
            pageView.addView(selected.content);
            pageView.scrollTo(0, 0);
        }
    }

    private <T extends View> T inflate(int layout, ViewGroup parent) {
        View view = LayoutInflater.from(getContext()).inflate(layout, parent, false);
        parent.addView(view);
        @SuppressWarnings("unchecked") T result = (T) view;
        return result;
    }

    public final class Page {
        private final View tab;
        private final LinearLayout content;
        private final List<Runnable> states = new ArrayList<>();

        private Page(int icon, int name) {
            Context context = getContext();
            tab = inflate(R.layout.side_menu_tab, tabs);
            ((ImageView) tab.findViewById(R.id.sideMenuTabIcon)).setImageResource(icon);
            ((TextView) tab.findViewById(R.id.sideMenuTabName)).setText(name);
            tab.setOnClickListener(v -> selectPage(this));
            // Without touch, moving to a tab is enough
            tab.setOnFocusChangeListener((v, focused) -> {
                if (focused) {
                    selectPage(this);
                }
            });

            content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
        }

        private void updateStates() {
            for (Runnable state : states) {
                state.run();
            }
        }

        public void addTitle(String text) {
            TextView title = new TextView(getContext(), null, 0, R.style.SideMenuText_Title);
            title.setText(text);
            content.addView(title);
        }

        public void addText(String text) {
            TextView view = new TextView(getContext(), null, 0, R.style.SideMenuText);
            view.setText(text);
            content.addView(view);
        }

        private View addRow(int icon, String name, String summary) {
            View row = inflate(R.layout.side_menu_row, content);
            ImageView iconView = row.findViewById(R.id.sideMenuRowIcon);
            iconView.setImageResource(icon);
            iconView.setVisibility(icon == 0 ? View.GONE : View.VISIBLE);
            setText(row.findViewById(R.id.sideMenuRowName), name);
            setText(row.findViewById(R.id.sideMenuRowSummary), summary);
            row.findViewById(R.id.sideMenuRowSwitch).setVisibility(View.GONE);
            row.findViewById(R.id.sideMenuRowRadio).setVisibility(View.GONE);
            return row;
        }

        public void addAction(int icon, String name, String summary, Runnable action) {
            addRow(icon, name, summary).setOnClickListener(v -> action.run());
        }

        /** Adds something that can be turned on and off. The menu stays open for it. */
        public void addSwitch(int icon, String name, String summary, State state, Runnable toggle) {
            View row = addRow(icon, name, summary);
            View iconView = row.findViewById(R.id.sideMenuRowIcon);
            SwitchCompat switchView = row.findViewById(R.id.sideMenuRowSwitch);
            switchView.setVisibility(View.VISIBLE);
            states.add(() -> {
                switchView.setChecked(state.isOn());
                iconView.setActivated(state.isOn());
            });
            row.setOnClickListener(v -> {
                toggle.run();
                updateStates();
            });
        }

        /** Adds one of several options to choose from. */
        public void addOption(String name, State chosen, Runnable choose) {
            View row = addRow(0, name, null);
            RadioButton radioButton = row.findViewById(R.id.sideMenuRowRadio);
            radioButton.setVisibility(View.VISIBLE);
            states.add(() -> radioButton.setChecked(chosen.isOn()));
            row.setOnClickListener(v -> {
                choose.run();
                updateStates();
            });
        }

        /** Adds an area for small buttons next to each other, for {@link #addButton}. */
        public ViewGroup addButtonArea() {
            ChipGroup area = new ChipGroup(getContext());
            int spacing = Math.round(8 * getContext().getResources().getDisplayMetrics().density);
            area.setChipSpacing(spacing);
            area.setPadding(spacing, 0, 0, spacing);
            content.addView(area);
            return area;
        }

        public void addButton(ViewGroup area, String name, Runnable action) {
            TextView button = new TextView(getContext(), null, 0, R.style.SideMenuText_Button);
            button.setText(name);
            button.setOnClickListener(v -> action.run());
            area.addView(button);
        }
    }
}
