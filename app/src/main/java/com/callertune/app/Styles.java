package com.callertune.app;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;

import java.util.ArrayList;
import java.util.Random;

/** The fourteen design styles. Each one builds surfaces differently, not just in another colour. */
public class Styles {
    public static final int SOLID = 0, GLASS = 1, LIQUID = 2, NEU = 3, HARD = 4, GRAD = 5, CLAY = 6, RULE = 7;

    public static class Spec {
        public String name, tagline, font;
        public int kind, bg, surface, ink, muted, accent, border, radius, stroke, elevation;
        public float spacing, wash;
        public boolean fullFont;

        Spec(String name, String tagline, int kind, int bg, int surface, int ink, int muted, int accent,
             int border, int radius, int stroke, int elevation, String font, float spacing, float wash,
             boolean fullFont) {
            this.name = name;
            this.tagline = tagline;
            this.kind = kind;
            this.bg = bg;
            this.surface = surface;
            this.ink = ink;
            this.muted = muted;
            this.accent = accent;
            this.border = border;
            this.radius = radius;
            this.stroke = stroke;
            this.elevation = elevation;
            this.font = font;
            this.spacing = spacing;
            this.wash = wash;
            this.fullFont = fullFont;
        }

        public Spec copy() {
            return new Spec(name, tagline, kind, bg, surface, ink, muted, accent, border, radius, stroke,
                    elevation, font, spacing, wash, fullFont);
        }
    }

    // name, tagline, kind, bg, surface, ink, muted, accent, border, radius dp, stroke dp, elevation dp, font, letter spacing, top wash, font everywhere
    public static final Spec[] ALL = {
            new Spec("Glassmorphism", "Frosted panes floating over a glowing backdrop", GLASS,
                    0xFF0B1226, 0x2EFFFFFF, 0xFFF4F7FF, 0xFFA8B4D0, 0xFF8AB4FF, 0x59FFFFFF, 22, 1, 0,
                    "sans-serif-light", 0f, 0.2f, false),
            new Spec("Liquid Glass", "Bright, rounded, wet-looking glass", LIQUID,
                    0xFF070B18, 0x1AFFFFFF, 0xFFFFFFFF, 0xFFB4C0DC, 0xFF6FF0FF, 0x73FFFFFF, 30, 1, 0,
                    "sans-serif-medium", 0f, 0.2f, false),
            new Spec("Paper UI", "Warm paper sheets with a soft lift", SOLID,
                    0xFFF1EADB, 0xFFFFFCF5, 0xFF2A251E, 0xFF7B7263, 0xFFB4441C, 0x26000000, 3, 1, 2,
                    "serif", 0f, 0f, false),
            new Spec("Minimal", "White space, hairlines, nothing extra", SOLID,
                    0xFFFFFFFF, 0xFFFFFFFF, 0xFF101010, 0xFF8C8C8C, 0xFF101010, 0x1F000000, 0, 1, 0,
                    "sans-serif-light", 0.02f, 0f, false),
            new Spec("Neumorphism", "Soft shapes pressed out of one surface", NEU,
                    0xFFE2E7EE, 0xFFE2E7EE, 0xFF39424F, 0xFF7A8494, 0xFF5B7CFA, 0, 20, 0, 0,
                    "sans-serif-medium", 0f, 0f, false),
            new Spec("Skeuomorphic", "Leather, brass and bevelled edges", GRAD,
                    0xFF2B2420, 0xFF4B4037, 0xFFF3E7D5, 0xFFB7A692, 0xFFE2A93A, 0xFF7A6A5A, 12, 1, 6,
                    "serif", 0f, 0f, false),
            new Spec("Material Design", "Rounded tonal surfaces, calm and familiar", SOLID,
                    0xFFFEF7FF, 0xFFF3EDF7, 0xFF1D1B20, 0xFF625B71, 0xFF6750A4, 0, 24, 0, 1,
                    "sans-serif", 0f, 0f, false),
            new Spec("Flat Design", "Solid colour blocks, no shadows", SOLID,
                    0xFF2C3E50, 0xFF34495E, 0xFFFFFFFF, 0xFFBDC8D2, 0xFFE67E22, 0, 4, 0, 0,
                    "sans-serif-medium", 0f, 0f, false),
            new Spec("Claymorphism", "Puffy, friendly, pastel clay", CLAY,
                    0xFFFFE4EE, 0xFFFFF4F8, 0xFF4A2B3A, 0xFF9A6F84, 0xFFFF5F9E, 0, 32, 0, 0,
                    "sans-serif-medium", 0f, 0f, false),
            new Spec("Retro Digital", "Green-on-black terminal glow", SOLID,
                    0xFF050A06, 0xFF0A150C, 0xFF9DFFB2, 0xFF4FA866, 0xFF39FF14, 0x8039FF14, 0, 1, 0,
                    "monospace", 0.04f, 0.06f, true),
            new Spec("Editorial", "Newsprint, rules and serif headlines", RULE,
                    0xFFFAF7F0, 0xFFFAF7F0, 0xFF15120F, 0xFF6B645A, 0xFFC4271B, 0xFF15120F, 0, 0, 0,
                    "serif", 0f, 0f, false),
            new Spec("Dark Cinematic", "Near-black, amber light, wide titles", SOLID,
                    0xFF050507, 0xFF111116, 0xFFEDE6DA, 0xFF857E72, 0xFFE0A63C, 0x24FFFFFF, 6, 1, 8,
                    "sans-serif-condensed", 0.06f, 0.10f, false),
            new Spec("Premium", "Black and gold with a quiet shine", GRAD,
                    0xFF0C0C0E, 0xFF1D1C21, 0xFFF4EFE4, 0xFFA09888, 0xFFD4AF37, 0x66D4AF37, 18, 1, 6,
                    "serif", 0.02f, 0.08f, false),
            new Spec("Brutalist", "Hard edges, thick lines, offset shadows", HARD,
                    0xFFF3F0E8, 0xFFFFFFFF, 0xFF000000, 0xFF4A4A4A, 0xFFFF4B2B, 0xFF000000, 0, 2, 0,
                    "sans-serif-black", 0f, 0f, false)
    };

    public static int mix(int a, int b, float amount) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * amount),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * amount),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * amount));
    }

    private static int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round(255 * alpha) << 24);
    }

    private static int scaleAlpha(int color, float factor) {
        return (color & 0x00FFFFFF) | (Math.round(Color.alpha(color) * factor) << 24);
    }

    private static GradientDrawable fill(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private static GradientDrawable solid(Spec s, int base, float r, float d) {
        GradientDrawable g = fill(base, r);
        if (s.stroke > 0) g.setStroke(Math.round(s.stroke * d), s.border);
        return g;
    }

    /**
     * A card, panel or button face. Pass the style's surface colour for a card, or the
     * accent colour for a main button.
     */
    public static Drawable surface(Spec s, int base, float r, float d) {
        boolean tinted = base != s.surface;
        switch (s.kind) {
            case GLASS: {
                if (tinted) return solid(s, base, r, d);
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{s.surface, scaleAlpha(s.surface, 0.55f)});
                g.setCornerRadius(r);
                g.setStroke(Math.max(1, Math.round(d)), s.border);
                return g;
            }
            case LIQUID: {
                if (tinted) return solid(s, base, r, d);
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0x66FFFFFF, s.surface, 0x2EFFFFFF});
                g.setCornerRadius(r);
                g.setStroke(Math.round(1.5f * d), s.border);
                return g;
            }
            case NEU: {
                if (tinted) return solid(s, base, r, d);
                int o = Math.round(3 * d);
                boolean night = Color.luminance(s.bg) < 0.5f;
                LayerDrawable ld = new LayerDrawable(new Drawable[]{
                        fill(mix(s.bg, Color.BLACK, night ? 0.35f : 0.14f), r),
                        fill(mix(s.bg, Color.WHITE, night ? 0.10f : 0.75f), r),
                        fill(s.surface, r)});
                ld.setLayerInset(0, o + o / 2, o + o / 2, 0, 0);
                ld.setLayerInset(1, 0, 0, o + o / 2, o + o / 2);
                ld.setLayerInset(2, o, o, o, o);
                return ld;
            }
            case HARD: {
                GradientDrawable face = fill(base, r);
                face.setStroke(Math.round(s.stroke * d), s.border);
                LayerDrawable ld = new LayerDrawable(new Drawable[]{fill(s.border, r), face});
                int o = Math.round(4 * d);
                ld.setLayerInset(0, o, o, 0, 0);
                ld.setLayerInset(1, 0, 0, o, o);
                return ld;
            }
            case GRAD: {
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{mix(base, Color.WHITE, 0.10f), mix(base, Color.BLACK, 0.12f)});
                g.setCornerRadius(r);
                if (s.stroke > 0) g.setStroke(Math.round(s.stroke * d), s.border);
                return g;
            }
            case CLAY: {
                GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{mix(base, Color.WHITE, 0.45f), base});
                face.setCornerRadius(r);
                face.setStroke(Math.round(2 * d), 0x99FFFFFF);
                LayerDrawable ld = new LayerDrawable(new Drawable[]{fill(mix(base, Color.BLACK, 0.16f), r), face});
                int o = Math.round(6 * d);
                ld.setLayerInset(0, 0, o, 0, 0);
                ld.setLayerInset(1, 0, 0, 0, o);
                return ld;
            }
            case RULE: {
                if (tinted) return solid(s, base, r, d);
                LayerDrawable ld = new LayerDrawable(new Drawable[]{fill(s.surface, r), fill(s.border, 0)});
                ld.setLayerGravity(1, Gravity.TOP | Gravity.FILL_HORIZONTAL);
                ld.setLayerHeight(1, Math.round(2 * d));
                return ld;
            }
            default:
                return solid(s, base, r, d);
        }
    }

    /** The round picture frame behind contact initials. */
    public static Drawable avatar(Spec s, float d) {
        boolean clear = s.kind == GLASS || s.kind == LIQUID || s.kind == NEU || s.kind == RULE;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(clear ? mix(s.bg, s.accent, 0.30f) : s.surface);
        if (s.stroke > 0 && !clear) g.setStroke(Math.round(s.stroke * d), s.border);
        return g;
    }

    private static final int[] GRAIN = {0, 24, 44, 70};
    private static Bitmap grainLight, grainDark;

    /** What sits behind everything. Glass styles get colour glows to refract. */
    public static Drawable backdrop(Spec s, float d, int top, int aurora, int grain) {
        ArrayList<Drawable> layers = new ArrayList<>();
        if (s.kind == GLASS || s.kind == LIQUID) {
            layers.add(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{s.bg, mix(s.bg, s.accent, 0.22f), mix(s.bg, 0xFF7B5CFF, 0.30f)}));
            layers.add(blob(s.accent, 0.50f, 0.15f, 0.08f, 420 * d));
            layers.add(blob(0xFF9B6BFF, 0.45f, 0.95f, 0.90f, 480 * d));
        } else {
            layers.add(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, s.bg, s.bg}));
            if (aurora > 0) {
                layers.add(blob(s.accent, 0.12f * aurora, 0.12f, 0.05f, 380 * d));
                layers.add(blob(0xFF9B6BFF, 0.10f * aurora, 0.95f, 0.92f, 440 * d));
            }
        }
        if (grain > 0) {
            BitmapDrawable paper = grain(Color.luminance(s.bg) > 0.5f);
            paper.setAlpha(GRAIN[Math.min(grain, 3)]);
            layers.add(paper);
        }
        return layers.size() == 1 ? layers.get(0) : new LayerDrawable(layers.toArray(new Drawable[0]));
    }

    /** A small tile of random specks, repeated across the screen. */
    private static BitmapDrawable grain(boolean darkSpecks) {
        Bitmap tile = darkSpecks ? grainLight : grainDark;
        if (tile == null) {
            int[] pixels = new int[64 * 64];
            Random random = new Random(7);
            int v = darkSpecks ? 0 : 255;
            for (int i = 0; i < pixels.length; i++) pixels[i] = Color.argb(random.nextInt(256), v, v, v);
            tile = Bitmap.createBitmap(pixels, 64, 64, Bitmap.Config.ARGB_8888);
            if (darkSpecks) grainLight = tile;
            else grainDark = tile;
        }
        BitmapDrawable paper = new BitmapDrawable(Resources.getSystem(), tile);
        paper.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return paper;
    }

    private static Drawable blob(int color, float alpha, float cx, float cy, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[]{withAlpha(color, alpha), withAlpha(color, 0f)});
        g.setGradientRadius(radius);
        g.setGradientCenter(cx, cy);
        return g;
    }

    /** The same style in light or dark. Styles already in the wanted brightness are left alone. */
    public static Spec variant(Spec s, boolean light) {
        if ((Color.luminance(s.bg) > 0.5f) == light) return s;
        Spec v = s.copy();
        boolean glass = s.kind == GLASS || s.kind == LIQUID;
        if (light) {
            if (glass) {
                v.bg = 0xFFDCE6FF;
                v.surface = 0x99FFFFFF;
                v.ink = 0xFF16203A;
                v.muted = 0xFF5A6788;
                v.border = 0xCCFFFFFF;
            } else {
                v.bg = mix(Color.WHITE, s.accent, 0.05f);
                v.surface = Color.WHITE;
                v.ink = 0xFF14171C;
                v.muted = 0xFF646C78;
                v.border = 0x26000000;
            }
        } else {
            v.bg = mix(Color.BLACK, s.accent, 0.07f);
            v.surface = mix(v.bg, Color.WHITE, 0.08f);
            v.ink = 0xFFF2F4F7;
            v.muted = 0xFF9AA3AF;
            v.border = 0x33FFFFFF;
        }
        if (s.kind == NEU) v.surface = v.bg;
        if (s.kind == HARD || s.kind == RULE) v.border = v.ink;
        return v;
    }

    /** Adds a bright edge along the top and a dark edge along the bottom of a surface. */
    public static Drawable finish(Drawable base, float r, float d, int shine, int inner) {
        if (shine <= 0 && inner <= 0) return base;
        Drawable[] parts = new Drawable[1 + (shine > 0 ? 1 : 0) + (inner > 0 ? 1 : 0)];
        parts[0] = base;
        int next = 1, shineAt = -1, innerAt = -1;
        if (shine > 0) {
            parts[next] = fill(withAlpha(Color.WHITE, 0.10f * Math.min(shine, 3)), 0);
            shineAt = next++;
        }
        if (inner > 0) {
            parts[next] = fill(withAlpha(Color.BLACK, 0.12f * Math.min(inner, 3)), 0);
            innerAt = next;
        }
        LayerDrawable ld = new LayerDrawable(parts);
        int side = Math.round(Math.max(r * 0.6f, 2 * d));
        int line = Math.max(1, Math.round(1.5f * d));
        if (shineAt > 0) {
            ld.setLayerGravity(shineAt, Gravity.TOP | Gravity.FILL_HORIZONTAL);
            ld.setLayerHeight(shineAt, line);
            ld.setLayerInsetLeft(shineAt, side);
            ld.setLayerInsetRight(shineAt, side);
            ld.setLayerInsetTop(shineAt, Math.round(d));
        }
        if (innerAt > 0) {
            ld.setLayerGravity(innerAt, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
            ld.setLayerHeight(innerAt, Math.max(2, Math.round(2.5f * d)));
            ld.setLayerInsetLeft(innerAt, side);
            ld.setLayerInsetRight(innerAt, side);
            ld.setLayerInsetBottom(innerAt, Math.round(d));
        }
        return ld;
    }
}