package com.callertune.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The bottom navigation shared by the main screens. Styled by the chosen Appearance Studio look. */
public final class NavBar {
    private static final String TAG = "callertune-nav";
    private static final int HEIGHT_DP = 74;

    private static final String[] LABELS = {"Home", "Contacts", "Recents", "Keypad", "Tunes"};
    private static final int[] ICONS = {R.drawable.ic_nav_home, R.drawable.ic_nav_people,
            R.drawable.ic_nav_recents, R.drawable.ic_nav_keypad, R.drawable.ic_nav_tune};
    private static final Class<?>[] SCREENS = {MainActivity.class, PhoneContactsActivity.class,
            RecentsActivity.class, KeypadActivity.class, CallerTuneActivity.class};

    private NavBar() {
    }

    private static int tabOf(Activity activity) {
        for (int i = 0; i < SCREENS.length; i++) {
            if (SCREENS[i] == activity.getClass()) return i;
        }
        return -1;
    }

    /** Adds the bar to a main screen once. Other screens are left alone. */
    public static void attach(Activity activity) {
        int current = tabOf(activity);
        if (current < 0) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0 || !(content.getChildAt(0) instanceof ViewGroup)) return;
        ViewGroup first = (ViewGroup) content.getChildAt(0);
        // With a wallpaper the screen sits inside an extra layer; its own frame is the last child.
        ViewGroup frame = first.getFitsSystemWindows() ? first
                : (ViewGroup) first.getChildAt(first.getChildCount() - 1);
        for (int i = 0; i < frame.getChildCount(); i++) {
            if (TAG.equals(frame.getChildAt(i).getTag())) return;
        }
        float dp = activity.getResources().getDisplayMetrics().density;
        View screen = frame.getChildAt(0);
        screen.setPadding(screen.getPaddingLeft(), screen.getPaddingTop(), screen.getPaddingRight(),
                screen.getPaddingBottom() + Math.round(HEIGHT_DP * dp));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        frame.addView(build(activity, current), params);
    }

    private static View build(Activity activity, int current) {
        Design design = Design.of(activity);
        float dp = activity.getResources().getDisplayMetrics().density;
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setTag(TAG);
        // Stops the Studio styling pass from restyling the bar's own colours.
        bar.setTag(R.id.design_done, true);
        bar.setBackgroundColor(design.surface);
        bar.setClickable(true);

        View line = new View(activity);
        line.setBackgroundColor((design.muted & 0x00FFFFFF) | 0x40000000);
        bar.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Math.round(6 * dp), 0, Math.round(8 * dp));
        bar.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TypedArray ripple = activity.obtainStyledAttributes(
                new int[]{android.R.attr.selectableItemBackgroundBorderless});
        for (int i = 0; i < LABELS.length; i++) {
            boolean selected = i == current;
            int color = selected ? design.accent : design.muted;

            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setMinimumHeight(Math.round(56 * dp));
            item.setBackground(ripple.getDrawable(0).getConstantState().newDrawable());
            item.setFocusable(true);
            item.setClickable(true);
            item.setSelected(selected);
            item.setContentDescription(LABELS[i] + (selected ? ", selected" : ""));

            FrameLayout pill = new FrameLayout(activity);
            if (selected) {
                GradientDrawable shape = new GradientDrawable();
                shape.setCornerRadius(16 * dp);
                shape.setColor((design.accent & 0x00FFFFFF) | 0x33000000);
                pill.setBackground(shape);
            }
            ImageView icon = new ImageView(activity);
            icon.setImageResource(ICONS[i]);
            icon.setImageTintList(ColorStateList.valueOf(color));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            pill.addView(icon, new FrameLayout.LayoutParams(Math.round(24 * dp), Math.round(24 * dp), Gravity.CENTER));
            item.addView(pill, new LinearLayout.LayoutParams(Math.round(60 * dp), Math.round(32 * dp)));

            TextView label = new TextView(activity);
            label.setText(LABELS[i]);
            label.setTextSize(11);
            label.setTextColor(color);
            label.setSingleLine(true);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (selected) label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin = Math.round(2 * dp);
            item.addView(label, labelParams);

            int target = i;
            item.setOnClickListener(v -> go(activity, current, target));
            row.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        ripple.recycle();
        return bar;
    }

    private static void go(Activity activity, int current, int target) {
        if (target == current) return;
        Intent intent = new Intent(activity, SCREENS[target]);
        if (target == 0) {
            // Home is the bottom of the stack: going there closes every tab above it.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else {
            activity.startActivity(intent);
            // Tabs replace each other, so Back always returns to Home and nothing piles up.
            if (current != 0) activity.finish();
        }
        activity.overridePendingTransition(0, 0);
    }
}