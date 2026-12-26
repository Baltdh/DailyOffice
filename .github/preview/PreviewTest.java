package com.baltdh.dailyoffice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.test.platform.app.InstrumentationRegistry;
import android.app.Instrumentation;
import org.junit.Test;
import java.io.*;
import static org.junit.Assert.*;

public class PreviewTest {
    final Instrumentation in = InstrumentationRegistry.getInstrumentation();
    MainActivity a;
    String mode = InstrumentationRegistry.getArguments().getString("mode", "claro");

    void ui(Runnable r) { in.runOnMainSync(r); in.waitForIdleSync(); }
    void shot(String name) throws Exception {
        Thread.sleep(1500);
        Bitmap b = in.getUiAutomation().takeScreenshot();
        Bitmap s = Bitmap.createScaledBitmap(b, 540, b.getHeight() * 540 / b.getWidth(), true);
        try (OutputStream o = new FileOutputStream(new File(a.getExternalFilesDir(null), mode + "-" + name + ".png"))) {
            s.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }
    void add(String kind, String amount, String text, boolean open) {
        ui(() -> ((Spinner) a.findViewById(R.id.input_kind)).setSelection(EntryKind.indexOf(kind)));
        ui(() -> {
            ((EditText) a.findViewById(R.id.input_amount)).getText().append(amount);
            ((EditText) a.findViewById(R.id.input_description)).setText(text);
            ((CheckBox) a.findViewById(R.id.input_pending)).setChecked(open);
            a.findViewById(R.id.button_save).performClick();
        });
    }
    View find(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(text) && v.isShown()) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View f = find(((ViewGroup) v).getChildAt(i), text); if (f != null) return f;
        }
        return null;
    }
    ScrollView scroll(int id) { View v = a.findViewById(id); while (!(v instanceof ScrollView)) v = (View) v.getParent(); return (ScrollView) v; }

    @Test public void tour() throws Exception {
        a = (MainActivity) in.startActivitySync(new Intent(in.getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if (mode.equals("claro")) {
            shot("vazio");
            add(EntryKind.BUSINESS_REVENUE, "18.450,00", "Projeto Loja Aurora", false);
            add(EntryKind.BUSINESS_REVENUE, "3.200,00", "Manutenção mensal", true);
            add(EntryKind.BUSINESS_EXPENSE, "1.289,90", "Fornecedor de embalagens", true);
            add(EntryKind.BUSINESS_EXPENSE_PERSONAL, "349,00", "Teclado para o escritório", false);
            add(EntryKind.PERSONAL_EXPENSE, "212,35", "Farmácia Central", false);
            add(EntryKind.TRANSFER, "1.000,00", "Conta PJ para poupança", false);
            Thread.sleep(4000);
            File receipt = new File(a.getExternalFilesDir(null), "receipt.jpg");
            ui(() -> a.processReceiptImage(Uri.fromFile(receipt)));
            Thread.sleep(12000);
            shot("comprovante");
            ScrollView s = scroll(R.id.button_save);
            ui(() -> s.scrollTo(0, s.getHeight() * 9 / 10));
            shot("formulario");
            assertEquals("45,00", ((EditText) a.findViewById(R.id.input_amount)).getText().toString());
            assertEquals("COOPERATIVA BOA SAFRA", ((EditText) a.findViewById(R.id.input_description)).getText().toString());
            assertTrue(((EditText) a.findViewById(R.id.input_details)).getText().toString().contains("LAPIS PRETO"));
            ui(() -> { a.findViewById(R.id.input_details).requestFocus();
                a.getWindow().getInsetsController().show(android.view.WindowInsets.Type.ime()); });
            shot("teclado");
            ui(() -> a.findViewById(R.id.button_save).performClick());
            Thread.sleep(4000);
        }
        ui(() -> a.findViewById(R.id.tab_home).performClick());
        shot("inicio");
        ScrollView h = scroll(R.id.text_result);
        ui(() -> h.scrollTo(0, 99999));
        shot("inicio-fim");
        ui(() -> a.findViewById(R.id.tab_history).performClick());
        shot("historico");
        if (mode.equals("claro")) {
            View row = find(scroll(R.id.input_search), "COOPERATIVA");
            ui(() -> ((View) row.getParent().getParent()).performClick());
            shot("detalhe");
        } else {
            ui(() -> a.findViewById(R.id.tab_entry).performClick());
            shot("lancar");
        }
    }
}
