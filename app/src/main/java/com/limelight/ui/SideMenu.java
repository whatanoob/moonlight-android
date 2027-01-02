package com.limelight.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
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

    /** Fills a page. Called again by {@link Page#refresh}. */
    public interface Content {
        void addTo(Page page);
    }

    public interface Value {
        int get();
    }

    public interface OnValue {
        void set(int value);
    }

    public interface Format {
        String toText(int value);
    }

    private static final int OPEN_DURATION = 200;
    private static final int CLOSE_DURATION = 150;
    private static final float DISABLED_ALPHA = 0.4f;

    private final Activity activity;
    private final View scrim;
    private final View panel;
    private final TextView title;
    private final TextView subtitle;
    private final LinearLayout tabs;
    private final ScrollView pageView;
    private final List<Page> pages = new ArrayList<>();
    private boolean atEnd;
    private int currentPage;
    private boolean closing;

    public SideMenu(Activity activity, String titleText, String subtitleText) {
        super(activity, R.style.SideMenuTheme);
        this.activity = activity;
        setContentView(R.layout.side_menu);

        scrim = findViewById(R.id.sideMenuScrim);
        scrim.setOnClickListener(v -> close(null));
        findViewById(R.id.sideMenuClose).setOnClickListener(v -> close(null));
        title = findViewById(R.id.sideMenuTitle);
        subtitle = findViewById(R.id.sideMenuSubtitle);
        setTitle(titleText);
        setSubtitle(subtitleText);
        tabs = findViewById(R.id.sideMenuTabs);
        pageView = findViewById(R.id.sideMenuPage);

        panel = findViewById(R.id.sideMenuPanel);
        ViewGroup.LayoutParams params = panel.getLayoutParams();
        int width = Math.min(params.width, activity.getResources().getDisplayMetrics().widthPixels * 9 / 10);
        params.width = width;
        // Only the background goes below the camera
        ViewCompat.setOnApplyWindowInsetsListener(panel, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            params.width = width + (atEnd ? safe.right : safe.left);
            view.setPadding(atEnd ? 0 : safe.left, safe.top, atEnd ? safe.right : 0, safe.bottom);
            return insets;
        });
    }

    public void setTitle(String text) {
        setText(title, text);
    }

    public void setSubtitle(String text) {
        setText(subtitle, text);
    }

    /** Puts the menu on the other side of the screen. */
    public void setAtEnd(boolean atEnd) {
        this.atEnd = atEnd;
        ((FrameLayout.LayoutParams) panel.getLayoutParams()).gravity = atEnd ? Gravity.END : Gravity.START;
        panel.setBackgroundResource(atEnd ? R.drawable.side_menu_background_end : R.drawable.side_menu_background);
    }

    /** Keeps what is next to the menu as it is, instead of darkening it. */
    public void setSeeThrough() {
        scrim.setBackground(null);
    }

    /** Shows a button below the pages, or none if the text is null. */
    public void setButton(String text, Runnable action) {
        TextView button = findViewById(R.id.sideMenuFooter);
        setText(button, text);
        button.setOnClickListener(v -> action.run());
    }

    private static void setText(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(text == null || text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    public Page addPage(int icon, int name, Content content) {
        Page page = new Page(icon, name, content);
        pages.add(page);
        return page;
    }

    /** @return the index of the page that is shown */
    public int getCurrentPage() {
        return currentPage;
    }

    /** Shows the menu with one of its pages. */
    public void show(int page) {
        currentPage = Math.max(0, Math.min(page, pages.size() - 1));
        // A single page needs no tabs
        ((View) tabs.getParent()).setVisibility(pages.size() > 1 ? View.VISIBLE : View.GONE);
        pageView.setPaddingRelative(toPixels(pages.size() > 1 ? 4 : 12), pageView.getPaddingTop(),
                pageView.getPaddingEnd(), pageView.getPaddingBottom());
        show();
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

        Page page = pages.get(currentPage);
        selectPage(page);
        page.tab.requestFocus();

        scrim.setAlpha(0);
        scrim.animate().alpha(1).setDuration(OPEN_DURATION);
        panel.setTranslationX(getHiddenTranslation());
        panel.animate().translationX(0).setDuration(OPEN_DURATION);
    }

    private float getHiddenTranslation() {
        int width = Math.max(panel.getWidth(), panel.getLayoutParams().width);
        return atEnd ? width : -width;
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
        panel.animate().translationX(getHiddenTranslation()).setDuration(CLOSE_DURATION).withEndAction(() -> {
            dismiss();
            if (afterwards != null) {
                afterwards.run();
            }
        });
    }

    private void selectPage(Page selected) {
        currentPage = pages.indexOf(selected);
        for (Page page : pages) {
            page.tab.setActivated(page == selected);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // The focus goes here if it is lost, which would otherwise show another page
                page.tab.setFocusedByDefault(page == selected);
            }
        }
        if (selected.view.getParent() == null) {
            selected.fill();
            pageView.removeAllViews();
            pageView.addView(selected.view);
            pageView.scrollTo(0, 0);
        }
    }

    private <T extends View> T inflate(int layout, ViewGroup parent) {
        View view = LayoutInflater.from(getContext()).inflate(layout, parent, false);
        parent.addView(view);
        @SuppressWarnings("unchecked") T result = (T) view;
        return result;
    }

    private int toPixels(float dp) {
        return Math.round(dp * getContext().getResources().getDisplayMetrics().density);
    }

    public final class Page {
        private final View tab;
        private final LinearLayout view;
        private final Content content;
        private final List<Runnable> states = new ArrayList<>();

        private Page(int icon, int name, Content content) {
            this.content = content;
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

            view = new LinearLayout(getContext());
            view.setOrientation(LinearLayout.VERTICAL);
        }

        private void fill() {
            view.removeAllViews();
            states.clear();
            content.addTo(this);
            updateStates();
        }

        /** Builds the page again, because it has other entries now. */
        public void refresh() {
            View focusedRow = view.getFocusedChild();
            if (focusedRow == null) {
                fill();
                return;
            }
            int index = view.indexOfChild(focusedRow);
            CharSequence name = getName(focusedRow);
            // Otherwise, the focus can move to another tab and show its page
            tab.requestFocus();
            fill();
            for (int i = 0; name != null && i < view.getChildCount(); i++) {
                if (name.equals(getName(view.getChildAt(i))) && view.getChildAt(i).requestFocus()) {
                    return;
                }
            }
            // It is gone, so continue close to where it was
            for (int i = Math.min(index, view.getChildCount() - 1); i >= 0; i--) {
                if (view.getChildAt(i).requestFocus()) {
                    return;
                }
            }
        }

        private CharSequence getName(View row) {
            TextView name = row.findViewById(R.id.sideMenuRowName);
            return name == null ? null : name.getText().toString();
        }

        /** Shows the current state of everything on the page. */
        public void updateStates() {
            for (Runnable state : states) {
                state.run();
            }
        }

        public void addTitle(String text) {
            TextView title = new TextView(getContext(), null, 0, R.style.SideMenuText_Title);
            title.setText(text);
            view.addView(title);
        }

        public void addText(String text) {
            TextView textView = new TextView(getContext(), null, 0, R.style.SideMenuText);
            textView.setText(text);
            view.addView(textView);
        }

        private View addRow(int icon, String name, String summary) {
            View row = inflate(R.layout.side_menu_row, view);
            ImageView iconView = row.findViewById(R.id.sideMenuRowIcon);
            iconView.setImageResource(icon);
            iconView.setVisibility(icon == 0 ? View.GONE : View.VISIBLE);
            setText(row.findViewById(R.id.sideMenuRowName), name);
            setText(row.findViewById(R.id.sideMenuRowSummary), summary);
            row.findViewById(R.id.sideMenuRowSwitch).setVisibility(View.GONE);
            row.findViewById(R.id.sideMenuRowEnd).setVisibility(View.GONE);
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

        /**
         * Adds something that can't be used right now.
         *
         * @param reason why it can't be used
         */
        public void addDisabled(int icon, String name, String reason) {
            View row = addRow(icon, name, reason);
            row.findViewById(R.id.sideMenuRowSwitch).setVisibility(View.VISIBLE);
            row.setAlpha(DISABLED_ALPHA);
            row.setEnabled(false);
            row.setFocusable(false);
        }

        /** Adds one of several options to choose from. The chosen one is highlighted. */
        public void addOption(int icon, String name, String summary, State chosen, Runnable choose) {
            View row = addRow(icon, name, summary);
            ImageView end = row.findViewById(R.id.sideMenuRowEnd);
            end.setImageResource(R.drawable.ic_side_menu_check);
            end.setActivated(true);
            states.add(() -> {
                boolean on = chosen.isOn();
                row.setActivated(on);
                row.setSelected(on);
                row.findViewById(R.id.sideMenuRowIcon).setActivated(on);
                end.setVisibility(on ? View.VISIBLE : View.GONE);
            });
            row.setOnClickListener(v -> {
                choose.run();
                updateStates();
            });
        }

        /** Adds an entry of a list that can be edited, with a button at its end. */
        public void addEditable(int icon, String name, String summary, Runnable edit, int endIcon, int endName, Runnable endAction) {
            View row = addRow(icon, name, summary);
            row.setOnClickListener(v -> edit.run());
            ImageView end = row.findViewById(R.id.sideMenuRowEnd);
            end.setVisibility(View.VISIBLE);
            end.setImageResource(endIcon);
            end.setContentDescription(getContext().getString(endName));
            end.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            end.setBackgroundResource(R.drawable.side_menu_item);
            end.setFocusable(true);
            end.setScaleType(ImageView.ScaleType.CENTER);
            ViewGroup.LayoutParams params = end.getLayoutParams();
            params.width = params.height = toPixels(40);
            end.setOnClickListener(v -> endAction.run());
        }

        /** Adds an area for small buttons next to each other, for {@link #addButton}. */
        public ViewGroup addButtonArea() {
            ChipGroup area = new ChipGroup(getContext());
            int spacing = toPixels(8);
            area.setChipSpacing(spacing);
            area.setPadding(spacing, spacing / 2, 0, spacing);
            view.addView(area);
            return area;
        }

        public View addButton(ViewGroup area, String name, Runnable action) {
            TextView button = new TextView(getContext(), null, 0, R.style.SideMenuText_Button);
            button.setText(name);
            button.setOnClickListener(v -> action.run());
            area.addView(button);
            return button;
        }

        /** Adds a button that is highlighted while it is the chosen one. */
        public View addChip(ViewGroup area, String name, State chosen, Runnable choose) {
            View chip = addButton(area, name, () -> {
                choose.run();
                updateStates();
            });
            states.add(() -> {
                chip.setActivated(chosen.isOn());
                chip.setSelected(chosen.isOn());
            });
            return chip;
        }

        /** Adds a small button with an icon that is highlighted while it is the chosen one. */
        public void addIcon(ViewGroup area, int icon, String name, State chosen, Runnable choose) {
            ImageView button = new ImageView(getContext());
            button.setLayoutParams(new ViewGroup.LayoutParams(toPixels(44), toPixels(44)));
            button.setBackgroundResource(R.drawable.side_menu_chip);
            button.setImageResource(icon);
            button.setScaleType(ImageView.ScaleType.CENTER);
            button.setContentDescription(name);
            button.setFocusable(true);
            button.setOnClickListener(v -> {
                choose.run();
                updateStates();
            });
            area.addView(button);
            states.add(() -> {
                button.setActivated(chosen.isOn());
                button.setSelected(chosen.isOn());
            });
        }

        /**
         * Adds a round button with a color.
         *
         * @param rgb  the color, or -1 for none
         * @param icon shown on top of it, or 0
         */
        public void addColor(ViewGroup area, int rgb, int icon, String name, State chosen, Runnable choose) {
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(rgb == -1 ? 0 : rgb | 0xFF000000);
            circle.setStroke(toPixels(1), 0xFF5A5A6A);
            Drawable ring = ContextCompat.getDrawable(getContext(), R.drawable.side_menu_color);

            ImageView button = new ImageView(getContext());
            button.setLayoutParams(new ViewGroup.LayoutParams(toPixels(42), toPixels(42)));
            button.setBackground(new LayerDrawable(new Drawable[]{ring, new InsetDrawable(circle, toPixels(5))}));
            button.setImageResource(icon);
            button.setScaleType(ImageView.ScaleType.CENTER);
            button.setContentDescription(name);
            button.setFocusable(true);
            button.setOnClickListener(v -> {
                choose.run();
                updateStates();
            });
            area.addView(button);
            states.add(() -> {
                button.setActivated(chosen.isOn());
                button.setSelected(chosen.isOn());
            });
        }

        /**
         * Adds a slider.
         *
         * @param onChange called for every step while it is moved
         * @param onDone   called once it was let go, if not null
         */
        public void addSlider(String name, String summary, int min, int max, int step,
                              Value value, Format format, OnValue onChange, Runnable onDone) {
            View row = inflate(R.layout.side_menu_slider, view);
            ((TextView) row.findViewById(R.id.sideMenuSliderName)).setText(name);
            setText(row.findViewById(R.id.sideMenuSliderSummary), summary);
            TextView valueText = row.findViewById(R.id.sideMenuSliderValue);
            SeekBar bar = row.findViewById(R.id.sideMenuSliderBar);
            bar.setContentDescription(name);
            bar.setMax((max - min) / step);
            states.add(() -> {
                int current = Math.max(min, Math.min(max, value.get()));
                bar.setProgress(Math.round((current - min) / (float) step));
                valueText.setText(format.toText(value.get()));
            });
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                private boolean sliding;

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                    sliding = true;
                    // The page must not scroll instead
                    seekBar.getParent().requestDisallowInterceptTouchEvent(true);
                }

                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) {
                        return;
                    }
                    onChange.set(min + progress * step);
                    valueText.setText(format.toText(value.get()));
                    // Controllers and accessibility services change the value without touching the slider
                    if (!sliding) {
                        finish();
                    }
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    sliding = false;
                    finish();
                }

                private void finish() {
                    if (onDone != null) {
                        onDone.run();
                    }
                }
            });
        }
    }
}
