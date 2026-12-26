package com.baltdh.dailyoffice;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TextSearchTest {
    @Test public void ignoresAccentsAndCase() {
        assertTrue(TextSearch.matches("cafe", "Café da Praça"));
        assertTrue(TextSearch.matches("PRAÇA", "Cafe da praca"));
        assertTrue(TextSearch.matches("  ", "qualquer"));
        assertFalse(TextSearch.matches("padaria", "Café", null));
    }
}
