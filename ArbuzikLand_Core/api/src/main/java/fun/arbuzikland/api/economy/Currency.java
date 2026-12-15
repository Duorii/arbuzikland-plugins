package fun.arbuzikland.api.economy;

/** Валюты сервера. */
public enum Currency {
    /** Игровые монеты (Vault / EssentialsX). Сгорают с вайпом. */
    COINS("монета", "монеты", "монет"),
    /** Донат-валюта «ломтики» (PlayerPoints). Переживают вайп. */
    SLICES("ломтик", "ломтика", "ломтиков");

    private final String one;
    private final String few;
    private final String many;

    Currency(String one, String few, String many) {
        this.one = one;
        this.few = few;
        this.many = many;
    }

    /** «1 монета», «3 монеты», «12 монет». */
    public String word(long n) {
        long a = Math.abs(n) % 100;
        long b = a % 10;
        if (a > 10 && a < 20) return many;
        if (b == 1) return one;
        if (b >= 2 && b <= 4) return few;
        return many;
    }

    /** «1 234 монеты» — с неразрывными пробелами между разрядами. */
    public String format(long n) {
        String digits = Long.toString(Math.abs(n));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return (n < 0 ? "-" : "") + sb + " " + word(n);
    }
}
