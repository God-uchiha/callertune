package com.callertune.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

/** Rearranges the real Home sections according to the Studio choice. */
public class HomeLayout {
    public static void arrange(Activity home) {
        View empty = home.findViewById(R.id.noRecent);
        ViewGroup column = (ViewGroup) empty.getParent();
        if (Looks.get(home, "everyone") == 1) {
            home.findViewById(R.id.defaultCard).setVisibility(View.GONE);
        }
        int mode = Looks.get(home, "home");
        if (mode == 1) {
            // Move "Lately" (title, line, empty text, list) just under the top bar.
            int first = column.indexOfChild(empty) - 2;
            for (int i = 0; i < 4; i++) {
                View view = column.getChildAt(first + i);
                column.removeViewAt(first + i);
                column.addView(view, 1 + i);
            }
        } else if (mode == 2) {
            // Hide the big headline and the count.
            column.getChildAt(1).setVisibility(View.GONE);
            column.getChildAt(2).setVisibility(View.GONE);
        }
    }
}