package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

/** One place that decides how every screen looks. */
public class Design {
    public static final String[] THEMES = {"Midnight", "Paper", "Ocean", "Rose"};
    public static final String[] FONTS = {"Serif", "Sans", "Condensed", "Mono"};
    private static final String[] FAMILIES = {"serif", "sans-serif-medium", "sans-serif-condensed", "monospace"};
    public static final String[] SIZES = {"Small", "Normal", "Large"};
    private static final float[] SCALES = {0.9f, 1f, 1.15f};
    public static final String[] SHAPES = {"Sharp", "Soft", "Round"};
    private static final int[] RADII = {2, 14, 28};
    private static final float[] TRACKS = {0f, 0.05f, 0.10f};
    private static final float[] DENSITIES = {1f, 0.8f, 1.25f};
    // background, surface, text, secondary text, accent
    private static final int[][] PALETTES = {
            {0xFF0E1116, 0xFF181D25, 0xFFF5F7FA, 0xFF8C98A9, 0xFF6EE7C8},
            {0xFFF4EFE6, 0xFFFFFBF4, 0xFF1C1B19, 0xFF6F685E, 0xFFB93A0A},
            {0xFF071B2C, 0xFF0E2A42, 0xFFEAF6FF, 0xFF8FB0C8, 0xFF5CC8FF},
            {0xFF21121A, 0xFF321C28, 0xFFFFEFF5, 0xFFC29AAB, 0xFFFF7FAA}};

    public final int bg, surface, ink, muted, accent, onAccent, top;
    public final int theme, font, size, shape, customAccent, style;
    public final int fxGlow, fxShine, fxInner, fxGrain, fxAurora, fxBlur, press, motion, icons;
    public final float density;
    public final float radiusDp;
    public final String family;
    public final Styles.Spec spec;

    private Design(Context c) {
        SharedPreferences p = store(c);
        theme = Math.min(Math.max(p.getInt("theme", 0), 0), PALETTES.length - 1);
        font = p.getInt("font", 0);
        size = p.getInt("size", 1);
        shape = p.getInt("shape", 1);
        customAccent = p.getInt("accent", 0);
        int chosen = p.getInt("style", 0);
        style = chosen >= 1 && chosen <= Styles.ALL.length ? chosen : 0;
        Styles.Spec base = style == 0 ? classic(PALETTES[theme]) : Styles.ALL[style - 1];
        int mode = p.getInt("mode", 0);
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        boolean wantLight = mode == 1 || (mode == 3 && !night) || (mode == 0 && Color.luminance(base.bg) > 0.5f);
        Styles.Spec s = Styles.variant(base, wantLight).copy();
        if (p.contains("cBg")) s.bg = p.getInt("cBg", 0);
        if (p.contains("cSurface")) s.surface = p.getInt("cSurface", 0);
        if (p.contains("cInk")) {
            s.ink = p.getInt("cInk", 0);
            s.muted = Styles.mix(s.ink, s.bg, 0.45f);
        }
        if (p.contains("cBorder")) s.border = p.getInt("cBorder", 0);
        if (p.contains("opacity")) {
            int percent = Math.min(100, Math.max(10, p.getInt("opacity", 100)));
            s.surface = (s.surface & 0x00FFFFFF) | (Math.round(255f * percent / 100f) << 24);
        }
        if (p.contains("depth")) s.elevation = p.getInt("depth", 0);
        if (p.contains("stroke")) s.stroke = p.getInt("stroke", 0);
        if (p.contains("radius")) s.radius = p.getInt("radius", 0);
        else if (p.contains("shape")) s.radius = RADII[Math.min(Math.max(shape, 0), 2)];
        if (p.contains("track")) s.spacing = TRACKS[Math.min(Math.max(p.getInt("track", 0), 0), 2)];
        if (style == 0 && new PreferencesManager(c).isPureBlack() && Color.luminance(s.bg) < 0.5f) s.bg = Color.BLACK;
        accent = customAccent != 0 ? customAccent : s.accent;
        s.accent = accent;
        spec = s;
        bg = s.bg;
        surface = s.surface;
        ink = s.ink;
        muted = s.muted;
        onAccent = Color.luminance(accent) > 0.35f ? Color.BLACK : Color.WHITE;
        radiusDp = s.radius;
        family = p.contains("font") ? FAMILIES[Math.min(Math.max(font, 0), 3)] : s.font;
        top = s.wash == 0f ? bg
                : Styles.mix(bg, accent, Color.luminance(bg) > 0.5f ? s.wash * 0.7f : s.wash);
        fxGlow = level(p, "fxGlow");
        fxShine = level(p, "fxShine");
        fxInner = level(p, "fxInner");
        fxGrain = level(p, "fxGrain");
        fxAurora = level(p, "fxAurora");
        fxBlur = level(p, "fxBlur");
        press = Math.min(Math.max(p.getInt("press", 0), 0), 1);
        motion = Math.min(Math.max(p.getInt("motion", 0), 0), 2);
        icons = Math.min(Math.max(p.getInt("icons", 0), 0), 2);
        density = DENSITIES[Math.min(Math.max(p.getInt("density", 0), 0), 2)];
    }

    private static int level(SharedPreferences p, String key) {
        return Math.min(Math.max(p.getInt(key, 0), 0), 3);
    }

    private static Styles.Spec classic(int[] p) {
        return new Styles.Spec("Classic", "Your original look, with four colour themes", Styles.SOLID,
                p[0], p[1], p[2], p[3], p[4], 0, 14, 0, 0, "serif", 0f, 0.14f, false);
    }

    /** The original look, shown as the first choice in the Studio. */
    public static Styles.Spec classicSpec(Context c) {
        return classic(PALETTES[Math.min(Math.max(store(c).getInt("theme", 0), 0), PALETTES.length - 1)]);
    }

    public static Design of(Context c) {
        return new Design(c);
    }

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences("design", Context.MODE_PRIVATE);
    }

    public static void set(Context c, String key, int value) {
        store(c).edit().putInt(key, value).apply();
    }

    public static void reset(Context c) {
        store(c).edit().clear().apply();
    }

    /** Changes whenever the look changes. */
    public String stamp() {
        return style + "," + theme + "," + font + "," + size + "," + shape + "," + accent + "," + bg
                + "," + family + "," + radiusDp;
    }

    public boolean isLight() {
        return Color.luminance(bg) > 0.5f;
    }

    /** What sits behind every screen. */
    public Drawable windowBackground(float density) {
        return Styles.backdrop(spec, density, top, fxAurora, fxGrain);
    }

    /** Styles a view and everything inside it, including children added later. */
    public static void apply(View view) {
        new Design(view.getContext()).style(view);
    }

    private void style(View v) {
        if (v.getTag(R.id.design_done) != null) return;
        v.setTag(R.id.design_done, true);
        float d = v.getResources().getDisplayMetrics().density;
        Drawable back = v.getBackground();
        if (back instanceof GradientDrawable) {
            boolean oval = ((GradientDrawable) back).getShape() == GradientDrawable.OVAL;
            int pl = v.getPaddingLeft(), pt = v.getPaddingTop(), pr = v.getPaddingRight(), pb = v.getPaddingBottom();
            v.setBackground(oval ? Styles.avatar(spec, d)
                    : Styles.finish(Styles.surface(spec, spec.surface, radiusDp * d, d), radiusDp * d, d, fxShine, fxInner));
            v.setPadding(Math.round(pl * density), Math.round(pt * density),
                    Math.round(pr * density), Math.round(pb * density));
            if (!oval && spec.elevation > 0) v.setElevation(spec.elevation * d);
        } else if (v.getClass() == View.class && back instanceof ColorDrawable) {
            v.setBackgroundColor((muted & 0x00FFFFFF) | 0x40000000);
        }

        if (v instanceof CheckBox) {
            ((CheckBox) v).setTextColor(ink);
            ((CheckBox) v).setButtonTintList(ColorStateList.valueOf(accent));
        } else if (v instanceof Button) {
            button((Button) v, d);
        } else if (v instanceof EditText) {
            ((EditText) v).setTextColor(ink);
            ((EditText) v).setHintTextColor(muted);
        } else if (v instanceof TextView) {
            text((TextView) v);
        } else if (v instanceof android.widget.ImageButton) {
            ((android.widget.ImageButton) v).setColorFilter(icons == 1 ? accent : icons == 2 ? muted : ink);
        } else if (v instanceof SeekBar) {
            ((SeekBar) v).setThumbTintList(ColorStateList.valueOf(accent));
            ((SeekBar) v).setProgressTintList(ColorStateList.valueOf(accent));
        }

        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) style(group.getChildAt(i));
            group.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                public void onChildViewAdded(View parent, View child) {
                    style(child);
                }

                public void onChildViewRemoved(View parent, View child) {
                }
            });
        }
    }

    private void text(TextView t) {
        int color = t.getCurrentTextColor();
        if (color == t.getContext().getColor(R.color.muted)) t.setTextColor(muted);
        else if (color == t.getContext().getColor(R.color.accent)) t.setTextColor(accent);
        else t.setTextColor(ink);
        float sp = t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity;
        if (sp >= 17 || spec.fullFont) t.setTypeface(Typeface.create(family, Typeface.NORMAL));
        if (spec.spacing > 0) t.setLetterSpacing(spec.spacing);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, t.getTextSize() * SCALES[size]);
    }

    private void button(Button b, float d) {
        int color = b.getCurrentTextColor();
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX, b.getTextSize() * SCALES[size]);
        if (spec.fullFont) b.setTypeface(Typeface.create(family, Typeface.NORMAL));
        if (spec.spacing > 0) b.setLetterSpacing(spec.spacing);
        if (color == b.getContext().getColor(R.color.accent)) {
            b.setTextColor(accent);
            return;
        }
        boolean primary = color == b.getContext().getColor(R.color.bg);
        float r = radiusDp * d;
        Drawable normal;
        switch (spec.kind) {
            case Styles.SOLID:
            case Styles.RULE: {
                GradientDrawable g = fill(primary ? accent : Color.TRANSPARENT, r);
                if (!primary) g.setStroke(Math.round(d), spec.kind == Styles.RULE ? ink : muted);
                normal = g;
                break;
            }
            default:
                normal = Styles.surface(spec, primary ? accent : spec.surface, r, d);
        }
        if (primary) normal = Styles.finish(normal, r, d, fxShine, fxInner);
        GradientDrawable off = fill(Color.TRANSPARENT, r);
        off.setStroke(Math.round(d), (muted & 0x00FFFFFF) | 0x40000000);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, off);
        states.addState(new int[]{}, normal);
        int pl = b.getPaddingLeft(), pt = b.getPaddingTop(), pr = b.getPaddingRight(), pb = b.getPaddingBottom();
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44888888), states, fill(Color.WHITE, r)));
        b.setPadding(pl, Math.round(pt * density), pr, Math.round(pb * density));
        if (primary && fxGlow > 0) {
            b.setElevation(fxGlow * 3 * d);
            if (Build.VERSION.SDK_INT >= 28) {
                b.setOutlineSpotShadowColor(accent);
                b.setOutlineAmbientShadowColor(accent);
            }
        }
        if (press == 1) {
            b.setOnTouchListener((view, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start();
                else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                return false;
            });
        }
        b.setTextColor(new ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{muted, primary ? onAccent : ink}));
    }

    private static GradientDrawable fill(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }
}