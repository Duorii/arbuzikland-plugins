package fun.arbuzikland.restart;

import org.bukkit.configuration.file.FileConfiguration;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

/** Настройки из config.yml, прочитанные один раз (при запуске и /рестарт перезагрузить). */
public record Settings(
        boolean enabled,
        Schedule schedule,
        List<Integer> warnings,
        String reason,
        int minUptimeMinutes,
        String method,
        String command,
        int kickDelayTicks) {

    public int maxWarningMinutes() {
        return warnings.isEmpty() ? 0 : warnings.getFirst();
    }

    public static Settings load(FileConfiguration c, Logger log) {
        ZoneId zone;
        String zoneId = c.getString("schedule.timezone", "Europe/Warsaw");
        try {
            zone = ZoneId.of(zoneId);
        } catch (DateTimeException e) {
            log.warning("Неизвестный часовой пояс schedule.timezone: " + zoneId + " — беру Europe/Warsaw");
            zone = ZoneId.of("Europe/Warsaw");
        }
        List<String> bad = new ArrayList<>();
        Schedule schedule = new Schedule(zone, Schedule.parseTimes(c.getStringList("schedule.times"), bad));
        if (!bad.isEmpty()) {
            log.warning("Не понял время в schedule.times (нужно ЧЧ:ММ): " + bad);
        }
        List<Integer> warnings = new ArrayList<>();
        for (int m : c.getIntegerList("schedule.warn-minutes")) {
            if (m > 0 && !warnings.contains(m)) {
                warnings.add(m);
            }
        }
        warnings.sort(Comparator.reverseOrder());
        String method = c.getString("restart.method", "stop").toLowerCase();
        if (!List.of("stop", "restart", "command").contains(method)) {
            log.warning("restart.method может быть stop, restart или command — беру stop");
            method = "stop";
        }
        return new Settings(
                c.getBoolean("schedule.enabled", true),
                schedule,
                List.copyOf(warnings),
                c.getString("schedule.reason", "Плановая перезагрузка"),
                Math.max(0, c.getInt("schedule.min-uptime-minutes", 15)),
                method,
                c.getString("restart.command", "stop"),
                Math.max(0, c.getInt("restart.kick-delay-seconds", 3)) * 20);
    }
}
