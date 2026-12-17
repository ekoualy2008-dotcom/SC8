package com.sc8.app.data;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

public class Db extends SQLiteOpenHelper {
    public Db(Context c) { super(c, "sc8.db", null, 2); }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE books(id INTEGER PRIMARY KEY, title TEXT, path TEXT, ext TEXT, category TEXT,"
                + " favorite INTEGER DEFAULT 0, position INTEGER DEFAULT 0, scroll REAL DEFAULT 0,"
                + " opened INTEGER DEFAULT 0, total INTEGER DEFAULT 0)");
        d.execSQL("CREATE TABLE bookmarks(id INTEGER PRIMARY KEY, book_id INTEGER, position INTEGER,"
                + " scroll REAL DEFAULT 0, label TEXT)");
    }

    @Override public void onUpgrade(SQLiteDatabase d, int from, int to) {
        if (from < 2) {
            d.execSQL("ALTER TABLE books ADD COLUMN total INTEGER DEFAULT 0");
            d.execSQL("CREATE TABLE IF NOT EXISTS bookmarks(id INTEGER PRIMARY KEY, book_id INTEGER, position INTEGER,"
                    + " scroll REAL DEFAULT 0, label TEXT)");
        }
    }

    public void add(String title, String path, String ext, String category) {
        ContentValues v = new ContentValues();
        v.put("title", title); v.put("path", path); v.put("ext", ext); v.put("category", category);
        getWritableDatabase().insertOrThrow("books", null, v);
    }

    public List<Book> list(String where, String search, String order) {
        String sql = "SELECT id,title,path,ext,category,favorite,position,scroll,opened,total FROM books WHERE "
                + where + " AND title LIKE ? ORDER BY " + order;
        List<Book> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{"%" + search + "%"})) {
            while (c.moveToNext()) out.add(from(c));
        }
        return out;
    }

    public Book get(long id) {
        List<Book> l = list("id=" + id, "", "id");
        return l.isEmpty() ? null : l.get(0);
    }

    private static Book from(Cursor c) {
        Book b = new Book();
        b.id = c.getLong(0); b.title = c.getString(1); b.path = c.getString(2); b.ext = c.getString(3);
        b.category = c.getString(4); b.favorite = c.getInt(5) == 1; b.position = c.getInt(6);
        b.offset = c.getFloat(7); b.opened = c.getLong(8); b.total = c.getInt(9);
        return b;
    }

    public void save(Book b) {
        ContentValues v = new ContentValues();
        v.put("favorite", b.favorite ? 1 : 0); v.put("position", b.position); v.put("scroll", b.offset);
        v.put("opened", b.opened); v.put("category", b.category); v.put("total", b.total);
        getWritableDatabase().update("books", v, "id=" + b.id, null);
    }

    public void delete(long id) {
        getWritableDatabase().delete("books", "id=" + id, null);
        getWritableDatabase().delete("bookmarks", "book_id=" + id, null);
    }

    public void addBookmark(long bookId, int position, float scroll, String label) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId); v.put("position", position); v.put("scroll", scroll); v.put("label", label);
        getWritableDatabase().insertOrThrow("bookmarks", null, v);
    }

    public List<Bookmark> bookmarks(long bookId) {
        List<Bookmark> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,position,scroll,label FROM bookmarks WHERE book_id=" + bookId + " ORDER BY position, scroll", null)) {
            while (c.moveToNext()) {
                Bookmark m = new Bookmark();
                m.id = c.getLong(0); m.position = c.getInt(1); m.scroll = c.getFloat(2); m.label = c.getString(3);
                out.add(m);
            }
        }
        return out;
    }

    public void deleteBookmark(long id) { getWritableDatabase().delete("bookmarks", "id=" + id, null); }
}
