package fun.arbuzikland.moderation;

import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.config.StaffRole;
import fun.arbuzikland.moderation.service.CheckService;
import fun.arbuzikland.moderation.util.Durations;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParsingTest {

    private static final long H = 3_600_000L;
    private static final long D = 24 * H;

    @Test
    void durations() {
        assertEquals(30 * 60_000L, Durations.parse("30m"));
        assertEquals(H, Durations.parse("1ч"));
        assertEquals(7 * D, Durations.parse("7d"));
        assertEquals(14 * D, Durations.parse("2w"));
        assertEquals(D + 12 * H, Durations.parse("1d12h"));
        assertEquals(Durations.PERMANENT, Durations.parse("навсегда"));
        assertEquals(Durations.PERMANENT, Durations.parse("perm"));
        assertNull(Durations.parse("abc"));
        assertNull(Durations.parse("7x"));
        assertNull(Durations.parse("0d"));
        assertEquals("30d", Durations.code(30 * D));
        assertEquals("perm", Durations.code(Durations.PERMANENT));
        assertEquals("30m", Durations.code(30 * 60_000L));
        assertEquals("7 дней", Durations.human(7 * D));
        assertEquals("1 день", Durations.human(D));
        assertEquals("3 часа", Durations.human(3 * H));
    }

    @Test
    void ladder() {
        Rule r = new Rule("1.3", "Гриф", "", PunishType.BAN, List.of(3 * D, 7 * D, 30 * D), "grief");
        assertEquals(3 * D, r.suggested(0));
        assertEquals(7 * D, r.suggested(1));
        assertEquals(30 * D, r.suggested(5));
    }

    @Test
    void limits() {
        StaffRole helper = new StaffRole("helper", "Хелпер", "", 0, D, false);
        StaffRole moder = new StaffRole("moder", "Модер", "", 30 * D, 7 * D, false);
        StaffRole admin = new StaffRole("admin", "Админ", "", Durations.PERMANENT, Durations.PERMANENT, true);
        assertFalse(Settings.allowed(helper, PunishType.BAN, H));
        assertTrue(Settings.allowed(helper, PunishType.MUTE, D));
        assertFalse(Settings.allowed(helper, PunishType.MUTE, 3 * D));
        assertTrue(Settings.allowed(moder, PunishType.BAN, 30 * D));
        assertFalse(Settings.allowed(moder, PunishType.BAN, Durations.PERMANENT));
        assertTrue(Settings.allowed(admin, PunishType.BAN, Durations.PERMANENT));
        assertFalse(Settings.allowed(null, PunishType.MUTE, H));
    }

    @Test
    void anydeskCodes() {
        assertEquals("123456789", CheckService.normalizeCode("123 456 789"));
        assertEquals("1234567890", CheckService.normalizeCode(" 1 234 567 890 "));
        assertEquals("vasya@ad", CheckService.normalizeCode("Vasya@ad"));
        assertNull(CheckService.normalizeCode("12345"));
        assertNull(CheckService.normalizeCode("привет"));
        assertEquals("123 456 789", CheckService.spaced("123456789"));
        assertEquals("1 234 567 890", CheckService.spaced("1234567890"));
    }

    @Test
    void commandLabels() {
        assertEquals("msg", fun.arbuzikland.moderation.listener.GuardListenerAccess.label("/Minecraft:MSG ник привет"));
        assertEquals("r", fun.arbuzikland.moderation.listener.GuardListenerAccess.label("/r ок"));
    }
}
