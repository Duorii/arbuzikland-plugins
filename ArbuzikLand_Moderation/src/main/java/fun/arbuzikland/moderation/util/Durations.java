package fun.arbuzikland.moderation.util;

import java.util.Locale;

/**
 * Сроки наказаний. Внутри — миллисекунды, {@link #PERMANENT} (= -1) — навсегда.
 * В конфиге и командах: «30m», «1h», «1d», «2w», «perm»; по-русски тоже: «30м», «1ч», «7д», «2н», «навсегда».
 */
public final class Durations {

    public static final long PERMANENT = -1;
    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;
    private static final long DAY = 24 * HOUR;
    private static final long WEEK = 7 * DAY;

    private Durations() {}

    /** @return миллисекунды, {@link #PERMANENT} или null, если строка не похожа на срок. */
    public static Long parse(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return null;
        }
        if (s.equals("perm") || s.equals("permanent") || s.equals("forever") || s.equals("навсегда")
                || s.equals("перм") || s.equals("∞")) {
            return PERMANENT;
        }
        long total = 0;
        int i = 0;
        boolean any = false;
        while (i < s.length()) {
            int start = i;
            while (i < s.length() && Character.isDigit(s.charAt(i))) {
                i++;
            }
            if (start == i) {
                return null;
            }
            long n;
            try {
                n = Long.parseLong(s.substring(start, i));
            } catch (NumberFormatException e) {
                return null;
            }
            int unitStart = i;
            while (i < s.length() && !Character.isDigit(s.charAt(i))) {
                i++;
            }
            String unit = s.substring(unitStart, i).trim();
            long mult = switch (unit) {
                case "m", "min", "м", "мин" -> MIN;
                case "h", "ч", "час" -> HOUR;
                case "d", "д", "дн", "день", "дня", "дней" -> DAY;
                case "w", "н", "нед" -> WEEK;
                case "" -> MIN;
                default -> -1;
            };
            if (mult < 0 || n > 10_000_000L) {
                return null;
            }
            total += n * mult;
            any = true;
        }
        return any && total > 0 ? total : null;
    }

    /** Короткая запись для конфига и команд: 1d, 3h, 30m, perm. */
    public static String code(long millis) {
        if (millis == PERMANENT) {
            return "perm";
        }
        if (millis % DAY == 0) {
            return (millis / DAY) + "d";
        }
        if (millis % HOUR == 0) {
            return (millis / HOUR) + "h";
        }
        return Math.max(1, millis / MIN) + "m";
    }

    /** По-русски для людей: «30 минут», «1 час», «7 дней», «навсегда». */
    public static String human(long millis) {
        if (millis == PERMANENT) {
            return "навсегда";
        }
        if (millis % DAY == 0) {
            long d = millis / DAY;
            return d + " " + Text.plural(d, "день", "дня", "дней");
        }
        if (millis % HOUR == 0) {
            long h = millis / HOUR;
            return h + " " + Text.plural(h, "час", "часа", "часов");
        }
        long m = Math.max(1, millis / MIN);
        return m + " " + Text.plural(m, "минута", "минуты", "минут");
    }

    /** Совсем коротко, для значков: «30М», «1Ч», «7Д», «∞». */
    public static String badge(long millis) {
        if (millis == PERMANENT) {
            return "∞";
        }
        if (millis % DAY == 0) {
            return (millis / DAY) + "Д";
        }
        if (millis % HOUR == 0) {
            return (millis / HOUR) + "Ч";
        }
        return Math.max(1, millis / MIN) + "М";
    }

    /** Больше ли срок a, чем b (навсегда — больше всего). */
    public static boolean longer(long a, long b) {
        if (a == b) {
            return false;
        }
        if (a == PERMANENT) {
            return true;
        }
        if (b == PERMANENT) {
            return false;
        }
        return a > b;
    }
}
