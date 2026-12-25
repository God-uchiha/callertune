package com.callertune.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** The person's own picture, kept as a smaller copy inside the app. */
public class Wallpaper {
    private static final int MAX = 1600;
    private static Bitmap cached;
    private static long cachedTime;

    public static File file(Context c) {
        return new File(c.getFilesDir(), "wallpaper.jpg");
    }

    public static Bitmap load(Context c) {
        File file = file(c);
        if (!file.exists()) {
            cached = null;
            return null;
        }
        if (cached == null || cachedTime != file.lastModified()) {
            try {
                cached = BitmapFactory.decodeFile(file.getPath());
            } catch (OutOfMemoryError e) {
                // Run without the picture rather than fail to open any screen.
                cached = null;
                Diagnostics.problem("Wallpaper", e);
            }
            cachedTime = file.lastModified();
        }
        return cached;
    }

    public static void remove(Context c) {
        File file = file(c);
        if (file.exists() && !file.delete()) android.util.Log.w("CallerTune", "Wallpaper not deleted");
        cached = null;
    }

    /** Call off the main thread. */
    public static void save(Context c, Uri source) throws IOException {
        Bitmap bitmap = Build.VERSION.SDK_INT >= 28 ? decode(c, source) : decodeOld(c, source);
        if (bitmap == null) throw new IOException("That picture could not be read.");
        File temp = new File(c.getFilesDir(), "wallpaper.tmp");
        try (OutputStream out = new FileOutputStream(temp)) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
                throw new IOException("The wallpaper could not be saved.");
            }
        }
        if (!temp.renameTo(file(c))) throw new IOException("The wallpaper could not be saved.");
    }

    @android.annotation.TargetApi(28)
    private static Bitmap decode(Context c, Uri source) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), source),
                (decoder, info, origin) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    int longest = Math.max(width, height);
                    if (longest > MAX) {
                        decoder.setTargetSize(Math.max(1, width * MAX / longest),
                                Math.max(1, height * MAX / longest));
                    }
                });
    }

    private static Bitmap decodeOld(Context c, Uri source) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(source)) {
            BitmapFactory.decodeStream(in, null, options);
        }
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        try (InputStream in = c.getContentResolver().openInputStream(source)) {
            return BitmapFactory.decodeStream(in, null, options);
        }
    }
}