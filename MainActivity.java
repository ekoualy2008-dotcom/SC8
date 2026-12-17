package com.sc8.app.ui;

import android.app.*;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.*;
import android.text.style.RelativeSizeSpan;
import android.view.*;
import android.widget.*;
import com.sc8.app.core.Formats;
import com.sc8.app.data.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

public class MainActivity extends Activity {
    private static final String[] PAGES = {"Accueil", "Livres", "Mangas", "Documents", "Favoris", "Historique", "Paramètres"};
    private static final String[] EMPTY = {
            "Votre bibliothèque est vide.\nTouchez « Importer » pour ajouter des fichiers.",
            "Aucun livre pour l'instant.\nLes EPUB importés apparaissent ici.",
            "Aucun manga pour l'instant.\nLes CBZ et les images importés apparaissent ici.",
            "Aucun document pour l'instant.\nLes PDF, TXT, RTF et DOCX apparaissent ici.",
            "Aucun favori.\nAppuyez longuement sur un titre pour l'ajouter.",
            "Aucune lecture pour l'instant."};
    private static final int[] COVERS = {0xFF5B4BEA, 0xFF0E9F9A, 0xFFD6456F, 0xFFE07B1F, 0xFF2F6FE0, 0xFF1F9D55};

    private Db db;
    private int page;
    private String query = "";
    private LinearLayout content;
    private final List<TextView> chips = new ArrayList<>();
    private List<Book> books = new ArrayList<>();
    private BaseAdapter adapter;

    @Override public void onCreate(Bundle state) {
        Theme.apply(this);
        super.onCreate(state);
        db = new Db(this);
        if (state != null) page = state.getInt("page");

        int p = Theme.dp(this, 16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.bg(this));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(p, p, p, Theme.dp(this, 8));
        ImageView logo = new ImageView(this);
        logo.setImageResource(com.sc8.app.R.drawable.logo_sc8);
        head.addView(logo, new LinearLayout.LayoutParams(Theme.dp(this, 44), Theme.dp(this, 44)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(Theme.dp(this, 12), 0, 0, 0);
        TextView title = text(SplashActivity.wordmark(), 26, Theme.fg(this));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setLetterSpacing(0.06f);
        names.addView(title);
        names.addView(text("Le plaisir de lire, sans limites.", 12, Theme.muted(this)));
        head.addView(names);
        root.addView(head);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(p, 0, p, Theme.dp(this, 8));
        for (int i = 0; i < PAGES.length; i++) {
            final int n = i;
            TextView chip = text(PAGES[i], 14, 0);
            chip.setPadding(Theme.dp(this, 14), Theme.dp(this, 8), Theme.dp(this, 14), Theme.dp(this, 8));
            chip.setOnClickListener(v -> { page = n; show(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = Theme.dp(this, 8);
            tabs.addView(chip, lp);
            chips.add(chip);
        }
        scroll.addView(tabs);
        root.addView(scroll);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(p, 0, p, 0);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        Theme.chrome(this);
    }

    @Override protected void onResume() { super.onResume(); show(); }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("page", page); }

    private TextView text(CharSequence s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        if (color != 0) t.setTextColor(color);
        return t;
    }

    private TextView pill(String label, boolean filled, Runnable action) {
        TextView t = text(label, 15, filled ? Theme.onAccent(this) : Theme.fg(this));
        t.setGravity(Gravity.CENTER);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(Theme.dp(this, 16), Theme.dp(this, 12), Theme.dp(this, 16), Theme.dp(this, 12));
        t.setBackground(Theme.round(filled ? Theme.accent(this) : Theme.surface(this), 14, this));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Theme.dp(this, 8);
        return lp;
    }

    private void show() {
        for (int i = 0; i < chips.size(); i++) {
            TextView c = chips.get(i);
            boolean on = i == page;
            c.setTextColor(on ? Theme.onAccent(this) : Theme.fg(this));
            c.setBackground(Theme.round(on ? Theme.accent(this) : Theme.surface(this), 20, this));
        }
        content.removeAllViews();
        if (page == 6) { settings(); return; }

        EditText search = new EditText(this);
        search.setHint("Rechercher un titre");
        search.setHintTextColor(Theme.muted(this));
        search.setTextColor(Theme.fg(this));
        search.setSingleLine();
        search.setText(query);
        search.setPadding(Theme.dp(this, 16), Theme.dp(this, 12), Theme.dp(this, 16), Theme.dp(this, 12));
        search.setBackground(Theme.round(Theme.surface(this), 14, this));
        content.addView(search, gap());
        content.addView(pill("+  Importer des fichiers", true, this::pick), gap());

        TextView empty = text(EMPTY[page], 15, Theme.muted(this));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, Theme.dp(this, 32), 0, 0);
        content.addView(empty);

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(Theme.dp(this, 8));
        list.setSelector(android.R.color.transparent);
        adapter = new Rows();
        list.setAdapter(adapter);
        content.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        fill(empty);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { query = s.toString(); fill(empty); }
            public void afterTextChanged(Editable e) { }
        });
        list.setOnItemClickListener((a, v, i, id) -> open(books.get(i)));
        list.setOnItemLongClickListener((a, v, i, id) -> { menu(books.get(i), empty); return true; });
    }

    private void fill(TextView empty) {
        String[] where = {"1", "category='livre'", "category='manga'", "category='document'", "favorite=1", "opened>0"};
        String order = page == 0 || page == 5 ? "opened DESC, id DESC" : "title COLLATE NOCASE";
        books = db.list(where[page], query, order);
        adapter.notifyDataSetChanged();
        empty.setVisibility(books.isEmpty() ? View.VISIBLE : View.GONE);
        if (!books.isEmpty()) return;
        empty.setText(query.isEmpty() ? EMPTY[page] : "Aucun résultat pour « " + query + " ».");
    }

    private class Rows extends BaseAdapter {
        @Override public int getCount() { return books.size(); }
        @Override public Object getItem(int i) { return books.get(i); }
        @Override public long getItemId(int i) { return books.get(i).id; }
        @Override public View getView(int i, View v, ViewGroup parent) {
            Row r;
            if (v == null) { r = new Row(); v = r.root; v.setTag(r); } else r = (Row) v.getTag();
            r.bind(books.get(i));
            return v;
        }
    }

    private class Row {
        final LinearLayout root = new LinearLayout(MainActivity.this);
        final TextView cover = text("", 24, Color_WHITE), title = text("", 16, Theme.fg(MainActivity.this)),
                sub = text("", 12, Theme.muted(MainActivity.this)), star = text("★", 18, Theme.accent(MainActivity.this));
        final ProgressBar bar = new ProgressBar(MainActivity.this, null, android.R.attr.progressBarStyleHorizontal);

        Row() {
            int d = Theme.dp(MainActivity.this, 10);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(d, d, d, d);
            root.setBackground(Theme.round(Theme.surface(MainActivity.this), 16, MainActivity.this));
            cover.setGravity(Gravity.CENTER);
            cover.setTypeface(null, android.graphics.Typeface.BOLD);
            root.addView(cover, new LinearLayout.LayoutParams(Theme.dp(MainActivity.this, 52), Theme.dp(MainActivity.this, 72)));
            LinearLayout col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(d, 0, d, 0);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(title);
            col.addView(sub);
            bar.setMax(100);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Theme.accent(MainActivity.this)));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Theme.dp(MainActivity.this, 4));
            bp.topMargin = Theme.dp(MainActivity.this, 8);
            col.addView(bar, bp);
            root.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            root.addView(star);
        }

        void bind(Book b) {
            String name = b.title == null ? "" : b.title.trim();
            String initial = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
            String ext = b.ext.toUpperCase(Locale.ROOT);
            SpannableString s = new SpannableString(initial + "\n" + ext);
            s.setSpan(new RelativeSizeSpan(0.4f), initial.length() + 1, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            cover.setText(s);
            cover.setBackground(Theme.round(COVERS[(name.hashCode() & 0x7fffffff) % COVERS.length], 10, MainActivity.this));
            title.setText(name.isEmpty() ? "Sans titre" : name);
            int percent = b.total > 1 ? Math.min(100, (b.position + 1) * 100 / b.total) : 0;
            boolean started = b.opened > 0 && b.total > 0;
            sub.setText(ext + "  ·  " + (started ? percent + " % lu" : "Nouveau"));
            bar.setProgress(started ? percent : 0);
            star.setVisibility(b.favorite ? View.VISIBLE : View.GONE);
        }
    }

    private static final int Color_WHITE = 0xFFFFFFFF;

    private void menu(Book b, TextView empty) {
        String[] items = {b.favorite ? "Retirer des favoris" : "Ajouter aux favoris",
                "Classer dans Livres", "Classer dans Mangas", "Classer dans Documents", "Supprimer de SC8"};
        new AlertDialog.Builder(this).setTitle(b.title).setItems(items, (d, i) -> {
            if (i == 4) {
                db.delete(b.id);
                new File(b.path).delete();
            } else {
                if (i == 0) b.favorite = !b.favorite;
                else b.category = i == 1 ? Formats.BOOK : i == 2 ? Formats.MANGA : Formats.DOC;
                db.save(b);
            }
            fill(empty);
        }).show();
    }

    private void settings() {
        content.addView(text("Thème", 16, Theme.muted(this)), gap());
        String[] names = {"Automatique (suit le téléphone)", "Lumineux", "Sombre"};
        int current = Theme.prefs(this).getInt("theme", 0);
        for (int i = 0; i < names.length; i++) {
            final int mode = i;
            content.addView(pill((i == current ? "✓  " : "") + names[i], i == current, () -> {
                Theme.prefs(this).edit().putInt("theme", mode).apply();
                recreate();
            }), gap());
        }
        TextView about = text("SC8 · version 0.3\nLe plaisir de lire, sans limites.\n"
                + "Fonctionne entièrement hors ligne : vos fichiers restent sur ce téléphone.", 13, Theme.muted(this));
        about.setPadding(0, Theme.dp(this, 24), 0, 0);
        content.addView(about);
    }

    private void open(Book b) {
        if (!new File(b.path).exists()) { error("Fichier introuvable. Importez-le à nouveau."); return; }
        b.opened = System.currentTimeMillis();
        db.save(b);
        Class<?> reader = b.ext.matches("epub|txt|rtf|docx") ? TextReaderActivity.class : PageReaderActivity.class;
        startActivity(new Intent(this, reader).putExtra("id", b.id));
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, 1);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null)
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        Toast.makeText(this, "Importation…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            List<String> failed = new ArrayList<>();
            for (Uri u : uris) {
                String name = "fichier";
                File copy = null;
                try {
                    try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                        if (c != null && c.moveToFirst()) name = c.getString(0);
                    }
                    String ext = Formats.extension(name);
                    if (!Formats.supported(ext)) { failed.add(name + " : format non pris en charge"); continue; }
                    // Nom interne aléatoire : le nom fourni ne sert jamais de chemin.
                    copy = new File(getFilesDir(), UUID.randomUUID() + "." + ext);
                    try (InputStream in = getContentResolver().openInputStream(u)) {
                        Files.copy(in, copy.toPath());
                    }
                    db.add(name.substring(0, name.lastIndexOf('.')), copy.getPath(), ext, Formats.category(ext));
                } catch (Exception e) {
                    if (copy != null) copy.delete();
                    failed.add(name + " : importation impossible");
                }
            }
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                show();
                if (!failed.isEmpty()) error(TextUtils.join("\n", failed));
            });
        }).start();
    }

    private void error(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("OK", null).show();
    }
}
