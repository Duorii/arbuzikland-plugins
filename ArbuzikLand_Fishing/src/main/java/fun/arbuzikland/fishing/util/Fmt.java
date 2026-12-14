package fun.arbuzikland.fishing.util;

import java.util.Locale;

/** Числа для рыбаков: «1,25 кг», «43 см», «+12 %». */
public final class Fmt {

    private Fmt() {}

    public static String kg(double kg) {
        if (kg < 1) {
            return Math.round(kg * 1000) + " г";
        }
        String s = kg < 10 ? String.format(Locale.ROOT, "%.2f", kg) : kg < 100
                ? String.format(Locale.ROOT, "%.1f", kg) : Long.toString(Math.round(kg));
        return s.replace('.', ',') + " кг";
    }

    public static String cm(double cm) {
        if (cm >= 100) {
            return String.format(Locale.ROOT, "%.2f", cm / 100).replace('.', ',') + " м";
        }
        return Math.round(cm) + " см";
    }

    public static String pct(double frac) {
        long v = Math.round(frac * 100);
        return (v >= 0 ? "+" : "") + v + " %";
    }

    /** Время «мм:сс». */
    public static String clock(long seconds) {
        seconds = Math.max(0, seconds);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
