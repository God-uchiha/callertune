package com.callertune.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

public class SplashActivity extends BaseActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = () -> {
        open(new Intent(this, MainActivity.class));
        finish();
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_splash);
        View content = findViewById(R.id.splashContent);
        content.setAlpha(0f);
        content.setScaleX(0.9f);
        content.setScaleY(0.9f);
        content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(400).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.postDelayed(next, 600);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(next);
        super.onPause();
    }
}