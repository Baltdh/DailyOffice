package com.baltdh.dailyoffice;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class MeiLimitTest {
    @Test public void usesTheCeilingOfEachYear() {
        assertEquals(8_100_000L, MeiLimit.forYear(2026, 2020, 5));
        assertEquals(11_000_000L, MeiLimit.forYear(2027, 2026, 8));
        assertEquals(14_000_000L, MeiLimit.forYear(2028, 2026, 8));
        assertEquals(14_000_000L, MeiLimit.forYear(2030, 2026, 8));
    }

    @Test public void isProportionalOnlyInTheOpeningYear() {
        assertEquals(3_375_000L, MeiLimit.forYear(2026, 2026, 8));
        assertEquals(8_100_000L, MeiLimit.forYear(2026, 2026, 1));
        assertEquals(675_000L, MeiLimit.forYear(2026, 2026, 12));
    }

    @Test public void progressNeverOverflows() {
        assertEquals(0, MeiLimit.usedPerMille(0, 8_100_000L));
        assertEquals(500, MeiLimit.usedPerMille(4_050_000L, 8_100_000L));
        assertEquals(1000, MeiLimit.usedPerMille(Long.MAX_VALUE, 8_100_000L));
    }
}
