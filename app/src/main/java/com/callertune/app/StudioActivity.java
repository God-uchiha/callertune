package com.callertune.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Set;

/** Every control here is saved and changes the app. */
public class StudioActivity extends BaseActivity {
    private static final int REQUEST_PICTURE = 71;
    private static final Set<String> OPEN = new HashSet<>();
    private static final String[] LEVELS = {"Off", "Soft", "Medium", "Strong"};

    static {
        OPEN.add("Design style");
    }

    private LinearLayout studio, body;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_studio);
        studio = findViewById(R.id.studio);
        scroll = (ScrollView) studio.getParent();
        Design design = Design.of(this);

        label("Live preview");
        Contact sample = new Contact();
        sample.name = "Preview contact";
        sample.ringtone = "preview";
        View row = getLayoutInflater().inflate(R.layout.item_contact, studio, false);
        ContactRow.bind(row, sample, "Your ringtone name");
        add(row);
        add(playerSample());
        add(button("Restore previous look", false, v -> {
            if (Looks.undo(this)) recreate();
            else toast("Nothing to restore.");
        }));

        section("Design style");
        text("Each style changes how cards, buttons, type and the backdrop are built, not just the colours. "
                + "Tap one to use it everywhere.");
        for (int i = 0; i <= Styles.ALL.length; i++) add(tile(i, design.style));

        section("Light and dark");
        choices("Mode", "mode", new String[]{"Style's own", "Light", "Dark", "Follow phone"},
                Looks.get(this, "mode"), false);

        section("Colour system");
        if (design.style == 0) choices("Classic colour theme", "theme", Design.THEMES, design.theme, false);
        accent(design);
        colorField("Background", "cBg");
        colorField("Surface (cards)", "cSurface");
        colorField("Text", "cInk");
        colorField("Border and lines", "cBorder");

        section("Surface and materials");
        choices("Corner preset", "shape", Design.SHAPES, design.shape, true);
        slider("Corner radius", "radius", 0, 40, design.spec.radius, " dp");
        slider("Card depth (shadow)", "depth", 0, 14, design.spec.elevation, " dp");
        slider("Border width", "stroke", 0, 4, design.spec.stroke, " dp");
        slider("Surface opacity", "opacity", 10, 100, Math.round(Color.alpha(design.spec.surface) * 100f / 255f), " %");

        section("Visual effects");
        text("All off unless you turn them on. Strong levels cost a little battery on older phones.");
        choices("Glow on main buttons", "fxGlow", LEVELS, Looks.get(this, "fxGlow"), false);
        choices("Edge light (reflection)", "fxShine", LEVELS, Looks.get(this, "fxShine"), false);
        choices("Inner shadow", "fxInner", LEVELS, Looks.get(this, "fxInner"), false);
        choices("Paper grain on the background", "fxGrain", LEVELS, Looks.get(this, "fxGrain"), false);
        choices("Colour glow behind screens", "fxAurora", LEVELS, Looks.get(this, "fxAurora"), false);
        choices("Blur your wallpaper", "fxBlur", LEVELS, Looks.get(this, "fxBlur"), false);

        section("Typography");
        choices("Heading font", "font", Design.FONTS, design.font, true);
        choices("Text size", "size", Design.SIZES, design.size, false);
        choices("Letter spacing", "track", new String[]{"None", "Wide", "Wider"}, Looks.get(this, "track"), true);

        section("Icons");
        choices("Icon colour", "icons", new String[]{"Text colour", "Accent", "Muted"}, Looks.get(this, "icons"), false);

        section("Animation and motion");
        choices("Screen transitions", "motion", new String[]{"Subtle", "Off", "Expressive"},
                Looks.get(this, "motion"), false);
        choices("Button press feedback", "press", new String[]{"Off", "Shrink on press"},
                Looks.get(this, "press"), false);

        section("Layout and density");
        choices("Spacing", "density", new String[]{"Comfortable", "Compact", "Spacious"},
                Looks.get(this, "density"), false);
        choices("Home layout", "home", new String[]{"Editorial", "Recent first", "Simple"},
                Looks.get(this, "home"), false);
        choices("\"Everyone else\" on Home", "everyone", new String[]{"Show", "Hide"},
                Looks.get(this, "everyone"), false);

        section("Wallpaper");
        add(button("Choose a picture", true, v -> pickPicture()));
        if (Wallpaper.file(this).exists()) {
            choices("Picture strength", "dim", new String[]{"Faint", "Medium", "Strong"},
                    Looks.get(this, "dim"), false);
            add(button("Remove picture", false, v -> {
                Wallpaper.remove(this);
                recreate();
            }));
        }

        section("Custom themes");
        savedLooks();

        body = null;
        studio.addView(button("Reset appearance", false, v -> {
            Looks.reset(this);
            Wallpaper.remove(this);
            recreate();
        }));

        if (state != null) {
            int y = state.getInt("scroll");
            scroll.post(() -> scroll.scrollTo(0, y));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("scroll", scroll.getScrollY());
    }

    private void add(View view) {
        (body != null ? body : studio).addView(view);
    }

    /** A heading that opens and closes its group, so Settings stays tidy. */
    private void section(String title) {
        body = null;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        boolean open = OPEN.contains(title);
        box.setVisibility(open ? View.VISIBLE : View.GONE);
        Button header = button((open ? "\u25BE  " : "\u25B8  ") + title, false, null);
        header.setOnClickListener(v -> {
            boolean show = box.getVisibility() != View.VISIBLE;
            box.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) OPEN.add(title);
            else OPEN.remove(title);
            header.setText((show ? "\u25BE  " : "\u25B8  ") + title);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(12);
        studio.addView(header, params);
        studio.addView(box);
        body = box;
    }

    private void text(String value) {
        TextView note = new TextView(this);
        note.setText(value);
        note.setTextColor(getColor(R.color.muted));
        note.setPadding(0, dp(8), 0, dp(4));
        add(note);
    }

    private void accent(Design design) {
        label("Accent colour (HEX)");
        EditText hex = field("#FF8800");
        if (design.customAccent != 0) hex.setText(String.format("#%06X", design.customAccent & 0xFFFFFF));
        add(button("Apply colour", true, v -> {
            String value = hex.getText().toString().trim().replace("#", "");
            if (!value.matches("[0-9a-fA-F]{6}")) {
                toast("Enter 6 characters, for example #FF8800.");
                return;
            }
            save("accent", 0xFF000000 | Integer.parseInt(value, 16));
        }));
        add(button("Use style colour", false, v -> save("accent", 0)));
    }

    private void colorField(String title, String key) {
        label(title + " (HEX)");
        EditText hex = field("#RRGGBB");
        boolean chosen = Looks.has(this, key);
        if (chosen) hex.setText(String.format("#%06X", Looks.get(this, key) & 0xFFFFFF));
        add(button("Apply", true, v -> {
            String value = hex.getText().toString().trim().replace("#", "");
            if (!value.matches("[0-9a-fA-F]{6}")) {
                toast("Enter 6 characters, for example #1A2B3C.");
                return;
            }
            save(key, 0xFF000000 | Integer.parseInt(value, 16));
        }));
        if (chosen) {
            add(button("Use style colour", false, v -> {
                Looks.clear(this, key);
                recreate();
            }));
        }
    }

    private void slider(String title, String key, int min, int max, int fallback, String unit) {
        boolean chosen = Looks.has(this, key);
        int value = Math.min(max, Math.max(min, chosen ? Looks.get(this, key) : fallback));
        TextView head = new TextView(this);
        head.setText(title + ": " + value + unit + (chosen ? "" : "   (style default)"));
        head.setTextColor(getColor(R.color.muted));
        head.setPadding(0, dp(14), 0, 0);
        add(head);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                head.setText(title + ": " + (progress + min) + unit);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seek) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seek) {
                save(key, seek.getProgress() + min);
            }
        });
        add(bar);
        if (chosen) {
            add(button("Use style default", false, v -> {
                Looks.clear(this, key);
                recreate();
            }));
        }
    }

    private void savedLooks() {
        label("Save everything above as a custom theme");
        EditText name = field("Name this theme");
        add(button("Save as custom theme", true, v -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty()) {
                toast("Give the theme a name first.");
                return;
            }
            Looks.save(this, value);
            recreate();
        }));
        for (String saved : Looks.names(this)) {
            LinearLayout line = new LinearLayout(this);
            add(line);
            line.addView(button(saved, false, v -> {
                Looks.use(this, saved);
                recreate();
            }), weight(2));
            line.addView(button("Rename", false, v -> rename(saved)), weight(1));
            line.addView(button("Delete", false, v -> {
                Looks.delete(this, saved);
                recreate();
            }), weight(1));
        }
    }

    private void pickPicture() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try {
            startActivityForResult(intent, REQUEST_PICTURE);
        } catch (ActivityNotFoundException e) {
            toast("No file picker is available on this phone.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != REQUEST_PICTURE || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri source = data.getData();
        runAsync(() -> {
            Wallpaper.save(getApplicationContext(), source);
            return true;
        }, done -> recreate());
    }

    private void save(String key, int value) {
        Looks.set(this, key, value);
        recreate();
    }

    private EditText field(String hint) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setHint(hint);
        add(field);
        return field;
    }

    private void label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(getColor(R.color.muted));
        view.setPadding(0, dp(18), 0, 8);
        add(view);
    }

    private Button button(String text, boolean filled, View.OnClickListener click) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(getColor(filled ? R.color.bg : R.color.white));
        if (click != null) button.setOnClickListener(click);
        return button;
    }

    private static LinearLayout.LayoutParams weight(int share) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, share);
        params.setMargins(6, 6, 6, 6);
        return params;
    }

    private void choices(String title, String key, String[] names, int selected, boolean allowDefault) {
        label(title);
        boolean chosen = !allowDefault || Looks.has(this, key);
        LinearLayout line = null;
        int count = names.length + (allowDefault ? 1 : 0);
        for (int i = 0; i < count; i++) {
            if (i % 2 == 0) {
                line = new LinearLayout(this);
                add(line);
            }
            if (i == names.length) {
                line.addView(button("Style default", !chosen, v -> {
                    Looks.clear(this, key);
                    recreate();
                }), weight(1));
            } else {
                int value = i;
                line.addView(button(names[i], chosen && i == selected, v -> save(key, value)), weight(1));
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void rename(String old) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(old);
        new AlertDialog.Builder(this).setTitle("Rename theme").setView(input)
                .setPositiveButton("Rename", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (!Looks.rename(this, old, value)) {
                        toast("That name is empty or already used.");
                        return;
                    }
                    recreate();
                }).setNegativeButton("Cancel", null).show();
    }

    /** A sample of what the music player area looks like in the current style. */
    private View playerSample() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView title = new TextView(this);
        title.setText("Midnight drive.mp3");
        title.setTextSize(18);
        card.addView(title);
        TextView time = new TextView(this);
        time.setText("0:42 / 2:10");
        time.setTextColor(getColor(R.color.muted));
        card.addView(time);
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(40);
        card.addView(bar);
        LinearLayout buttons = new LinearLayout(this);
        buttons.addView(button("Play", true, v -> toast("This is only a preview.")), weight(1));
        buttons.addView(button("Stop", false, v -> toast("This is only a preview.")), weight(1));
        card.addView(buttons);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        card.setLayoutParams(params);
        return card;
    }

    /** One style, drawn in its own colours and materials. */
    private View tile(int index, int current) {
        Styles.Spec spec = index == 0 ? Design.classicSpec(this) : Styles.ALL[index - 1];
        float d = getResources().getDisplayMetrics().density;
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackground(Styles.backdrop(spec, d, spec.bg, 0, 0));
        wrap.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(Styles.surface(spec, spec.surface, spec.radius * d, d));
        if (spec.elevation > 0) card.setElevation(spec.elevation * d);

        TextView name = new TextView(this);
        name.setText(spec.name + (index == current ? "   \u2713 in use" : ""));
        name.setTextSize(20);
        name.setTextColor(spec.ink);
        name.setTypeface(Typeface.create(spec.font, Typeface.NORMAL));
        name.setLetterSpacing(spec.spacing);
        card.addView(name);
        TextView tag = new TextView(this);
        tag.setText(spec.tagline);
        tag.setTextSize(13);
        tag.setTextColor(spec.muted);
        card.addView(tag);
        TextView chip = new TextView(this);
        chip.setText("Button");
        chip.setTextSize(14);
        chip.setTextColor(Color.luminance(spec.accent) > 0.35f ? Color.BLACK : Color.WHITE);
        chip.setPadding(dp(18), dp(8), dp(18), dp(8));
        chip.setBackground(Styles.surface(spec, spec.accent, spec.radius * d, d));
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chipParams.topMargin = dp(10);
        card.addView(chip, chipParams);
        wrap.addView(card);

        wrap.setTag(R.id.design_done, true);
        wrap.setOnClickListener(v -> save("style", index));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(12);
        wrap.setLayoutParams(params);
        return wrap;
    }
}