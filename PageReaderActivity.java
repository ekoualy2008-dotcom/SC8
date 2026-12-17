package com.sc8.app.ui;

import android.app.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.*;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;
import com.sc8.app.core.*;
import com.sc8.app.data.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** PDF, CBZ et images : une seule page est décodée à la fois. */
public class PageReaderActivity extends Activity {
    private static final int MAX_SIDE = 2048;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Db db;
    private Book book;
    private ZoomView view;
    private SeekBar bar;
    private TextView status;
    private PdfRenderer pdf;
    private ZipFile zip;
    private final List<String> entries = new ArrayList<>();
    private int count;

    @Override public void onCreate(Bundle state) {
        Theme.apply(this);
        super.onCreate(state);
        db = new Db(this);
        book = db.get(getIntent().getLongExtra("id", 0));
        if (book == null) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.bg(this));
        view = new ZoomView(this, d -> go(book.position + d));
        root.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new SeekBar(this);
        root.addView(bar);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(Theme.surface(this));
        row.addView(button("‹", () -> go(book.position - 1)));
        status = new TextView(this);
        status.setTextColor(Theme.fg(this));
        status.setGravity(Gravity.CENTER);
        row.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(button("Menu", this::menu));
        row.addView(button("›", () -> go(book.position + 1)));
        root.addView(row);
        setContentView(root);
        Theme.chrome(this);
        view.rtl = Theme.prefs(this).getBoolean("rtl", false);

        try {
            if (book.ext.equals("pdf")) {
                pdf = new PdfRenderer(ParcelFileDescriptor.open(new File(book.path), ParcelFileDescriptor.MODE_READ_ONLY));
                count = pdf.getPageCount();
            } else if (book.ext.equals("cbz")) {
                zip = new ZipFile(book.path);
                for (ZipEntry e : Collections.list(zip.entries()))
                    if (!e.isDirectory() && Formats.isImage(e.getName())) entries.add(e.getName());
                entries.sort(Formats::naturalCompare);
                count = entries.size();
            } else count = 1;
            if (count == 0) throw new IOException("Aucune page lisible");
        } catch (Exception e) {
            fail("Fichier endommagé, protégé ou illisible.");
            return;
        }
        book.total = count;
        bar.setMax(count - 1);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { go(s.getProgress()); }
        });
        go(Math.max(0, Math.min(book.position, count - 1)));
    }

    private void go(int n) {
        if (n < 0 || n >= count) return;
        book.position = n;
        db.save(book);
        bar.setProgress(n);
        status.setText("Page " + (n + 1) + " / " + count);
        worker.execute(() -> {
            try {
                Bitmap b = load(n);
                runOnUiThread(() -> { if (book.position == n) view.show(b); });
            } catch (Exception | OutOfMemoryError e) {
                runOnUiThread(() -> fail("Impossible d'afficher la page " + (n + 1) + "."));
            }
        });
    }

    private Bitmap load(int n) throws IOException {
        if (pdf != null) {
            try (PdfRenderer.Page p = pdf.openPage(n)) {
                float s = Math.min(3f, MAX_SIDE / (float) Math.max(p.getWidth(), p.getHeight()));
                Bitmap b = Bitmap.createBitmap(Math.max(1, (int) (p.getWidth() * s)),
                        Math.max(1, (int) (p.getHeight() * s)), Bitmap.Config.ARGB_8888);
                b.eraseColor(Color.WHITE);
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                return b;
            }
        }
        byte[] data = zip != null ? Zips.read(zip, zip.getEntry(entries.get(n))) : null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        decode(data, o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > MAX_SIDE) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap b = decode(data, o);
        if (b == null) throw new IOException("Image illisible");
        return b;
    }

    private Bitmap decode(byte[] data, BitmapFactory.Options o) {
        return data != null ? BitmapFactory.decodeByteArray(data, 0, data.length, o) : BitmapFactory.decodeFile(book.path, o);
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setTextColor(Theme.accent(this));
        b.setOnClickListener(v -> { if (count > 0) action.run(); });
        return b;
    }

    private void menu() {
        String[] items = {"Aller à la page…", "Ajouter un marque-page", "Marque-pages",
                view.rtl ? "Sens : droite → gauche (changer)" : "Sens : gauche → droite (changer)"};
        new AlertDialog.Builder(this).setItems(items, (d, i) -> {
            if (i == 0) jump();
            else if (i == 1) {
                db.addBookmark(book.id, book.position, 0, "Page " + (book.position + 1));
                Toast.makeText(this, "Marque-page ajouté.", Toast.LENGTH_SHORT).show();
            } else if (i == 2) bookmarks();
            else {
                view.rtl = !view.rtl;
                Theme.prefs(this).edit().putBoolean("rtl", view.rtl).apply();
            }
        }).show();
    }

    private void jump() {
        EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER);
        in.setHint("1 à " + count);
        new AlertDialog.Builder(this).setTitle("Aller à la page").setView(in)
                .setPositiveButton("OK", (d, w) -> {
                    try { go(Integer.parseInt(in.getText().toString().trim()) - 1); }
                    catch (NumberFormatException e) { Toast.makeText(this, "Numéro invalide.", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("Annuler", null).show();
    }

    private void bookmarks() {
        List<Bookmark> list = db.bookmarks(book.id);
        if (list.isEmpty()) { Toast.makeText(this, "Aucun marque-page.", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).label;
        new AlertDialog.Builder(this).setTitle("Marque-pages").setItems(names, (d, i) -> {
            Bookmark m = list.get(i);
            new AlertDialog.Builder(this).setMessage(m.label)
                    .setPositiveButton("Aller", (x, y) -> go(m.position))
                    .setNegativeButton("Supprimer", (x, y) -> db.deleteBookmark(m.id))
                    .setNeutralButton("Annuler", null).show();
        }).show();
    }

    private void fail(String message) {
        if (isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton("OK", (d, w) -> finish()).setCancelable(false).show();
    }

    @Override protected void onDestroy() {
        worker.execute(() -> {
            if (pdf != null) pdf.close();
            try { if (zip != null) zip.close(); } catch (IOException ignored) { }
        });
        worker.shutdown();
        super.onDestroy();
    }
}
