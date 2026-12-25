package com.callertune.app;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;

/**
 * Works like android.app.AlertDialog, but every dialog is dressed in the chosen look:
 * the same surface, corners, colours, fonts and (where the phone allows) blur as the screens.
 */
public final class AlertDialog {
    private AlertDialog() {
    }

    public static class Builder {
        private final android.app.AlertDialog.Builder inner;
        private final Context context;

        public Builder(Context context) {
            this.context = context;
            this.inner = new android.app.AlertDialog.Builder(context);
        }

        public Builder setTitle(CharSequence title) {
            inner.setTitle(title);
            return this;
        }

        public Builder setTitle(int title) {
            inner.setTitle(title);
            return this;
        }

        public Builder setMessage(CharSequence message) {
            inner.setMessage(message);
            return this;
        }

        public Builder setMessage(int message) {
            inner.setMessage(message);
            return this;
        }

        public Builder setView(View view) {
            inner.setView(view);
            return this;
        }

        public Builder setCancelable(boolean cancelable) {
            inner.setCancelable(cancelable);
            return this;
        }

        public Builder setItems(CharSequence[] items, DialogInterface.OnClickListener listener) {
            inner.setItems(items, listener);
            return this;
        }

        public Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener listener) {
            inner.setPositiveButton(text, listener);
            return this;
        }

        public Builder setPositiveButton(int text, DialogInterface.OnClickListener listener) {
            inner.setPositiveButton(text, listener);
            return this;
        }

        public Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener listener) {
            inner.setNegativeButton(text, listener);
            return this;
        }

        public Builder setNegativeButton(int text, DialogInterface.OnClickListener listener) {
            inner.setNegativeButton(text, listener);
            return this;
        }

        public Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener listener) {
            inner.setNeutralButton(text, listener);
            return this;
        }

        public Builder setNeutralButton(int text, DialogInterface.OnClickListener listener) {
            inner.setNeutralButton(text, listener);
            return this;
        }

        public android.app.AlertDialog show() {
            android.app.AlertDialog dialog = inner.create();
            dialog.show();
            dress(dialog, context);
            return dialog;
        }
    }

    private static void dress(android.app.AlertDialog dialog, Context context) {
        Window window = dialog.getWindow();
        if (window == null) return;
        Design design = Design.of(context);
        float d = context.getResources().getDisplayMetrics().density;
        Styles.Spec s = design.spec.copy();
        boolean glass = s.kind == Styles.GLASS || s.kind == Styles.LIQUID;
        boolean frosted = glass && Build.VERSION.SDK_INT >= 31;

        // Dialogs need a readable face. Glass surfaces are too clear, so build one from the colours.
        int base = Color.alpha(s.surface) >= 0xE0 ? s.surface : Styles.mix(s.bg, s.ink, 0.10f);
        s.surface = frosted ? (base & 0x00FFFFFF) | 0xB0000000 : base | 0xFF000000;
        window.setBackgroundDrawable(new InsetDrawable(
                Styles.surface(s, s.surface, design.radiusDp * d, d), Math.round(12 * d)));
        window.setDimAmount(design.isLight() ? 0.35f : 0.6f);

        if (Build.VERSION.SDK_INT >= 31) {
            if (frosted) window.setBackgroundBlurRadius(Math.round(40 * d));
            if (glass || design.fxBlur > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                WindowManager.LayoutParams params = window.getAttributes();
                params.setBlurBehindRadius(Math.round((glass ? 20 : design.fxBlur * 8) * d));
                window.setAttributes(params);
            }
        }

        int[] which = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
        for (int id : which) {
            Button button = dialog.getButton(id);
            if (button == null) continue;
            button.setTag(R.id.design_done, true);
            button.setAllCaps(false);
            button.setTextColor(design.accent);
        }
        Design.apply(window.getDecorView());
    }
}