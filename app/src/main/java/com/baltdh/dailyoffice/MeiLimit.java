package com.baltdh.dailyoffice;

/**
 * Teto anual de faturamento do MEI.
 * R$ 81 mil até 2026; R$ 110 mil em 2027 e R$ 140 mil a partir de 2028 (Lei Complementar 238/2026).
 */
public final class MeiLimit {
    private MeiLimit() { }

    public static long annualCents(int year) {
        if (year <= 2026) return 8_100_000L;
        if (year == 2027) return 11_000_000L;
        return 14_000_000L;
    }

    /** No ano de abertura o teto é proporcional aos meses de atividade, contando o mês de abertura. */
    public static long forYear(int year, int openingYear, int openingMonth) {
        if (openingMonth < 1 || openingMonth > 12) throw new IllegalArgumentException("Mês inválido");
        long annual = annualCents(year);
        return year == openingYear ? annual * (13 - openingMonth) / 12 : annual;
    }

    /** Fração usada em milésimos (0 a 1000), sem estourar com valores muito altos. */
    public static int usedPerMille(long revenueCents, long limitCents) {
        if (revenueCents <= 0) return 0;
        if (revenueCents >= limitCents) return 1000;
        return (int) (revenueCents * 1000 / limitCents);
    }
}
