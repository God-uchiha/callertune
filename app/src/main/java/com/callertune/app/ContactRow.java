package com.callertune.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fills a contact row and its round avatar. Photos load off the main thread. */
public class ContactRow {
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Limited by memory used (a sixteenth of the app's heap), not by how many pictures. */
    private static final LruCache<String, Bitmap> PHOTOS = new LruCache<String, Bitmap>(
            (int) Math.max(2L << 20, Runtime.getRuntime().maxMemory() / 16)) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount();
        }
    };
    private static final int PHOTO_MAX = 192;
    private static final int PHOTO_MAX_LARGE = 720;
    private static final ViewOutlineProvider ROUND = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
        }
    };

    public static void bind(View row, Contact contact, String tone) {
        Design.apply(row);
        Design design = Design.of(row.getContext());
        ((TextView) row.findViewById(R.id.name)).setText(contact.name);
        ((TextView) row.findViewById(R.id.number)).setText(contact.numberSummary());
        TextView toneView = row.findViewById(R.id.tone);
        toneView.setText(tone);
        toneView.setTextColor(contact.ringtone == null ? design.muted : design.accent);
        SoundMark mark = row.findViewById(R.id.mark);
        mark.setVisibility(contact.ringtone == null ? View.INVISIBLE : View.VISIBLE);
        mark.setSeed(tone);
        avatar(row.findViewById(R.id.photo), row.findViewById(R.id.initial), contact);
    }

    public static void avatar(ImageView photo, TextView initial, Contact contact) {
        // The picture frame decides: a 90 dp or bigger frame (contact and call screens) gets the
        // full-size photo, a small list avatar gets the small one.
        android.view.ViewGroup.LayoutParams frame = ((View) photo.getParent()).getLayoutParams();
        float dp = photo.getResources().getDisplayMetrics().density;
        avatar(photo, initial, contact, frame != null && frame.width >= 90 * dp);
    }

    /** large = true for a big picture: uses the full-size photo. */
    public static void avatar(ImageView photo, TextView initial, Contact contact, boolean large) {
        initial.setText(contact.name.isEmpty() ? "?"
                : contact.name.substring(0, contact.name.offsetByCodePoints(0, 1)).toUpperCase());

        // Each person gets a steady colour of their own.
        float hue = (contact.name.hashCode() & 0x7fffffff) % 360;
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                Color.HSVToColor(new float[]{hue, 0.45f, 0.70f}),
                Color.HSVToColor(new float[]{(hue + 40) % 360, 0.55f, 0.42f})});
        circle.setShape(GradientDrawable.OVAL);
        ((View) initial.getParent()).setBackground(circle);
        initial.setTextColor(Color.WHITE);

        photo.setOutlineProvider(ROUND);
        photo.setClipToOutline(true);
        photo.setImageDrawable(null);
        String uri = contact.photoUri;
        String cacheKey = uri == null ? null : (large ? "L|" : "S|") + uri;
        photo.setTag(cacheKey);
        if (uri == null) return;
        Bitmap cached = PHOTOS.get(cacheKey);
        if (cached != null) {
            photo.setImageBitmap(cached);
            return;
        }
        Context app = photo.getContext().getApplicationContext();
        LOADER.execute(() -> {
            try {
                Bitmap bitmap = null;
                // The list photo is a small thumbnail. A big picture needs the full-size photo,
                // which lives at the same address ending in display_photo.
                if (large && uri.endsWith("/photo")) {
                    bitmap = tryDecode(app, uri.substring(0, uri.length() - 5) + "display_photo", PHOTO_MAX_LARGE);
                }
                if (bitmap == null) bitmap = decode(app, uri, large ? PHOTO_MAX_LARGE : PHOTO_MAX);
                if (bitmap == null) return;
                PHOTOS.put(cacheKey, bitmap);
                Bitmap shown = bitmap;
                MAIN.post(() -> {
                    // The row may have been reused for someone else by now.
                    if (cacheKey.equals(photo.getTag())) photo.setImageBitmap(shown);
                });
            } catch (Exception e) {
                Log.w("CallerTune", "Contact photo not loaded", e);
            } catch (OutOfMemoryError e) {
                PHOTOS.evictAll();
                Diagnostics.problem("Contact photo", e);
            }
        });
    }

    private static Bitmap tryDecode(Context app, String uri, int max) {
        try {
            return decode(app, uri, max);
        } catch (java.io.IOException | RuntimeException e) {
            Log.w("CallerTune", "Full-size contact photo not available, using the small one", e);
            return null;
        }
    }

    /** Reads the picture at no more than about max pixels on its longest side. */
    private static Bitmap decode(Context app, String uri, int max) throws java.io.IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = app.getContentResolver().openInputStream(Uri.parse(uri))) {
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > max) sample *= 2;
        options.inSampleSize = sample;
        try (InputStream in = app.getContentResolver().openInputStream(Uri.parse(uri))) {
            return in == null ? null : BitmapFactory.decodeStream(in, null, options);
        }
    }
}