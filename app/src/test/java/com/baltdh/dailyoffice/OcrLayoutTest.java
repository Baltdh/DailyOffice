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
                new OcrLayout.Line("R$ 20,00", 300, 400, 98, 118),
                new OcrLayout.Line("MERCADO", 10, 120, 10, 30),
                new OcrLayout.Line("TOTAL A PAGAR", 10, 160, 102, 122)), 0f));
    }

    @Test public void keepsPriceWithItsProductInATiltedPhoto() {
        // 3 graus: em 800 px a linha desce cerca de 42 px, mais que a altura do texto.
        List<OcrLayout.Line> lines = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            int y = 100 + i * 40;
            lines.add(new OcrLayout.Line("ITEM" + i, 0, 100, y + 3, y + 29));
            lines.add(new OcrLayout.Line(i + ",50", 800, 900, y + 45, y + 71));
        }
        assertEquals("ITEM0  0,50\nITEM1  1,50\nITEM2  2,50\nITEM3  3,50", OcrLayout.join(lines, 3f));
    }

    /** Com o comparador antigo, notas longas derrubavam o app ("Comparison method violates..."). */
    @Test public void sortsLongTiltedReceiptsWithoutFailing() {
        Random random = new Random(7);
        for (int round = 0; round < 500; round++) {
            List<OcrLayout.Line> lines = new ArrayList<>();
            for (int i = 0; i < 120; i++) {
                int top = random.nextInt(200);
                int left = random.nextInt(900);
                lines.add(new OcrLayout.Line("x", left, left + 40, top, top + 18));
            }
            assertEquals(120, OcrLayout.join(lines, 0f).replaceAll("\\s", "").length());
        }
    }
}
