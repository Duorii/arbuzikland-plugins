package fun.arbuzikland.restart;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScheduleTest {

    private static final ZoneId WAW = ZoneId.of("Europe/Warsaw");
    private final Schedule twiceADay = new Schedule(WAW, List.of(LocalTime.NOON, LocalTime.MIDNIGHT));

    private static Instant waw(int y, int mo, int d, int h, int mi) {
        return ZonedDateTime.of(y, mo, d, h, mi, 0, 0, WAW).toInstant();
    }

    @Test
    void morningGoesToNoon() {
        assertEquals(waw(2026, 12, 11, 12, 0), twiceADay.next(waw(2026, 12, 11, 3, 27)));
    }

    @Test
    void afternoonGoesToMidnight() {
        assertEquals(waw(2026, 12, 12, 0, 0), twiceADay.next(waw(2026, 12, 11, 12, 0)));
        assertEquals(waw(2026, 12, 12, 0, 0), twiceADay.next(waw(2026, 12, 11, 23, 59)));
    }

    @Test
    void summerTimeIsRespected() {
        // в июле Варшава — UTC+2, полдень = 10:00 UTC
        assertEquals(Instant.parse("2026-07-01T10:00:00Z"), twiceADay.next(Instant.parse("2026-07-01T05:00:00Z")));
    }

    @Test
    void emptyScheduleHasNoNext() {
        assertNull(new Schedule(WAW, List.of()).next(Instant.now()));
    }

    @Test
    void parsesShortTimes() {
        List<String> bad = new ArrayList<>();
        assertEquals(List.of(LocalTime.of(6, 30), LocalTime.NOON), Schedule.parseTimes(List.of("6:30", "12:00", "25:99"), bad));
        assertEquals(List.of("25:99"), bad);
    }

    @Test
    void humanLeft() {
        assertEquals("через 30 минут", Schedule.left(1800));
        assertEquals("через 30 минут", Schedule.left(1799));
        assertEquals("через 5 минут", Schedule.left(300));
        assertEquals("через 2 минуты", Schedule.left(120));
        assertEquals("через 1 минуту", Schedule.left(60));
        assertEquals("через 1 минуту 30 секунд", Schedule.left(90));
        assertEquals("через 21 секунду", Schedule.left(21));
        assertEquals("через 3 секунды", Schedule.left(3));
    }

    @Test
    void countdownRoundsUp() {
        Countdown c = new Countdown(Instant.ofEpochMilli(60_000), "x", false, WAW);
        assertEquals(60, c.secondsLeft(1));
        assertEquals(1, c.secondsLeft(59_999));
        assertEquals(0, c.secondsLeft(60_000));
    }
}
