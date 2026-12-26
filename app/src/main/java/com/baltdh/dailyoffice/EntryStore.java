package com.baltdh.dailyoffice;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Acesso ao banco local. As migrações só acrescentam colunas e nunca recriam a tabela. */
final class EntryStore {
    static final String FILTER_ALL = "Todos";
    static final String FILTER_BUSINESS = "Empresa";
    static final String FILTER_PERSONAL = "Pessoal";
    static final String FILTER_TRANSFER = "Transf.";
    static final String FILTER_PENDING = "Em aberto";

    /** Lançamentos sem data são anteriores à versão 0.2, de 2026. */
    private static final int UNDATED_ENTRIES_YEAR = 2026;

    private static final String COLUMNS = "id,kind,amount,description,created_at,payment_method,"
            + "purchase_details,receipt_image_path,receipt_original_path,receipt_scanned_path,entry_date,pending";
    private static final String EFFECTIVE_DATE = "CASE WHEN entry_date<>'' THEN entry_date "
            + "WHEN created_at>0 THEN date(created_at/1000,'unixepoch','localtime') ELSE '' END";

    static final class Entry {
        long id, amount, createdAt;
        String kind, description, payment, details, originalPath, scannedPath;
        LocalDate date;
        boolean pending;
    }

    private final SQLiteDatabase db;

    EntryStore(Context context) {
        db = context.openOrCreateDatabase("dailyoffice.db", Context.MODE_PRIVATE, null);
        db.execSQL("CREATE TABLE IF NOT EXISTS entries(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "kind TEXT NOT NULL,amount INTEGER NOT NULL,description TEXT NOT NULL)");
        Set<String> existing = new HashSet<>();
        try (Cursor c = db.rawQuery("PRAGMA table_info(entries)", null)) {
            while (c.moveToNext()) existing.add(c.getString(1));
        }
        for (String column : new String[]{"created_at", "pending"}) {
            if (!existing.contains(column)) {
                db.execSQL("ALTER TABLE entries ADD COLUMN " + column + " INTEGER NOT NULL DEFAULT 0");
            }
        }
        for (String column : new String[]{"payment_method", "purchase_details", "receipt_image_path",
                "receipt_original_path", "receipt_scanned_path", "entry_date"}) {
            if (!existing.contains(column)) {
                db.execSQL("ALTER TABLE entries ADD COLUMN " + column + " TEXT NOT NULL DEFAULT ''");
            }
        }
    }

    void close() { db.close(); }

    void insert(ContentValues values) { db.insertOrThrow("entries", null, values); }

    long sum(String kind) { return sum("kind=?", kind); }

    long sumPending(boolean revenue) {
        return revenue
                ? sum("pending=1 AND kind IN (?,?)", EntryKind.BUSINESS_REVENUE, EntryKind.PERSONAL_REVENUE)
                : sum("pending=1 AND kind IN (?,?)", EntryKind.BUSINESS_EXPENSE, EntryKind.PERSONAL_EXPENSE);
    }

    /** Faturamento da empresa no ano-calendário, que é o período do teto do MEI. */
    long businessRevenue(int year) {
        String where = "kind=? AND (substr(" + EFFECTIVE_DATE + ",1,4)=?";
        if (year == UNDATED_ENTRIES_YEAR) where += " OR (" + EFFECTIVE_DATE + ")=''";
        return sum(where + ")", EntryKind.BUSINESS_REVENUE, String.valueOf(year));
    }

    private long sum(String where, String... args) {
        try {
            return queryLong("SELECT COALESCE(SUM(amount),0) FROM entries WHERE " + where, args);
        } catch (SQLiteException overflow) {
            // SUM falha quando passa de 64 bits; versões antigas aceitavam valores desse tamanho.
            // TOTAL satura em vez de impedir a abertura do aplicativo.
            return queryLong("SELECT CAST(TOTAL(amount) AS INTEGER) FROM entries WHERE " + where, args);
        }
    }

    private long queryLong(String sql, String... args) {
        try (Cursor c = db.rawQuery(sql, args)) { return c.moveToFirst() ? c.getLong(0) : 0L; }
    }

    boolean isEmpty() { return queryLong("SELECT COUNT(*) FROM (SELECT 1 FROM entries LIMIT 1)") == 0; }

    /** Devolve até limit lançamentos, do mais recente para o mais antigo, pulando os offset primeiros. */
    List<Entry> find(String filter, String query, int offset, int limit) {
        List<Entry> found = new ArrayList<>();
        int skipped = 0;
        try (Cursor c = db.rawQuery("SELECT " + COLUMNS + " FROM entries ORDER BY "
                + EFFECTIVE_DATE + " DESC, id DESC", null)) {
            while (found.size() < limit && c.moveToNext()) {
                Entry entry = read(c);
                if (!matchesFilter(entry, filter)) continue;
                if (!TextSearch.matches(query, entry.description, entry.details, entry.kind, entry.payment,
                        "R$ " + BrazilianMoney.formatCents(entry.amount),
                        entry.date == null ? "" : EntryDate.formatDay(entry.date))) continue;
                if (skipped++ < offset) continue;
                found.add(entry);
            }
        }
        return found;
    }

    private static boolean matchesFilter(Entry entry, String filter) {
        switch (filter) {
            case FILTER_BUSINESS: return EntryKind.isBusiness(entry.kind);
            case FILTER_PERSONAL: return EntryKind.isPersonal(entry.kind);
            case FILTER_TRANSFER: return EntryKind.TRANSFER.equals(entry.kind);
            case FILTER_PENDING: return entry.pending;
            default: return true;
        }
    }

    private static Entry read(Cursor c) {
        Entry e = new Entry();
        e.id = c.getLong(0);
        e.kind = c.getString(1);
        e.amount = c.getLong(2);
        e.description = c.getString(3);
        e.createdAt = c.getLong(4);
        e.payment = c.getString(5);
        e.details = c.getString(6);
        e.originalPath = c.getString(8);
        e.scannedPath = c.getString(9).isEmpty() ? c.getString(7) : c.getString(9);
        e.date = EntryDate.effective(c.getString(10), e.createdAt);
        e.pending = c.getInt(11) != 0;
        return e;
    }

    void settle(long id) {
        ContentValues values = new ContentValues();
        values.put("pending", 0);
        db.update("entries", values, "id=?", new String[]{String.valueOf(id)});
    }

    /** Remove o registro e devolve os caminhos dos comprovantes que ficaram sem dono. */
    Set<String> delete(long id) {
        String[] key = {String.valueOf(id)};
        Set<String> paths = new HashSet<>();
        try (Cursor c = db.rawQuery("SELECT receipt_image_path,receipt_original_path,receipt_scanned_path "
                + "FROM entries WHERE id=?", key)) {
            if (c.moveToFirst()) for (int i = 0; i < 3; i++) if (!c.getString(i).isEmpty()) paths.add(c.getString(i));
        }
        if (db.delete("entries", "id=?", key) == 0) paths.clear();
        return paths;
    }

    Cursor exportCursor() {
        return db.rawQuery("SELECT id,created_at,kind,amount,description,payment_method,purchase_details,"
                + "entry_date,pending FROM entries ORDER BY id ASC", null);
    }
}
