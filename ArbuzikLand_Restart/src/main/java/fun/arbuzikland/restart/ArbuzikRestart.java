package fun.arbuzikland.restart;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Автоперезагрузка Arbuzik Land: по расписанию (по умолчанию в 00:00 и 12:00 по Варшаве),
 * с предупреждениями за 30, 20, 10, 5, 3, 2 и 1 минуту. Игрокам с модом — арбузный тост
 * в правом верхнем углу, остальным — чат, боссбар и титр.
 *
 * Работает одним лёгким таймером раз в секунду в главном потоке: только сравнение времени, без I/O.
 */
public final class ArbuzikRestart extends JavaPlugin implements Listener {

    private Settings settings;
    private Notifier notifier;
    private BukkitTask timer;

    /** Ближайшая перезагрузка (null — расписание выключено и вручную ничего не задано). */
    private Countdown current;
    /** Ручной отсчёт (/рестарт через) важнее расписания. */
    private Countdown manual;
    /** Плановая перезагрузка, которую отменили командой: её пропускаем. */
    private Instant skipped;
    /** Какие предупреждения (в минутах) для текущего отсчёта уже прозвучали. */
    private final Set<Integer> fired = new HashSet<>();
    private final long startedAt = System.currentTimeMillis();
    private boolean restarting;
    /** Длина текущего отсчёта в секундах (для полоски боссбара): 30 минут по расписанию или сколько задали вручную. */
    private long window = 1800;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.load(getConfig(), getLogger());
        notifier = new Notifier(this);
        Bukkit.getPluginManager().registerEvents(notifier, this);
        Bukkit.getPluginManager().registerEvents(this, this);

        RestartCommand cmd = new RestartCommand(this);
        PluginCommand pc = Objects.requireNonNull(getCommand("restartplan"), "restartplan");
        pc.setExecutor(cmd);
        pc.setTabCompleter(cmd);

        timer = Bukkit.getScheduler().runTaskTimer(this, this::tick, 20L, 20L);
        Countdown c = pick(Instant.now());
        if (c != null) {
            getLogger().info("Следующая перезагрузка: " + c.localTime() + " (" + settings.schedule().zone() + "), "
                    + RestartCommand.human(c.secondsLeft(System.currentTimeMillis())));
        }
    }

    @Override
    public void onDisable() {
        if (timer != null) {
            timer.cancel();
        }
        if (notifier != null) {
            notifier.shutdown();
        }
    }

    public Settings settings() {
        return settings;
    }

    public Notifier notifier() {
        return notifier;
    }

    public long window() {
        return window;
    }

    public Countdown current() {
        return current;
    }

    public void reloadSettings() {
        reloadConfig();
        settings = Settings.load(getConfig(), getLogger());
        current = null; // пересчитаем на следующем тике
    }

    // ================================================================= отсчёт

    /** Что сейчас ближайшее: ручной отсчёт или следующее время из расписания. */
    Countdown pick(Instant now) {
        if (manual != null) {
            return manual;
        }
        if (!settings.enabled()) {
            return null;
        }
        Instant at = settings.schedule().next(now);
        // не перезагружаемся почти сразу после запуска (сервер включили в 11:55 — до 12:00 рано)
        Instant earliest = Instant.ofEpochMilli(startedAt).plus(Duration.ofMinutes(settings.minUptimeMinutes()));
        for (int guard = 0; at != null && guard < 8 && (at.equals(skipped) || at.isBefore(earliest)); guard++) {
            at = settings.schedule().next(at);
        }
        return at == null ? null : new Countdown(at, settings.reason(), false, settings.schedule().zone());
    }

    private void tick() {
        if (restarting) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        // время текущего отсчёта пришло: перезагружаемся (pick() уже смотрел бы на следующее время расписания)
        if (current != null && current.secondsLeft(nowMs) <= 0) {
            notifier.second(Bukkit.getOnlinePlayers(), current);
            restartNow(current);
            return;
        }
        Countdown next = pick(Instant.ofEpochMilli(nowMs));
        if (next == null) {
            if (current != null) {
                notifier.hideBar();
            }
            current = null;
            return;
        }
        long left = next.secondsLeft(nowMs);
        if (current == null || !current.at().equals(next.at())) {
            current = next;
            fired.clear();
            window = Math.max(60, Math.min(left, settings.maxWarningMinutes() * 60L));
            // предупреждения, время которых уже прошло, не повторяем — объявляем то, что есть сейчас
            boolean announce = false;
            for (int w : settings.warnings()) {
                if (left <= w * 60L) {
                    fired.add(w);
                    announce = true;
                }
            }
            if (announce || next.manual()) {
                notifier.warn(Bukkit.getOnlinePlayers(), next, true);
            }
        } else {
            for (int w : settings.warnings()) {
                if (!fired.contains(w) && left <= w * 60L) {
                    // если пропустили несколько сразу (лаг) — одно объявление
                    for (int x : settings.warnings()) {
                        if (x >= w) {
                            fired.add(x);
                        }
                    }
                    notifier.warn(Bukkit.getOnlinePlayers(), next, true);
                    break;
                }
            }
        }
        notifier.second(Bukkit.getOnlinePlayers(), next);
    }

    /** /рестарт через N: ручной отсчёт. */
    public Countdown schedule(Duration in, String reason) {
        manual = new Countdown(Instant.now().plus(in), reason == null || reason.isBlank() ? settings.reason() : reason,
                true, settings.schedule().zone());
        current = null;
        tick();
        return manual;
    }

    /** /рестарт отмена: снять ручной отсчёт или пропустить ближайшую плановую перезагрузку. */
    public Countdown cancel() {
        Countdown c = current != null ? current : pick(Instant.now());
        if (c == null) {
            return null;
        }
        if (c.manual()) {
            manual = null;
        } else {
            skipped = c.at();
        }
        // объявляем отмену только если о перезагрузке уже предупреждали
        if (!fired.isEmpty()) {
            notifier.cancelled(Bukkit.getOnlinePlayers(), c);
        } else {
            notifier.hideBar();
        }
        current = null;
        fired.clear();
        return c;
    }

    private void restartNow(Countdown c) {
        restarting = true;
        getLogger().info("Перезагрузка: " + c.reason());
        notifier.now(Bukkit.getOnlinePlayers(), c);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            var kick = notifier.msg("kick", net.kyori.adventure.text.minimessage.tag.resolver.TagResolver.empty());
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.kick(kick);
            }
            Bukkit.savePlayers();
            switch (settings.method()) {
                case "restart" -> Bukkit.restart();
                case "command" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), settings.command());
                default -> Bukkit.shutdown();
            }
        }, Math.max(1, settings.kickDelayTicks()));
    }

    // ================================================================= игроки

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Countdown c = current;
        if (c != null && !fired.isEmpty() && !restarting) {
            notifier.join(event.getPlayer(), c);
        }
    }

    /** Мод сообщил о себе: если идёт отсчёт — сразу показать тост. */
    void onModDetected(Player p) {
        Countdown c = current;
        if (c != null && !fired.isEmpty() && !restarting) {
            notifier.sendModState(p, c);
        }
    }
}
