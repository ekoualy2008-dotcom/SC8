import com.sc8.app.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

public class CoreTest {
    static int ok;
    static void check(boolean c, String name) { if (!c) throw new AssertionError(name); ok++; System.out.println("OK  " + name); }

    static File write(String ext, byte[] b) throws IOException {
        File f = File.createTempFile("test", "." + ext); f.deleteOnExit(); Files.write(f.toPath(), b); return f;
    }

    static File zip(String ext, String... kv) throws IOException {
        File f = write(ext, new byte[0]);
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            for (int i = 0; i < kv.length; i += 2) {
                z.putNextEntry(new ZipEntry(kv[i])); z.write(kv[i + 1].getBytes(StandardCharsets.UTF_8)); z.closeEntry();
            }
        }
        return f;
    }

    static String html(File f, String ext) throws IOException { return String.join("", TextConverter.toHtml(f, ext)); }

    static boolean fails(File f, String ext) { try { html(f, ext); return false; } catch (IOException e) { return true; } }

    public static void main(String[] args) throws Exception {
        check(html(write("txt", "été <b>".getBytes("UTF-8")), "txt").contains("été &lt;b&gt;"), "TXT UTF-8 et échappement");
        check(html(write("txt", "été".getBytes("windows-1252")), "txt").contains("été"), "TXT Windows-1252");
        String rtf = "{\\rtf1\\ansi{\\fonttbl{\\f0 Arial;}}\\f0 Caf\\'e9\\par \\u339?uvre}";
        String r = html(write("rtf", rtf.getBytes("US-ASCII")), "rtf");
        check(r.contains("<p>Café</p>") && r.contains("œuvre") && !r.contains("Arial"), "RTF accents, unicode, tables ignorées");
        String doc = "<w:document><w:body><w:p><w:r><w:t>Bonjour &amp; salut</w:t></w:r></w:p></w:body></w:document>";
        check(html(zip("docx", "word/document.xml", doc), "docx").contains("Bonjour &amp; salut"), "DOCX");
        check(fails(write("docx", "abc".getBytes()), "docx"), "DOCX corrompu signalé");
        check(fails(write("rtf", "abc".getBytes()), "rtf"), "RTF invalide signalé");
        check(fails(write("txt", new byte[0]), "txt"), "fichier vide signalé");
        check(TextConverter.toHtml(write("txt", "ligne de texte\n".repeat(10000).getBytes()), "txt").size() > 1, "gros TXT découpé");
        File epub = zip("epub", "META-INF/container.xml",
                "<container><rootfiles><rootfile full-path='OPS/b.opf'/></rootfiles></container>",
                "OPS/b.opf", "<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='a' href='c%201.xhtml'/>"
                        + "<item id='b' href='t/c2.xhtml'/></manifest><spine><itemref idref='a'/><itemref idref='b'/></spine></package>");
        try (ZipFile z = new ZipFile(epub)) {
            check(Epub.chapters(z).equals(List.of("OPS/c 1.xhtml", "OPS/t/c2.xhtml")), "EPUB ordre et chemins des chapitres");
        }
        File epub3 = zip("epub", "META-INF/container.xml",
                "<container><rootfiles><rootfile full-path='OPS/b.opf'/></rootfiles></container>",
                "OPS/b.opf", "<package xmlns='http://www.idpf.org/2007/opf'><manifest>"
                        + "<item id='n' href='nav.xhtml' properties='nav'/><item id='a' href='c1.xhtml'/>"
                        + "<item id='b' href='c2.xhtml'/><item id='c' href='c3.xhtml'/></manifest>"
                        + "<spine><itemref idref='a'/><itemref idref='b'/><itemref idref='c'/></spine></package>",
                "OPS/nav.xhtml", "<html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><body>"
                        + "<nav epub:type='landmarks'><ol><li><a href='c3.xhtml'>Fin</a></li></ol></nav>"
                        + "<nav epub:type='toc'><ol><li><a href='c1.xhtml'>Le  début</a></li>"
                        + "<li><a href='c2.xhtml#s2'>La\n suite</a></li></ol></nav></body></html>");
        try (ZipFile z = new ZipFile(epub3)) {
            List<String> t = Epub.titles(z, Epub.chapters(z));
            check(t.get(0).equals("Le début") && t.get(1).equals("La suite") && t.get(2) == null, "EPUB 3 : titres du sommaire (nav)");
        }
        File epub2 = zip("epub", "META-INF/container.xml",
                "<container><rootfiles><rootfile full-path='b.opf'/></rootfiles></container>",
                "b.opf", "<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='ncx' href='toc.ncx'/>"
                        + "<item id='a' href='c1.xhtml'/></manifest><spine toc='ncx'><itemref idref='a'/></spine></package>",
                "toc.ncx", "<ncx xmlns='http://www.daisy.org/z3986/2005/ncx/'><navMap><navPoint id='p'><navLabel><text>Prologue</text></navLabel>"
                        + "<content src='c1.xhtml'/></navPoint></navMap></ncx>");
        try (ZipFile z = new ZipFile(epub2)) {
            check(Epub.titles(z, Epub.chapters(z)).equals(List.of("Prologue")), "EPUB 2 : titres du sommaire (NCX)");
        }
        try (ZipFile z = new ZipFile(epub)) {
            check(Epub.titles(z, Epub.chapters(z)).stream().allMatch(Objects::isNull), "EPUB sans sommaire : titres absents");
        }
        check(Search.plain("<style>p{}</style><p>Un&nbsp;<b>mot</b> &amp; un autre</p><script>x()</script>").equals("Un mot & un autre"), "texte brut HTML");
        List<Search.Hit> hits = Search.find(List.of("rien ici", "Il était une fois, l'ÉTÉ.", "ete ete"), "ete", 10);
        check(hits.size() == 3 && hits.get(0).part == 1 && hits.get(2).part == 2, "recherche sans casse ni accents");
        check(Search.find(List.of("a a a a a a a a"), "a", 100).size() == 5, "5 résultats max par partie");
        check(Search.find(List.of("abc"), "  ", 10).isEmpty(), "recherche vide ignorée");
        List<String> pages = new ArrayList<>(List.of("p10.jpg", "p2.jpg", "p1.jpg"));
        pages.sort(Formats::naturalCompare);
        check(pages.equals(List.of("p1.jpg", "p2.jpg", "p10.jpg")), "tri naturel des pages CBZ");
        check(!Formats.supported("mobi") && Formats.supported("cbz"), "formats annoncés");
        System.out.println(ok + " tests réussis");
    }
}
