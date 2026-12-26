package com.baltdh.dailyoffice;

import java.text.Normalizer;
import java.util.Locale;

/** Busca que ignora acentos e maiúsculas: "cafe" encontra "Café". */
public final class TextSearch {
    private TextSearch() { }

    public static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    public static boolean matches(String query, String... fields) {
        String wanted = normalize(query);
        if (wanted.isEmpty()) return true;
        for (String field : fields) if (normalize(field).contains(wanted)) return true;
        return false;
    }
}
