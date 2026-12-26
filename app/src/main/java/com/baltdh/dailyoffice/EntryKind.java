package com.baltdh.dailyoffice;

/** Categorias gravadas no banco. Os textos são persistidos: não altere sem migração. */
public final class EntryKind {
    public static final String BUSINESS_REVENUE = "Receita empresarial";
    public static final String BUSINESS_EXPENSE = "Despesa empresarial";
    public static final String PERSONAL_REVENUE = "Receita pessoal";
    public static final String PERSONAL_EXPENSE = "Despesa pessoal";
    public static final String CONTRIBUTION = "Aporte pessoal";
    public static final String BUSINESS_EXPENSE_PERSONAL = "Despesa da empresa paga pessoalmente";
    public static final String TRANSFER = "Transferência entre contas próprias";

    private static final String[] ALL = {BUSINESS_REVENUE, BUSINESS_EXPENSE, PERSONAL_REVENUE,
            PERSONAL_EXPENSE, CONTRIBUTION, BUSINESS_EXPENSE_PERSONAL, TRANSFER};

    private EntryKind() { }

    public static String[] all() { return ALL.clone(); }

    public static int indexOf(String kind) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].equals(kind)) return i;
        return -1;
    }

    public static boolean isRevenue(String kind) {
        return BUSINESS_REVENUE.equals(kind) || PERSONAL_REVENUE.equals(kind);
    }

    public static boolean isExpense(String kind) {
        return BUSINESS_EXPENSE.equals(kind) || PERSONAL_EXPENSE.equals(kind)
                || BUSINESS_EXPENSE_PERSONAL.equals(kind);
    }

    public static boolean isBusiness(String kind) {
        return BUSINESS_REVENUE.equals(kind) || BUSINESS_EXPENSE.equals(kind)
                || BUSINESS_EXPENSE_PERSONAL.equals(kind);
    }

    public static boolean isPersonal(String kind) {
        return PERSONAL_REVENUE.equals(kind) || PERSONAL_EXPENSE.equals(kind) || CONTRIBUTION.equals(kind);
    }

    /** Aportes, transferências e despesas já pagas pela pessoa física nunca ficam em aberto. */
    public static boolean canBePending(String kind) {
        return isRevenue(kind) || BUSINESS_EXPENSE.equals(kind) || PERSONAL_EXPENSE.equals(kind);
    }
}
