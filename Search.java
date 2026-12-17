package com.sc8.app.core;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Recherche plein texte, insensible à la casse et aux accents. */
public final class Search {
    public static final class Hit {
        public final int part;
        public final String snippet;
        Hit(int part, String snippet) { this.part = part; this.snippet = snippet; }
    }

    private static final Pattern HIDDEN = Pattern.compile("(?is)<(script|style)\\b.*?</\\1>");
    private static final Pattern TAGS = Pattern.compile("(?s)<[^>]*>");

    /** Texte brut d'un fragment HTML ou XHTML. */
    public static String plain(String html) {
        String s = TAGS.matcher(HIDDEN.matcher(html).replaceAll(" ")).replaceAll(" ");
        return TextConverter.unescape(s.replace("&nbsp;", " ")).replaceAll("\\s+", " ").trim();
    }

    /** Même longueur que l'entrée : chaque caractère devient sa lettre de base en minuscule. */
    static String fold(String s) {
        char[] out = new char[s.length()];
        for (int i = 0; i < out.length; i++) {
            char c = s.charAt(i);
            String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
            out[i] = Character.toLowerCase(d.isEmpty() ? c : d.charAt(0));
        }
        return new String(out);
    }

    /** Résultats dans l'ordre du livre, au plus {@code limit} au total et 5 par partie. */
    public static List<Hit> find(List<String> parts, String query, int limit) {
        List<Hit> hits = new ArrayList<>();
        String q = fold(query.trim());
        if (q.isEmpty()) return hits;
        for (int p = 0; p < parts.size() && hits.size() < limit; p++) {
            String text = parts.get(p), folded = fold(text);
            int from = 0, found = 0;
            while (found < 5 && hits.size() < limit && (from = folded.indexOf(q, from)) >= 0) {
                int a = Math.max(0, from - 30), b = Math.min(text.length(), from + q.length() + 50);
                hits.add(new Hit(p, (a > 0 ? "… " : "") + text.substring(a, b).trim() + (b < text.length() ? " …" : "")));
                from += q.length();
                found++;
            }
        }
        return hits;
    }
}
