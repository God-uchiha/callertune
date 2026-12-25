package com.callertune.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public abstract class BaseActivity extends Activity {
    /**
     * Four workers, not one: a single task stuck on a slow phone service must not freeze every other
     * screen. Idle workers end themselves after 30 seconds.
     */
    private static final ExecutorService IO = newPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long SLOW_MS = 15000;

    private static ExecutorService newPool() {
        AtomicInteger count = new AtomicInteger();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(), r -> new Thread(r, "callertune-io-" + count.incrementAndGet()));
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    protected PreferencesManager prefs;
    private String look;

    @Override
    protected void onCreate(Bundle state) {
        prefs = new PreferencesManager(this);
        super.onCreate(state);
        Design design = Design.of(this);
        look = design.stamp() + Looks.stamp(this);
        getWindow().setBackgroundDrawable(design.windowBackground(getResources().getDisplayMetrics().density));
        getWindow().setStatusBarColor(design.top);
        getWindow().setNavigationBarColor(design.bg);
        // A light look needs light dialogs, or their text cannot be read.
        if (design.isLight()) getTheme().applyStyle(R.style.DialogsLight, true);
        getWindow().getDecorView().setSystemUiVisibility(design.isLight()
                ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!look.equals(Design.of(this).stamp() + Looks.stamp(this))) recreate();
    }

    /** Used by android:onClick in the Home layout. */
    public void openStudio(View view) {
        open(StudioActivity.class);
    }

    /** Wraps the layout so it stays clear of system bars on every Android version. */
    @Override
    public void setContentView(int layout) {
        FrameLayout frame = new FrameLayout(this);
        frame.setFitsSystemWindows(true);
        LayoutInflater.from(this).inflate(layout, frame, true);
        Design design = Design.of(this);
        Bitmap picture = Wallpaper.load(this);
        if (picture == null) {
            super.setContentView(frame);
        } else {
            // Picture at the back, a tint of the theme colour over it, then the screen.
            FrameLayout root = new FrameLayout(this);
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int blur = design.fxBlur;
            if (blur > 0 && Build.VERSION.SDK_INT >= 31) {
                float radius = new float[]{0, 12, 24, 40}[blur];
                image.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
                image.setImageBitmap(picture);
            } else if (blur > 0) {
                // Older phones: shrink the picture, then let it stretch back up soft.
                int divide = new int[]{1, 8, 14, 24}[blur];
                image.setImageBitmap(Bitmap.createScaledBitmap(picture, Math.max(8, picture.getWidth() / divide),
                        Math.max(8, picture.getHeight() / divide), true));
            } else {
                image.setImageBitmap(picture);
            }
            root.addView(image);
            int[] alpha = {0xD9, 0xB3, 0x8C};
            View tint = new View(this);
            tint.setBackgroundColor((design.bg & 0x00FFFFFF) | (alpha[Looks.get(this, "dim")] << 24));
            root.addView(tint);
            root.addView(frame);
            super.setContentView(root);
        }
        Design.apply(frame);
        if (layout == R.layout.activity_main) HomeLayout.arrange(this);
        View content = frame.getChildAt(0);
        if (design.motion != 1) {
            boolean bold = design.motion == 2;
            content.setAlpha(0f);
            content.setTranslationY((bold ? 32 : 16) * getResources().getDisplayMetrics().density);
            content.animate().alpha(1f).translationY(0).setDuration(bold ? 420 : 220)
                    .setInterpolator(bold ? new OvershootInterpolator(0.9f) : new DecelerateInterpolator()).start();
        }
        View back = findViewById(R.id.back);
        if (back != null) back.setOnClickListener(v -> finish());
    }

    protected void open(Intent intent) {
        startActivity(intent);
        if (Design.of(this).motion == 1) overridePendingTransition(0, 0);
        else overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    protected void open(Class<?> screen) {
        open(new Intent(this, screen));
    }

    protected void setText(int id, CharSequence value) {
        ((TextView) findViewById(id)).setText(value);
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected <T> void runAsync(Callable<T> work, Consumer<T> done) {
        String screen = getClass().getSimpleName();
        AtomicBoolean finished = new AtomicBoolean();
        // If a task runs this long, keep a record so the cause can be found later.
        Runnable slow = () -> {
            if (!finished.get()) Diagnostics.note("Background task on " + screen + " is taking over "
                    + SLOW_MS / 1000 + " seconds");
        };
        MAIN.postDelayed(slow, SLOW_MS);
        IO.execute(() -> {
            try {
                T result = work.call();
                finish(finished, slow);
                runOnUiThread(() -> {
                    if (!isDestroyed()) done.accept(result);
                });
            } catch (Throwable e) {
                // Throwable, not Exception: an out-of-memory error must still reach the person.
                finish(finished, slow);
                Diagnostics.problem("Background task on " + screen, e);
                String message = e instanceof OutOfMemoryError
                        ? "The phone is short of memory. Close other apps and try again."
                        : e.getMessage() == null ? "Something went wrong." : e.getMessage();
                runOnUiThread(() -> {
                    if (!isDestroyed()) toast(message);
                });
            }
        });
    }

    private static void finish(AtomicBoolean finished, Runnable slow) {
        finished.set(true);
        MAIN.removeCallbacks(slow);
    }
}