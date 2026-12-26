package com.baltdh.dailyoffice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Reagrupa as linhas do OCR pela posição física, juntando rótulo e valor de colunas diferentes. */
public final class OcrLayout {
    private OcrLayout() { }

    public static final class Line {
        final String text;
        final int left, top, bottom;

        public Line(String text, int left, int top, int bottom) {
            this.text = text;
            this.left = left;
            this.top = top;
            this.bottom = bottom;
        }

        int center() { return (top + bottom) / 2; }
    }

    public static String join(List<Line> input) {
        List<Line> lines = new ArrayList<>(input);
        // A ordenação usa um único critério vertical. Misturar "mesma altura aproximada" no
        // comparador o torna não transitivo, e o sort do Java pode lançar uma exceção.
        Collections.sort(lines, Comparator.comparingInt(Line::center));

        StringBuilder output = new StringBuilder();
        List<Line> row = new ArrayList<>();
        int rowCenter = 0;
        for (Line line : lines) {
            int tolerance = Math.max(10, (line.bottom - line.top) / 2);
            if (!row.isEmpty() && Math.abs(line.center() - rowCenter) > tolerance) {
                appendRow(output, row);
                row.clear();
            }
            rowCenter = row.isEmpty() ? line.center()
                    : (rowCenter * row.size() + line.center()) / (row.size() + 1);
            row.add(line);
        }
        appendRow(output, row);
        return output.toString().trim();
    }

    private static void appendRow(StringBuilder output, List<Line> row) {
        if (row.isEmpty()) return;
        Collections.sort(row, Comparator.comparingInt(line -> line.left));
        for (int i = 0; i < row.size(); i++) {
            if (i > 0) output.append("  ");
            output.append(row.get(i).text);
        }
        output.append('\n');
    }
}
