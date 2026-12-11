package fun.arbuzikland.restart;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * /рестарт — когда следующая перезагрузка.
 * /рестарт через &lt;минуты&gt; [причина] — запустить отсчёт вручную.
 * /рестарт отмена — отменить ближайшую перезагрузку.
 * /рестарт тест [минуты] — показать себе, как выглядит уведомление.
 * /рестарт перезагрузить — перечитать config.yml.
 */
public final class RestartCommand implements TabExecutor, TabCompleter {

    private static final String ADMIN = "arbuzik.restart.admin";
    private final ArbuzikRestart plugin;

    public RestartCommand(ArbuzikRestart plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.isEmpty() || sub.equals("статус") || sub.equals("status")) {
            status(s);
            return true;
        }
        if (!s.hasPermission(ADMIN)) {
            send(s, "no-permission", TagResolver.empty());
            return true;
        }
        switch (sub) {
            case "через", "in" -> {
                if (args.length < 2) {
                    send(s, "usage", TagResolver.empty());
                    return true;
                }
                double minutes;
                try {
                    minutes = Double.parseDouble(args[1].replace(',', '.'));
                } catch (NumberFormatException e) {
                    send(s, "usage", TagResolver.empty());
                    return true;
                }
                if (minutes <= 0 || minutes > 24 * 60) {
                    send(s, "usage", TagResolver.empty());
                    return true;
                }
                String reason = args.length > 2 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : null;
                Countdown c = plugin.schedule(Duration.ofSeconds(Math.round(minutes * 60)), reason);
                send(s, "scheduled", tags(c));
            }
            case "отмена", "cancel" -> {
                Countdown c = plugin.cancel();
                send(s, c == null ? "nothing-to-cancel" : "cancel-done", c == null ? TagResolver.empty() : tags(c));
            }
            case "тест", "test" -> {
                if (!(s instanceof Player p)) {
                    send(s, "players-only", TagResolver.empty());
                    return true;
                }
                double minutes = 5;
                if (args.length > 1) {
                    try {
                        minutes = Double.parseDouble(args[1].replace(',', '.'));
                    } catch (NumberFormatException ignored) {
                        // оставим 5 минут
                    }
                }
                Countdown fake = new Countdown(Instant.now().plusSeconds(Math.max(1, Math.round(minutes * 60))),
                        plugin.settings().reason(), true, plugin.settings().schedule().zone());
                plugin.notifier().preview(p, fake);
                send(s, plugin.notifier().hasMod(p) ? "test-mod" : "test-vanilla", tags(fake));
            }
            case "перезагрузить", "reload" -> {
                plugin.reloadSettings();
                send(s, "reloaded", TagResolver.empty());
            }
            default -> send(s, "usage", TagResolver.empty());
        }
        return true;
    }

    private void status(CommandSender s) {
        Countdown c = plugin.current() != null ? plugin.current() : plugin.pick(Instant.now());
        if (c == null) {
            send(s, "status-off", TagResolver.empty());
            return;
        }
        send(s, "status", tags(c));
    }

    private TagResolver tags(Countdown c) {
        long left = c.secondsLeft(System.currentTimeMillis());
        return TagResolver.resolver(
                Placeholder.unparsed("time", c.localTime()),
                Placeholder.unparsed("left", human(left)),
                Placeholder.unparsed("reason", c.reason()));
    }

    /** "через 3 ч 12 мин" для статуса (точнее, чем в предупреждениях). */
    static String human(long seconds) {
        long m = (seconds + 59) / 60;
        if (m < 60) {
            return Schedule.left(seconds);
        }
        long h = m / 60;
        long r = m % 60;
        return "через " + h + " ч" + (r > 0 ? " " + r + " мин" : "");
    }

    private void send(CommandSender s, String key, TagResolver tags) {
        s.sendMessage(plugin.notifier().msg("prefix", TagResolver.empty())
                .append(plugin.notifier().msg(key, tags)));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> all = s.hasPermission(ADMIN)
                    ? List.of("статус", "через", "отмена", "тест", "перезагрузить")
                    : List.of("статус");
            String p = args[0].toLowerCase(Locale.ROOT);
            return all.stream().filter(x -> x.startsWith(p)).toList();
        }
        if (args.length == 2 && s.hasPermission(ADMIN)
                && (args[0].equalsIgnoreCase("через") || args[0].equalsIgnoreCase("тест"))) {
            return List.of("1", "5", "10", "30");
        }
        return List.of();
    }
}
