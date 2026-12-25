package com.callertune.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Process;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.util.LruCache;
import android.view.MotionEvent;
import android.view.View;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Draws the real loudness of an audio file. Tap or drag to seek. */
public class Waveform extends View {
    public interface Seek {
        void to(float fraction);
    }

    private static final int BARS = 56;
    private static final LruCache<Uri, float[]> CACHE = new LruCache<>(30);
    /** One reader at a time, so scrolling through tracks cannot start dozens of decoders. */
    private static final java.util.concurrent.ExecutorService READER =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int playedColor;
    private final int restColor;
    private float[] peaks;
    private float progress;
    private Uri loaded;
    private volatile int job;
    private Seek seek;

    public Waveform(Context context, AttributeSet attrs) {
        super(context, attrs);
        Design design = Design.of(context);
        playedColor = design.accent;
        restColor = (design.muted & 0x00FFFFFF) | 0x66000000;
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setSeek(Seek listener) {
        seek = listener;
    }

    public void setProgress(float fraction) {
        progress = fraction;
        invalidate();
    }

    /** Reads the file in the background. Bars stay flat until it is ready. */
    public void load(Uri uri) {
        if (uri.equals(loaded)) return;
        loaded = uri;
        peaks = CACHE.get(uri);
        progress = 0;
        invalidate();
        int mine = ++job;
        if (peaks != null) return;
        Context app = getContext().getApplicationContext();
        READER.execute(() -> {
            if (mine != job) return; // The screen moved on while this waited its turn.
            // Low priority, so drawing and playback always come first.
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            float[] result = read(app, uri, mine);
            if (result != null) CACHE.put(uri, result);
            post(() -> {
                if (mine == job) {
                    peaks = result;
                    invalidate();
                }
            });
        });
    }

    /** Stops reading when the screen goes away. */
    @Override
    protected void onDetachedFromWindow() {
        job++;
        loaded = null;
        super.onDetachedFromWindow();
    }

    private float[] read(Context context, Uri uri, int mine) {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(context, uri, null);
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                if (f.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                    extractor.selectTrack(i);
                    format = f;
                    break;
                }
            }
            if (format == null || !format.containsKey(MediaFormat.KEY_DURATION)) return null;
            long duration = Math.max(1, format.getLong(MediaFormat.KEY_DURATION));
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();

            float[] result = new float[BARS];
            float loudest = 0.01f;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean fed = false;
            long deadline = SystemClock.elapsedRealtime() + 20000;
            while (mine == job && SystemClock.elapsedRealtime() < deadline) {
                if (!fed) {
                    int in = codec.dequeueInputBuffer(5000);
                    if (in >= 0) {
                        int size = extractor.readSampleData(codec.getInputBuffer(in), 0);
                        if (size < 0) {
                            codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            fed = true;
                        } else {
                            codec.queueInputBuffer(in, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int out = codec.dequeueOutputBuffer(info, 5000);
                if (out >= 0) {
                    ByteBuffer buffer = codec.getOutputBuffer(out);
                    buffer.position(info.offset);
                    buffer.limit(info.offset + info.size);
                    ShortBuffer pcm = buffer.slice().order(ByteOrder.nativeOrder()).asShortBuffer();
                    int bar = (int) Math.max(0, Math.min(BARS - 1, info.presentationTimeUs * BARS / duration));
                    for (int i = 0; i < pcm.limit(); i += 8) {
                        result[bar] = Math.max(result[bar], Math.abs(pcm.get(i)) / 32768f);
                    }
                    loudest = Math.max(loudest, result[bar]);
                    codec.releaseOutputBuffer(out, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        for (int i = 0; i < BARS; i++) result[i] /= loudest;
                        return result;
                    }
                }
            }
            return null;
        } catch (Exception e) {
            Log.w("CallerTune", "No waveform for " + uri, e);
            return null;
        } catch (OutOfMemoryError e) {
            Diagnostics.problem("Waveform", e);
            return null;
        } finally {
            if (codec != null) codec.release();
            extractor.release();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float step = getWidth() / (float) BARS;
        float width = step * 0.55f;
        paint.setStrokeWidth(width);
        for (int i = 0; i < BARS; i++) {
            float level = peaks == null ? 0.08f : Math.max(0.08f, peaks[i]);
            float half = level * (getHeight() - width) / 2f;
            float x = step * i + step / 2f;
            paint.setColor((i + 0.5f) / BARS <= progress ? playedColor : restColor);
            canvas.drawLine(x, getHeight() / 2f - half, x, getHeight() / 2f + half, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (seek != null) seek.to(Math.max(0f, Math.min(1f, event.getX() / getWidth())));
        }
        return true;
    }
}