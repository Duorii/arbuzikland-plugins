package fun.arbuzikland.restart;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Расписание плановых перезагрузок: время суток (например 00:00 и 12:00) в часовом поясе из конфига.
 * Без Bukkit API — чтобы проверять тестами.
 */
public final class Schedule {

    private final ZoneId zone;
    private final List<LocalTime> times;

    public Schedule(ZoneId zone, List<LocalTime> times) {
        this.zone = zone;
        this.times = List.copyOf(new TreeSet<>(times));
    }

    /** Разбирает строки вида "12:00"; неверные пропускает и возвращает в errors. */
    public static List<LocalTime> parseTimes(List<String> raw, List<String> errors) {
        List<LocalTime> out = new ArrayList<>();
        for (String s : raw) {
            try {
                out.add(LocalTime.parse(s.trim().length() == 4 ? "0" + s.trim() : s.trim()));
            } catch (DateTimeParseException e) {
                errors.add(s);
            }
        }
        return out;
    }

    public ZoneId zone() {
        return zone;
    }

    public List<LocalTime> times() {
        return times;
    }

    /** Ближайшая плановая перезагрузка строго после now, или null, если расписание пустое. */
    public Instant next(Instant now) {
        if (times.isEmpty()) {
            return null;
        }
        ZonedDateTime local = now.atZone(zone);
        LocalDate day = local.toLocalDate();
        for (int d = 0; d < 3; d++) {
            for (LocalTime t : times) {
                // atStartOfDay+время через ZonedDateTime.of корректно переживает переход на летнее время
                Instant at = ZonedDateTime.of(day.plusDays(d), t, zone).toInstant();
                if (at.isAfter(now)) {
                    return at;
                }
            }
        }
        return null;
    }

    /** "5 минут", "1 минуту", "2 минуты". */
    public static String minutes(long n) {
        return n + " " + plural(n, "минуту", "минуты", "минут");
    }

    /** "10 секунд", "1 секунду", "3 секунды". */
    public static String seconds(long n) {
        return n + " " + plural(n, "секунду", "секунды", "секунд");
    }

    public static String plural(long n, String one, String few, String many) {
        long abs = Math.abs(n);
        long mod100 = abs % 100;
        long mod10 = abs % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return many;
        }
        if (mod10 == 1) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return few;
        }
        return many;
    }

    /** Сколько осталось, по-человечески: "через 5 минут", "через 1 минуту 30 секунд", "через 12 секунд". */
    public static String left(long secondsLeft) {
        long s = Math.max(0, secondsLeft);
        if (s < 60) {
            return "через " + seconds(s);
        }
        long m = s / 60;
        long r = s % 60;
        // на круглых отметках (30, 20, 10...) секунды не нужны; в последние 3 минуты — показываем
        if (r == 0 || m >= 3) {
            return "через " + minutes(r >= 30 && m >= 3 ? m + 1 : m);
        }
        return "через " + minutes(m) + " " + seconds(r);
    }
}
