package com.sc8.app.core;

import java.util.Locale;

public final class Formats {
    public static final String BOOK = "livre", MANGA = "manga", DOC = "document";

    public static String extension(String name) {
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean supported(String ext) {
        return ext.matches("pdf|epub|txt|docx|rtf|cbz|jpg|jpeg|png|webp");
    }

    public static String category(String ext) {
        if (ext.equals("epub")) return BOOK;
        if (ext.matches("cbz|jpg|jpeg|png|webp")) return MANGA;
        return DOC;
    }

    public static boolean isImage(String name) {
        return extension(name).matches("jpg|jpeg|png|webp");
    }

    /** Tri naturel : page2 avant page10. */
    public static int naturalCompare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char x = a.charAt(i), y = b.charAt(j);
            if (Character.isDigit(x) && Character.isDigit(y)) {
                int s = i, t = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) i++;
                while (j < b.length() && Character.isDigit(b.charAt(j))) j++;
                int c = new java.math.BigInteger(a.substring(s, i)).compareTo(new java.math.BigInteger(b.substring(t, j)));
                if (c != 0) return c;
            } else {
                int c = Character.compare(Character.toLowerCase(x), Character.toLowerCase(y));
                if (c != 0) return c;
                i++; j++;
            }
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }
}
