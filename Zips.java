package com.sc8.app.core;

import java.io.*;
import java.util.zip.*;

public final class Zips {
    private static final int MAX_ENTRY = 24 * 1024 * 1024;

    /** Lecture bornée d'une entrée, pour éviter de saturer la mémoire. */
    public static byte[] read(ZipFile z, ZipEntry e) throws IOException {
        try (InputStream in = z.getInputStream(e)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > MAX_ENTRY) throw new IOException("Élément trop volumineux");
            }
            return out.toByteArray();
        }
    }
}
