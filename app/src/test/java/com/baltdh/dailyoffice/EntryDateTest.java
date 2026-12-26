package com.baltdh.dailyoffice;

import org.junit.Test;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EntryDateTest {
    @Test public void identifiesLegacyEntriesWithoutInventingADate() {
        assertEquals("Data não registrada (lançamento antigo)", EntryDate.formatOrUnknown(0));
        assertEquals("Data não registrada (lançamento antigo)", EntryDate.formatOrUnknown(-1));
    }

    @Test public void formatsTimestampUsingBrazilianDayFirstPattern() {
        String formatted = EntryDate.format(0L);
        assertTrue(formatted.matches("\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}"));
    }

    @Test public void readsReceiptDatesAndRejectsImpossibleOnes() {
        assertEquals("2026-11-25", EntryDate.parseReceipt("25/11/2026").toString());
        assertEquals("2026-11-25", EntryDate.parseReceipt("25.11.26").toString());
        assertEquals("2026-11-25", EntryDate.parseReceipt("2026-11-25").toString());
        assertNull(EntryDate.parseReceipt("31/02/2026"));
        assertNull(EntryDate.parseReceipt("99/99/2026"));
        assertNull(EntryDate.parseReceipt(""));
    }

    @Test public void prefersTheInformedDateOverTheRegistrationDate() {
        assertEquals("2026-12-31", EntryDate.effective("2026-12-31", 1_800_000_000_000L).toString());
        assertNull(EntryDate.effective("", 0));
    }
}
