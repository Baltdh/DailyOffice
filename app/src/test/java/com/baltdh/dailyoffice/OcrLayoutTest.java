package com.baltdh.dailyoffice;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;

public class OcrLayoutTest {
    @Test public void joinsLabelAndAmountFromDifferentColumns() {
        assertEquals("MERCADO\nTOTAL A PAGAR  R$ 20,00", OcrLayout.join(Arrays.asList(
                new OcrLayout.Line("R$ 20,00", 300, 98, 118),
                new OcrLayout.Line("MERCADO", 10, 10, 30),
                new OcrLayout.Line("TOTAL A PAGAR", 10, 102, 122))));
    }

    /** Com o comparador antigo, notas longas derrubavam o app ("Comparison method violates..."). */
    @Test public void sortsLongTiltedReceiptsWithoutFailing() {
        Random random = new Random(7);
        for (int round = 0; round < 500; round++) {
            List<OcrLayout.Line> lines = new ArrayList<>();
            for (int i = 0; i < 120; i++) {
                int top = random.nextInt(200);
                lines.add(new OcrLayout.Line("x", random.nextInt(900), top, top + 18));
            }
            assertEquals(120, OcrLayout.join(lines).replaceAll("\\s", "").length());
        }
    }
}
