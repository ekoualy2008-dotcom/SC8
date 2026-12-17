package com.sc8.app.ui;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.Gravity;
import android.webkit.*;
import android.widget.*;
import com.sc8.app.core.*;
import com.sc8.app.data.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class TextReaderActivity extends Activity {
    private static final String HOST = "https://livre.local/";

    /** Expose la hauteur de défilement, sans activer JavaScript. */
    private static class Page extends WebView {
        Page(Context c) { super(c); }
        int range() { return Math.max(1, computeVerticalScrollRange() - getHeight()); }
    }

    private Db db;
    private Book book;
    private Page web;
    private TextView status;
    private ZipFile zip;
    private List<String> parts, titles;
    private String pendingFind;
    private boolean ready, searching;

    @Override public void onCreate(Bundle state) {
        Theme.apply(this);
        super.onCreate(state);
        db = new Db(this);
        book = db.get(getIntent().getLongExtra("id", 0));
        if (book == null) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.bg(this));
        web = new Page(this);
        web.getSettings().setBlockNetworkLoads(true);
        web.getSettings().setAllowFileAccess(false);
        web.setBackgroundColor(Theme.bg(this));
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Theme.surface(this));
        add(bar, "‹", () -> go(book.position - 1));
        status = new TextView(this);
        status.setTextColor(Theme.fg(this));
        status.setGravity(Gravity.CENTER);
        bar.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        add(bar, "Menu", this::menu);
        add(bar, "›", () -> go(book.position + 1));
        root.addView(bar);
        setContentView(root);
        Theme.chrome(this);

        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return resource(r.getUrl().toString(), r.getUrl().getPath());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public void onPageFinished(WebView v, String url) {
                float target = book.offset;
                v.postDelayed(() -> { web.scrollTo(0, Math.round(target * web.range())); ready = true;
                    if (pendingFind != null) { String q = pendingFind; pendingFind = null; web.findAllAsync(q); searching = true; }
                }, 250);
            }
        });

        try {
            if (book.ext.equals("epub")) {
                zip = new ZipFile(book.path);
                parts = Epub.chapters(zip);
                titles = Epub.titles(zip, parts);
            } else {
                parts = TextConverter.toHtml(new File(book.path), book.ext);
            }
            book.total = parts.size();
            book.position = Math.max(0, Math.min(book.position, parts.size() - 1));
            render();
        } catch (Exception | OutOfMemoryError e) {
            new AlertDialog.Builder(this).setMessage("Impossible d'ouvrir ce fichier.\n" + e.getMessage())
                    .setPositiveButton("OK", (d, w) -> finish()).setCancelable(false).show();
        }
    }

    private void add(LinearLayout bar, String label, Runnable action) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setTextColor(Theme.accent(this));
        b.setOnClickListener(v -> { if (parts != null) action.run(); });
        bar.addView(b);
    }

    private String title(int i) {
        String t = titles == null ? null : titles.get(i);
        return t != null ? t : unit() + (i + 1);
    }

    private String unit() { return book.ext.equals("epub") ? "Chapitre " : "Partie "; }

    private String css() {
        SharedPreferences p = Theme.prefs(this);
        String[] fonts = {"serif", "sans-serif", "monospace"};
        return String.format(Locale.ROOT, "<style>html,body{background:#%06x!important;color:#%06x!important}"
                        + "body{font-family:%s!important;margin:16px %dpx!important;line-height:%.1f!important;overflow-wrap:break-word}"
                        + "p,div,span,li,h1,h2,h3{color:inherit!important;background:transparent!important;line-height:inherit!important}"
                        + "p{white-space:pre-wrap}img{max-width:100%%;height:auto}</style>",
                Theme.bg(this) & 0xFFFFFF, Theme.fg(this) & 0xFFFFFF, fonts[p.getInt("font", 0)],
                p.getInt("margin", 18), p.getInt("spacing", 15) / 10f);
    }

    private WebResourceResponse resource(String url, String path) {
        try {
            if (zip != null && url.startsWith(HOST) && path != null) {
                String name = path.substring(1);
                ZipEntry e = zip.getEntry(name);
                if (e != null) {
                    byte[] data = Zips.read(zip, e);
                    String ext = Formats.extension(name);
                    String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                    if (ext.matches("x?html?")) {
                        mime = "text/html";
                        String html = new String(data, "UTF-8");
                        int i = html.lastIndexOf("</head>");
                        data = (i < 0 ? css() + html : html.substring(0, i) + css() + html.substring(i)).getBytes("UTF-8");
                    }
                    return new WebResourceResponse(mime, "UTF-8", new ByteArrayInputStream(data));
                }
            }
        } catch (IOException ignored) { }
        return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
    }

    private void render() {
        ready = false;
        searching = false;
        web.clearMatches();
        web.getSettings().setTextZoom(Theme.prefs(this).getInt("size", 110));
        if (zip != null) {
            web.loadUrl(new android.net.Uri.Builder().scheme("https").authority("livre.local")
                    .path(parts.get(book.position)).build().toString());
        } else {
            web.loadDataWithBaseURL(null, "<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width'>"
                    + css() + "</head><body>" + parts.get(book.position) + "</body></html>", "text/html", "UTF-8", null);
        }
        status.setText(unit() + (book.position + 1) + " / " + parts.size());
        db.save(book);
    }

    private void go(int n) {
        if (n < 0 || n >= parts.size()) return;
        book.position = n;
        book.offset = 0;
        render();
    }

    private float scrollNow() { return ready ? Math.min(1f, web.getScrollY() / (float) web.range()) : book.offset; }

    private void menu() {
        String[] items = {"Chapitres", "Ajouter un marque-page", "Marque-pages", "Rechercher dans ce chapitre",
                "Rechercher dans tout le livre", "Résultat suivant", "Texte plus grand", "Texte plus petit", "Changer de police", "Marges", "Interligne"};
        new AlertDialog.Builder(this).setItems(items, (d, i) -> {
            if (i == 0) chapters();
            else if (i == 1) addBookmark();
            else if (i == 2) bookmarks();
            else if (i == 3) search();
            else if (i == 4) searchAll();
            else if (i == 5) {
                if (searching) web.findNext(true);
                else Toast.makeText(this, "Lancez d'abord une recherche.", Toast.LENGTH_SHORT).show();
            } else style(i - 1);
        }).show();
    }

    private void style(int i) {
        SharedPreferences p = Theme.prefs(this);
        SharedPreferences.Editor e = p.edit();
        if (i == 5) e.putInt("size", Math.min(220, p.getInt("size", 110) + 15));
        if (i == 6) e.putInt("size", Math.max(80, p.getInt("size", 110) - 15));
        if (i == 7) e.putInt("font", (p.getInt("font", 0) + 1) % 3);
        if (i == 8) e.putInt("margin", p.getInt("margin", 18) >= 34 ? 10 : p.getInt("margin", 18) + 8);
        if (i == 9) e.putInt("spacing", p.getInt("spacing", 15) >= 21 ? 12 : p.getInt("spacing", 15) + 3);
        e.apply();
        book.offset = scrollNow();
        render();
    }

    private void chapters() {
        String[] names = new String[parts.size()];
        for (int i = 0; i < names.length; i++) names[i] = (i == book.position ? "● " : "") + title(i);
        new AlertDialog.Builder(this).setTitle("Sommaire").setItems(names, (d, i) -> go(i)).show();
    }

    private void addBookmark() {
        float s = scrollNow();
        db.addBookmark(book.id, book.position, s, unit() + (book.position + 1) + "  ·  " + Math.round(s * 100) + " %");
        Toast.makeText(this, "Marque-page ajouté.", Toast.LENGTH_SHORT).show();
    }

    private void bookmarks() {
        List<Bookmark> list = db.bookmarks(book.id);
        if (list.isEmpty()) { Toast.makeText(this, "Aucun marque-page.", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).label;
        new AlertDialog.Builder(this).setTitle("Marque-pages").setItems(names, (d, i) -> {
            Bookmark m = list.get(i);
            new AlertDialog.Builder(this).setMessage(m.label)
                    .setPositiveButton("Aller", (x, y) -> { book.position = m.position; book.offset = m.scroll; render(); })
                    .setNegativeButton("Supprimer", (x, y) -> db.deleteBookmark(m.id))
                    .setNeutralButton("Annuler", null).show();
        }).show();
    }

    private void searchAll() {
        EditText in = new EditText(this);
        in.setSingleLine();
        in.setHint("Mot ou expression");
        new AlertDialog.Builder(this).setTitle("Rechercher dans tout le livre").setView(in)
                .setPositiveButton("Chercher", (d, w) -> {
                    String q = in.getText().toString().trim();
                    if (q.isEmpty()) return;
                    Toast.makeText(this, "Recherche…", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        List<String> texts = new ArrayList<>();
                        for (String p : parts) {
                            String html = p;
                            if (zip != null) {
                                try {
                                    ZipEntry e = zip.getEntry(p);
                                    html = e == null ? "" : new String(Zips.read(zip, e), "UTF-8");
                                } catch (IOException ex) { html = ""; }
                            }
                            texts.add(Search.plain(html));
                        }
                        List<Search.Hit> hits = Search.find(texts, q, 100);
                        runOnUiThread(() -> { if (!isDestroyed()) showHits(q, hits); });
                    }).start();
                }).setNegativeButton("Annuler", null).show();
    }

    private void showHits(String q, List<Search.Hit> hits) {
        if (hits.isEmpty()) { Toast.makeText(this, "Aucun résultat dans ce livre.", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[hits.size()];
        for (int i = 0; i < names.length; i++) names[i] = title(hits.get(i).part) + "\n" + hits.get(i).snippet;
        new AlertDialog.Builder(this).setTitle(hits.size() + " résultat(s)").setItems(names, (d, i) -> {
            pendingFind = q;
            go(hits.get(i).part);
        }).show();
    }

    private void search() {
        EditText in = new EditText(this);
        in.setSingleLine();
        in.setHint("Mot ou expression");
        new AlertDialog.Builder(this).setTitle("Rechercher").setView(in)
                .setPositiveButton("Chercher", (d, w) -> {
                    String q = in.getText().toString().trim();
                    if (q.isEmpty()) { web.clearMatches(); searching = false; return; }
                    web.setFindListener((active, count, done) -> {
                        if (!done) return;
                        searching = count > 0;
                        Toast.makeText(this, count == 0 ? "Aucun résultat dans ce chapitre."
                                : count + " résultat(s). Menu > Résultat suivant.", Toast.LENGTH_SHORT).show();
                    });
                    web.findAllAsync(q);
                }).setNegativeButton("Annuler", null).show();
    }

    @Override protected void onPause() {
        super.onPause();
        if (parts != null) { book.offset = scrollNow(); db.save(book); }
    }

    @Override protected void onDestroy() {
        if (web != null) web.destroy();
        try { if (zip != null) zip.close(); } catch (IOException ignored) { }
        super.onDestroy();
    }
}
