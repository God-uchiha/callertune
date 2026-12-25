package com.callertune.app;

/** Phone number comparison that ignores spaces and country codes. */
public class Numbers {
    public static String digits(String number) {
        return number == null ? "" : number.replaceAll("[^0-9]", "");
    }

    /** True when the last 10 digits match. Shorter numbers must match exactly. */
    public static boolean same(String a, String b) {
        String x = digits(a);
        String y = digits(b);
        if (x.isEmpty() || y.isEmpty()) return false;
        if (x.length() >= 10 && y.length() >= 10) {
            return x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
        }
        return x.equals(y);
    }
}