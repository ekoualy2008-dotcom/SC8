package com.sc8.app.core;

import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public final class Epub {
    /** Chemins des chapitres dans l'ordre de lecture. */
    public static List<String> chapters(ZipFile z) throws IOException {
        try {
            Document c = xml(z, "META-INF/container.xml");
            String opfPath = ((Element) c.getElementsByTagName("rootfile").item(0)).getAttribute("full-path");
            Document opf = xml(z, opfPath);
            Map<String, String> items = new HashMap<>();
            NodeList list = opf.getElementsByTagNameNS("*", "item");
            for (int i = 0; i < list.getLength(); i++) {
                Element e = (Element) list.item(i);
                items.put(e.getAttribute("id"), e.getAttribute("href"));
            }
            URI base = new URI(null, null, "/" + opfPath, null);
            List<String> out = new ArrayList<>();
            NodeList refs = opf.getElementsByTagNameNS("*", "itemref");
            for (int i = 0; i < refs.getLength(); i++) {
                String href = items.get(((Element) refs.item(i)).getAttribute("idref"));
                if (href != null) out.add(base.resolve(href).getPath().substring(1));
            }
            if (out.isEmpty()) throw new IOException("EPUB sans chapitre");
            return out;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("EPUB invalide ou protégé", e);
        }
    }

    private static final String OPS = "http://www.idpf.org/2007/ops";

    /** Titres des chapitres (même ordre que {@link #chapters}) ; null quand le sommaire n'en donne pas. */
    public static List<String> titles(ZipFile z, List<String> chapters) {
        Map<String, String> byPath = new HashMap<>();
        try {
            Document c = xml(z, "META-INF/container.xml");
            String opfPath = ((Element) c.getElementsByTagName("rootfile").item(0)).getAttribute("full-path");
            Document opf = xml(z, opfPath);
            URI base = new URI(null, null, "/" + opfPath, null);
            NodeList spine = opf.getElementsByTagNameNS("*", "spine");
            String ncxId = spine.getLength() > 0 ? ((Element) spine.item(0)).getAttribute("toc") : "";
            String navHref = null, ncxHref = null;
            NodeList items = opf.getElementsByTagNameNS("*", "item");
            for (int i = 0; i < items.getLength(); i++) {
                Element e = (Element) items.item(i);
                if ((" " + e.getAttribute("properties") + " ").contains(" nav ")) navHref = e.getAttribute("href");
                if (!ncxId.isEmpty() && e.getAttribute("id").equals(ncxId)) ncxHref = e.getAttribute("href");
            }
            if (navHref != null) {
                try { readNav(z, base.resolve(navHref), byPath); } catch (Exception ignored) { }
            }
            if (byPath.isEmpty() && ncxHref != null) {
                try { readNcx(z, base.resolve(ncxHref), byPath); } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
        List<String> out = new ArrayList<>();
        for (String ch : chapters) out.add(byPath.get(ch));
        return out;
    }

    private static void readNav(ZipFile z, URI nav, Map<String, String> out) throws Exception {
        Document d = xml(z, nav.getPath().substring(1));
        NodeList navs = d.getElementsByTagNameNS("*", "nav");
        Element toc = null;
        for (int i = 0; i < navs.getLength() && toc == null; i++) {
            Element e = (Element) navs.item(i);
            if ((" " + e.getAttributeNS(OPS, "type") + " ").contains(" toc ")) toc = e;
        }
        if (toc == null && navs.getLength() > 0) toc = (Element) navs.item(0);
        if (toc == null) return;
        NodeList links = toc.getElementsByTagNameNS("*", "a");
        for (int i = 0; i < links.getLength(); i++) {
            Element a = (Element) links.item(i);
            put(out, nav, a.getAttribute("href"), a.getTextContent());
        }
    }

    private static void readNcx(ZipFile z, URI ncx, Map<String, String> out) throws Exception {
        Document d = xml(z, ncx.getPath().substring(1));
        NodeList points = d.getElementsByTagNameNS("*", "navPoint");
        for (int i = 0; i < points.getLength(); i++) {
            String label = null, src = null;
            for (Node n = points.item(i).getFirstChild(); n != null; n = n.getNextSibling()) {
                if (!(n instanceof Element)) continue;
                Element e = (Element) n;
                String name = e.getLocalName() == null ? e.getTagName() : e.getLocalName();
                if (name.equals("navLabel")) label = e.getTextContent();
                else if (name.equals("content")) src = e.getAttribute("src");
            }
            put(out, ncx, src, label);
        }
    }

    private static void put(Map<String, String> out, URI from, String href, String title) {
        if (href == null || href.isEmpty() || title == null) return;
        String t = title.replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return;
        try {
            String path = from.resolve(href).getPath();
            if (path != null && path.length() > 1) out.putIfAbsent(path.substring(1), t);
        } catch (IllegalArgumentException ignored) { }
    }

    private static Document xml(ZipFile z, String path) throws Exception {
        ZipEntry e = z.getEntry(path);
        if (e == null) throw new IOException("EPUB incomplet : " + path);
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setExpandEntityReferences(false);
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(Zips.read(z, e)));
    }
}
