package fun.arbuzikland.restart;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Предстоящая перезагрузка: когда, почему и задана ли вручную (/рестарт через). */
public record Countdown(Instant at, String reason, boolean manual, ZoneId zone) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    /** Сколько целых секунд осталось (с округлением вверх, чтобы "1 минута" не превращалась в "59 секунд"). */
    public long secondsLeft(long nowMillis) {
        long ms = at.toEpochMilli() - nowMillis;
        return ms <= 0 ? 0 : (ms + 999) / 1000;
    }

    /** Время перезагрузки по часам сервера, например "12:00". */
    public String localTime() {
        return HH_MM.format(at.atZone(zone));
    }
}
