package com.baltdh.dailyoffice;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivityTest {
    private static MainActivity open() { return Robolectric.buildActivity(MainActivity.class).setup().get(); }

    private static SQLiteDatabase database() {
        return RuntimeEnvironment.getApplication().openOrCreateDatabase("dailyoffice.db", Context.MODE_PRIVATE, null);
    }

    private static void save(MainActivity a, String kind, String amount, String description) {
        ((Spinner) a.findViewById(R.id.input_kind)).setSelection(EntryKind.indexOf(kind));
        // append passa pelos mesmos filtros da digitação; setText não passaria.
        ((EditText) a.findViewById(R.id.input_amount)).getText().append(amount);
        ((EditText) a.findViewById(R.id.input_description)).setText(description);
        a.findViewById(R.id.button_save).performClick();
    }

    private static String text(MainActivity a, int id) { return ((TextView) a.findViewById(id)).getText().toString(); }

    @Test public void acceptsBrazilianSeparatorsWhileTypingAndUpdatesTheResult() {
        MainActivity a = open();
        save(a, EntryKind.BUSINESS_REVENUE, "1.234,56", "Venda");
        save(a, EntryKind.BUSINESS_EXPENSE, "34,56", "Compra");
        assertEquals("R$ 1.200,00", text(a, R.id.text_result));
        assertEquals("", text(a, R.id.input_amount));
    }

    @Test public void keepsTheFormOpenWhenTheAmountIsInvalid() {
        MainActivity a = open();
        save(a, EntryKind.BUSINESS_REVENUE, "", "Venda");
        assertNotNull(((EditText) a.findViewById(R.id.input_amount)).getError());
        assertEquals("Venda", text(a, R.id.input_description));
    }

    @Test public void restoresTypedFieldsWhenTheScreenIsRecreated() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ((EditText) controller.get().findViewById(R.id.input_amount)).setText("12,50");
        ((EditText) controller.get().findViewById(R.id.input_description)).setText("Padaria");
        controller.recreate();
        assertEquals("12,50", text(controller.get(), R.id.input_amount));
        assertEquals("Padaria", text(controller.get(), R.id.input_description));
    }

    @Test public void migratesTheFirstDatabaseVersionAndSurvivesOversizedAmounts() {
        try (SQLiteDatabase db = database()) {
            db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY,kind TEXT NOT NULL,amount INTEGER NOT NULL,description TEXT NOT NULL)");
            for (int i = 0; i < 2; i++) {
                db.execSQL("INSERT INTO entries(kind,amount,description) VALUES('Receita empresarial',9000000000000000000,'Antigo')");
            }
        }
        assertTrue(text(open(), R.id.text_result).startsWith("R$ "));
    }

    @Test public void countsOnlyThisYearTowardsTheMeiLimit() {
        MainActivity first = open();
        save(first, EntryKind.BUSINESS_REVENUE, "100,00", "Deste ano");
        save(first, EntryKind.BUSINESS_REVENUE, "900,00", "De outro ano");
        try (SQLiteDatabase db = database()) {
            db.execSQL("UPDATE entries SET entry_date='2020-05-10' WHERE description='De outro ano'");
        }
        assertTrue(text(open(), R.id.text_mei).startsWith("R$ 100,00 de "));
    }

    @Test public void recordsOpenAmountsAndNeverForTransfers() {
        MainActivity a = open();
        ((CheckBox) a.findViewById(R.id.input_pending)).setChecked(true);
        save(a, EntryKind.BUSINESS_REVENUE, "50,00", "Cliente");
        ((CheckBox) a.findViewById(R.id.input_pending)).setChecked(true);
        save(a, EntryKind.TRANSFER, "70,00", "Entre contas");
        try (SQLiteDatabase db = database();
             Cursor c = db.rawQuery("SELECT description FROM entries WHERE pending=1", null)) {
            assertEquals(1, c.getCount());
            c.moveToFirst();
            assertEquals("Cliente", c.getString(0));
        }
    }

    @Test public void eachTabShowsItsOwnPage() {
        MainActivity a = open();
        a.findViewById(R.id.tab_history).performClick();
        assertTrue(a.findViewById(R.id.input_search).isShown());
        a.findViewById(R.id.tab_entry).performClick();
        assertTrue(a.findViewById(R.id.button_save).isShown());
        assertEquals(View.GONE, ((View) a.findViewById(R.id.input_search).getParent().getParent()).getVisibility());
    }
}
