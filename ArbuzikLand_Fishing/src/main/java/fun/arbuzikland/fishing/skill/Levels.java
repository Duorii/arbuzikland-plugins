package fun.arbuzikland.fishing.skill;

/** Кривая опыта рыбака. Уровень 1 — старт, максимум {@link #MAX_LEVEL}. */
public final class Levels {

    public static final int MAX_LEVEL = 51;
    private static final long[] TOTAL = new long[MAX_LEVEL + 1];

    static {
        // TOTAL[L] — сколько всего опыта нужно, чтобы стать уровнем L
        TOTAL[1] = 0;
        for (int l = 1; l < MAX_LEVEL; l++) {
            TOTAL[l + 1] = TOTAL[l] + need(l);
        }
    }

    private Levels() {}

    /** Опыт, чтобы перейти с уровня l на l+1. */
    public static long need(int l) {
        return Math.round(60 + 25 * Math.pow(l, 1.35));
    }

    public static int level(long xp) {
        int l = 1;
        while (l < MAX_LEVEL && xp >= TOTAL[l + 1]) {
            l++;
        }
        return l;
    }

    public static long totalFor(int level) {
        return TOTAL[Math.max(1, Math.min(MAX_LEVEL, level))];
    }

    /** Сколько опыта набрано внутри текущего уровня и сколько нужно до следующего. */
    public static long[] progress(long xp) {
        int l = level(xp);
        if (l >= MAX_LEVEL) {
            return new long[]{1, 1};
        }
        return new long[]{xp - TOTAL[l], TOTAL[l + 1] - TOTAL[l]};
    }
}
