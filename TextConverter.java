package com.sc8.app.core;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Convertit TXT, RTF et DOCX en fragments HTML. */
public final class TextConverter {
    private static final long MAX = 8L * 1024 * 1024;

    public static List<String> toHtml(File f, String ext) throws IOException {
        String text;
        if (ext.equals("docx")) text = docx(f);
        else {
            if (f.length() > MAX) throw new IOException("Fichier texte trop volumineux (max. 8 Mo)");
            byte[] b = Files.readAllBytes(f.toPath());
            text = ext.equals("rtf") ? rtf(new String(b, StandardCharsets.ISO_8859_1)) : decode(b);
        }
        if (text.trim().isEmpty()) throw new IOException("Aucun texte lisible dans ce fichier");
        return split(text);
    }

    static String decode(byte[] b) {
        if (b.length > 1 && ((b[0] == (byte) 0xFF && b[1] == (byte) 0xFE) || (b[0] == (byte) 0xFE && b[1] == (byte) 0xFF)))
            return new String(b, StandardCharsets.UTF_16);
        try {
            String s = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString();
            return s.startsWith("﻿") ? s.substring(1) : s;
        } catch (CharacterCodingException e) {
            return new String(b, Charset.forName("windows-1252"));
        }
    }

    /** Découpe en parties d'environ 30 000 caractères, sans couper les lignes courtes. */
    static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int size = 0;
        for (String line : text.split("\r?\n")) {
            sb.append("<p>").append(escape(line)).append("</p>\n");
            size += line.length() + 1;
            if (size > 30000) { parts.add(sb.toString()); sb.setLength(0); size = 0; }
        }
        if (sb.length() > 0) parts.add(sb.toString());
        return parts;
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String docx(File f) throws IOException {
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry e = z.getEntry("word/document.xml");
            if (e == null) throw new IOException("DOCX invalide");
            String xml = new String(Zips.read(z, e), StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("<w:t(?: [^>]*)?>([^<]*)</w:t>|<w:tab/>|<w:br/>|</w:p>").matcher(xml);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                if (m.group(1) != null) out.append(unescape(m.group(1)));
                else out.append(m.group().equals("<w:tab/>") ? "\t" : "\n");
            }
            return out.toString();
        }
    }

    static String unescape(String s) {
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(s);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            int cp = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
            m.appendReplacement(b, Matcher.quoteReplacement(new String(Character.toChars(cp))));
        }
        m.appendTail(b);
        return b.toString().replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }

    static String rtf(String s) throws IOException {
        if (!s.startsWith("{\\rtf")) throw new IOException("RTF invalide");
        Matcher m = Pattern.compile("\\\\'([0-9a-fA-F]{2})|\\\\([a-zA-Z]+)(-?\\d+)? ?|\\\\(.)|([{}])|[\r\n]+|(.)",
                Pattern.DOTALL).matcher(s);
        StringBuilder out = new StringBuilder();
        Deque<Boolean> stack = new ArrayDeque<>();
        boolean skip = false;
        int fallback = 0;
        Charset cp = Charset.forName("windows-1252");
        while (m.find()) {
            String brace = m.group(5), word = m.group(2), symbol = m.group(4);
            if (brace != null) {
                if (brace.equals("{")) stack.push(skip);
                else if (!stack.isEmpty()) skip = stack.pop();
            } else if (word != null) {
                if (word.matches("fonttbl|colortbl|stylesheet|info|pict|header|footer")) skip = true;
                else if (!skip && (word.equals("par") || word.equals("line"))) out.append('\n');
                else if (!skip && word.equals("tab")) out.append('\t');
                else if (!skip && word.equals("u") && m.group(3) != null) {
                    out.append((char) Integer.parseInt(m.group(3)));
                    fallback = 1;
                }
            } else if (symbol != null) {
                if (symbol.equals("*")) skip = true;
                else if (!skip && "\\{}".contains(symbol)) out.append(symbol);
            } else if (m.group(1) != null || m.group(6) != null) {
                if (fallback > 0) fallback--;
                else if (!skip) {
                    if (m.group(6) != null) out.append(m.group(6));
                    else out.append(new String(new byte[]{(byte) Integer.parseInt(m.group(1), 16)}, cp));
                }
            }
        }
        return out.toString();
    }
}
