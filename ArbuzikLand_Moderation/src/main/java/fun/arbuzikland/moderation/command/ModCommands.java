package fun.arbuzikland.moderation.command;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.gui.RulesMenu;
import fun.arbuzikland.moderation.model.CheckRecord;
import fun.arbuzikland.moderation.model.Punishment;
import fun.arbuzikland.moderation.service.CheckService;
import fun.arbuzikland.moderation.service.PunishService;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Все команды плагина. Права — в plugin.yml (arbuzik.mod.*), пределы сроков — роли в config.yml.
 */
public final class ModCommands implements CommandExecutor, TabCompleter {

    private final ArbuzikModeration plugin;

    public ModCommands(ArbuzikModeration plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender s, @NotNull Command cmd, @NotNull String label, @NotNull String[] a) {
        switch (cmd.getName()) {
            case "check" -> check(s, a);
            case "cs" -> checkSay(s, a);
            case "spec" -> spec(s, a);
            case "ban" -> punish(s, a, PunishType.BAN);
            case "mute" -> punish(s, a, PunishType.MUTE);
            case "kick" -> kick(s, a);
            case "unban" -> remove(s, a, PunishType.BAN);
            case "unmute" -> remove(s, a, PunishType.MUTE);
            case "history" -> history(s, a);
            case "moderation" -> admin(s, a);
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- /ban /mute

    private void punish(CommandSender s, String[] a, PunishType type) {
        String cmd = type == PunishType.BAN ? "ban" : "mute";
        if (a.length == 0) {
            plugin.send(s, "<#B8A6CC>/" + cmd + " <ник> — меню с пунктами правил; /" + cmd
                    + " <ник> <пункт> [срок] [заметка] — сразу; /" + cmd + " <ник> <срок> <причина> — без пункта.");
            return;
        }
        if (plugin.settings().role(s) == null) {
            plugin.send(s, "<#FF6B6B>Ты не в команде модерации.");
            return;
        }
        plugin.punish().resolve(a[0], target -> {
            if (a.length == 1) {
                if (s instanceof Player p) {
                    RulesMenu.open(plugin, p, target, type, null);
                } else {
                    plugin.send(s, "<#FF6B6B>Из консоли укажи пункт или срок: /" + cmd + " " + target.name() + " 1.1 30d");
                }
                return;
            }
            Rule rule = plugin.settings().rule(a[1]);
            if (rule != null) {
                if (rule.type() != type) {
                    plugin.send(s, "<#FF6B6B>Пункт " + rule.id() + " — это " + rule.type().word() + ", а не " + type.word() + ".");
                    return;
                }
                if (a.length == 2 && s instanceof Player p) {
                    RulesMenu.open(plugin, p, target, type, rule);
                    return;
                }
                Long term = a.length >= 3 ? Durations.parse(a[2]) : null;
                int noteFrom = 3;
                if (term == null) {
                    noteFrom = 2;
                }
                String note = a.length > noteFrom ? String.join(" ", Arrays.copyOfRange(a, noteFrom, a.length)) : null;
                if (term == null) {
                    // срок не указан — по лестнице правил с учётом истории
                    String finalNote = note;
                    plugin.storage().ruleCounts(target.id()).whenComplete((counts, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        int prev = counts == null ? 0 : counts.getOrDefault(rule.id(), 0);
                        give(s, target, type, rule, null, rule.suggested(prev), finalNote);
                    }));
                    return;
                }
                give(s, target, type, rule, null, term, note);
                return;
            }
            Long term = Durations.parse(a[1]);
            if (term == null) {
                plugin.send(s, "<#FF6B6B>Нет пункта «" + Text.escape(a[1]) + "». Пункты: " + Text.escape(ids(type)));
                return;
            }
            if (a.length < 3) {
                plugin.send(s, "<#FF6B6B>Без пункта правил нужна причина: /" + cmd + " " + target.name() + " " + a[1] + " <причина>");
                return;
            }
            give(s, target, type, null, String.join(" ", Arrays.copyOfRange(a, 2, a.length)), term, null);
        }, () -> plugin.send(s, "<#FF6B6B>Игрок «" + Text.escape(a[0]) + "» на сервер не заходил."));
    }

    private void give(CommandSender s, PunishService.Target target, PunishType type, Rule rule, String reason, long term, String note) {
        String err = plugin.punish().deny(s, target, type, term);
        if (err != null) {
            plugin.send(s, "<#FF6B6B>" + Text.escape(err));
            return;
        }
        plugin.punish().punish(s, target, type, rule, reason, term, note);
    }

    private String ids(PunishType type) {
        List<String> out = new ArrayList<>();
        for (Rule r : plugin.settings().rules(type)) {
            out.add(r.id());
        }
        return String.join(", ", out);
    }

    // ---------------------------------------------------------------- /kick

    private void kick(CommandSender s, String[] a) {
        if (a.length == 0) {
            plugin.send(s, "<#B8A6CC>/kick <ник> [причина]");
            return;
        }
        Player p = Bukkit.getPlayerExact(a[0]);
        if (p == null) {
            plugin.send(s, "<#FF6B6B>Игрока нет в сети.");
            return;
        }
        PunishService.Target t = new PunishService.Target(p.getUniqueId(), p.getName(), p);
        String err = plugin.punish().deny(s, t, PunishType.KICK, 0);
        if (err != null) {
            plugin.send(s, "<#FF6B6B>" + Text.escape(err));
            return;
        }
        String reason = a.length > 1 ? String.join(" ", Arrays.copyOfRange(a, 1, a.length)) : "Кик модератором";
        plugin.punish().punish(s, t, PunishType.KICK, null, reason, 0, null);
    }

    // ---------------------------------------------------------------- /unban /unmute

    private void remove(CommandSender s, String[] a, PunishType type) {
        if (a.length == 0) {
            plugin.send(s, "<#B8A6CC>/" + (type == PunishType.BAN ? "unban" : "unmute")
                    + " <ник> [причина] — «ошибка …» в причине не считает наказание в истории для лестницы сроков.");
            return;
        }
        plugin.punish().resolve(a[0], target -> {
            String why = a.length > 1 ? String.join(" ", Arrays.copyOfRange(a, 1, a.length)) : null;
            String err = plugin.punish().remove(s, target.id(), type, why);
            if (err != null) {
                plugin.send(s, "<#FF6B6B>" + Text.escape(err));
            }
        }, () -> plugin.send(s, "<#FF6B6B>Игрок «" + Text.escape(a[0]) + "» не найден."));
    }

    // ---------------------------------------------------------------- /history

    private void history(CommandSender s, String[] a) {
        if (a.length == 0) {
            plugin.send(s, "<#B8A6CC>/history <ник>");
            return;
        }
        plugin.punish().resolve(a[0], target -> plugin.storage().history(target.id(), 15).whenComplete((list, err) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (err != null) {
                        plugin.send(s, "<#FF6B6B>Ошибка базы: " + Text.escape(String.valueOf(err.getMessage())));
                        return;
                    }
                    plugin.send(s, "<#FFF1E2>История " + Text.escape(target.name()) + "</#FFF1E2> <#7C6C90>(" + list.size() + ", новые сверху)");
                    if (list.isEmpty()) {
                        s.sendMessage(Component.text("  Чистая история — ни одного наказания", Text.RIND));
                    }
                    long now = System.currentTimeMillis();
                    for (Punishment p : list) {
                        String state = p.type() == PunishType.KICK ? "" : p.removedAt() > 0 ? " · снято (" + p.removedBy() + ")"
                                : p.active(now) ? " · действует" : " · истекло";
                        String term = p.type() == PunishType.KICK ? "" : " " + Durations.human(p.duration());
                        Component line = Component.text("  #" + p.id() + " ", Text.DIM)
                                .append(Component.text(p.type().title() + term, p.type() == PunishType.BAN ? Text.BAD : Text.LAMP))
                                .append(Component.text(" · " + p.reason(), Text.CREAM))
                                .append(Component.text(" · " + Text.date(p.createdAt()) + " · " + p.staffName() + state, Text.MUTED));
                        StringBuilder hover = new StringBuilder("Выдал: " + p.staffName());
                        if (p.note() != null) {
                            hover.append("\nЗаметка: ").append(p.note());
                        }
                        if (p.removedAt() > 0) {
                            hover.append("\nСнял: ").append(p.removedBy()).append(" — ").append(p.removedReason());
                        }
                        s.sendMessage(line.hoverEvent(HoverEvent.showText(Component.text(hover.toString(), Text.MUTED))));
                    }
                })), () -> plugin.send(s, "<#FF6B6B>Игрок «" + Text.escape(a[0]) + "» не найден."));
    }

    // ---------------------------------------------------------------- /check

    private void check(CommandSender s, String[] a) {
        if (a.length == 0) {
            plugin.send(s, "<#B8A6CC>/check <ник> — вызвать на проверку; /check clean|stop|time|pause|take <ник>; /check list; /check log <ник>");
            return;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> {
                if (plugin.checks().all().isEmpty()) {
                    plugin.send(s, "<#B8A6CC>Сейчас никого не проверяют.");
                }
                long now = System.currentTimeMillis();
                for (CheckService.Check c : plugin.checks().all()) {
                    s.sendMessage(Component.text("  #" + c.id + " " + c.targetName, Text.CREAM)
                            .append(Component.text(" · ведёт " + c.staffName + " · " + (c.paused() ? "пауза" : "осталось "
                                    + CheckService.clock(c.left(now))) + (c.code != null ? " · код " + CheckService.spaced(c.code) : ""), Text.MUTED))
                            .clickEvent(ClickEvent.runCommand("/check take " + c.targetName))
                            .hoverEvent(HoverEvent.showText(Component.text("Взять проверку себе", Text.MUTED))));
                }
                return;
            }
            case "log" -> {
                checkLog(s, a);
                return;
            }
            case "clean", "stop", "time", "pause", "take" -> {
                if (a.length < 2) {
                    plugin.send(s, "<#FF6B6B>Укажи ник: /check " + sub + " <ник>");
                    return;
                }
                Player t = Bukkit.getPlayerExact(a[1]);
                CheckService.Check c = t == null ? null : plugin.checks().get(t.getUniqueId());
                if (c == null) {
                    plugin.send(s, "<#FF6B6B>" + Text.escape(a[1]) + " сейчас не на проверке.");
                    return;
                }
                switch (sub) {
                    case "clean" -> {
                        plugin.checks().clean(s, c);
                        plugin.send(s, "<#5FD08A>" + Text.escape(c.targetName) + " отпущен: читов нет.");
                    }
                    case "stop" -> plugin.checks().cancel(s, c, a.length > 2 ? String.join(" ", Arrays.copyOfRange(a, 2, a.length)) : null);
                    case "time" -> {
                        int min = 5;
                        if (a.length > 2) {
                            try {
                                min = Math.max(1, Math.min(60, Integer.parseInt(a[2].replace("+", ""))));
                            } catch (NumberFormatException e) {
                                plugin.send(s, "<#FF6B6B>Сколько минут? /check time " + c.targetName + " 5");
                                return;
                            }
                        }
                        plugin.checks().addTime(s, c, min);
                        plugin.send(s, "<#5FD08A>+" + min + " мин. для " + Text.escape(c.targetName));
                    }
                    case "pause" -> {
                        plugin.checks().togglePause(s, c);
                        plugin.send(s, "<#B8A6CC>Таймер " + (c.paused() ? "на паузе" : "снова идёт") + ".");
                    }
                    case "take" -> {
                        if (s instanceof Player p) {
                            plugin.checks().takeOver(p, c);
                        }
                    }
                    default -> { }
                }
                return;
            }
            default -> { }
        }
        if (!(s instanceof Player) && !s.hasPermission("arbuzik.mod.check")) {
            return;
        }
        Player target = Bukkit.getPlayerExact(a[0]);
        if (target == null) {
            plugin.send(s, "<#FF6B6B>Игрока нет в сети — проверять можно только онлайн.");
            return;
        }
        String err = plugin.checks().start(s, target);
        if (err != null) {
            plugin.send(s, "<#FF6B6B>" + Text.escape(err));
        }
    }

    private void checkLog(CommandSender s, String[] a) {
        if (a.length >= 2 && a[1].startsWith("#")) {
            long id;
            try {
                id = Long.parseLong(a[1].substring(1));
            } catch (NumberFormatException e) {
                plugin.send(s, "<#FF6B6B>Номер проверки: /check log #12");
                return;
            }
            plugin.storage().checkLog(id).whenComplete((lines, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                plugin.send(s, "<#FFF1E2>Проверка #" + id + "</#FFF1E2>");
                if (lines == null || lines.isEmpty()) {
                    s.sendMessage(Component.text("  Записей нет.", Text.MUTED));
                    return;
                }
                for (String l : lines) {
                    String[] p = l.split("\t", 3);
                    s.sendMessage(Component.text("  " + Text.date(Long.parseLong(p[0])).substring(11) + " ", Text.DIM)
                            .append(Component.text(p[1] + ": ", Text.LAMP))
                            .append(Component.text(p[2], Text.CREAM)));
                }
            }));
            return;
        }
        Runnable all = () -> plugin.storage().checks(null, 10).whenComplete((list, err) -> Bukkit.getScheduler().runTask(plugin, () -> printChecks(s, list)));
        if (a.length < 2) {
            all.run();
            return;
        }
        plugin.punish().resolve(a[1], t -> plugin.storage().checks(t.id(), 10).whenComplete((list, err) ->
                Bukkit.getScheduler().runTask(plugin, () -> printChecks(s, list))), () -> printChecks(s, List.of()));
    }

    private void printChecks(CommandSender s, List<CheckRecord> list) {
        plugin.send(s, "<#FFF1E2>Проверки</#FFF1E2> <#7C6C90>(нажми на строку — подробности)");
        if (list == null || list.isEmpty()) {
            s.sendMessage(Component.text("  Пусто.", Text.MUTED));
            return;
        }
        for (CheckRecord r : list) {
            s.sendMessage(Component.text("  #" + r.id() + " " + r.targetName(), Text.CREAM)
                    .append(Component.text(" · " + r.result().title() + " · " + r.staffName() + " · " + Text.date(r.startedAt())
                            + (r.code() != null ? " · AnyDesk " + CheckService.spaced(r.code()) : ""), Text.MUTED))
                    .clickEvent(ClickEvent.runCommand("/check log #" + r.id())));
        }
    }

    private void checkSay(CommandSender s, String[] a) {
        if (a.length < 2) {
            plugin.send(s, "<#B8A6CC>/cs <ник> <текст> — написать игроку на проверке");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        CheckService.Check c = t == null ? null : plugin.checks().get(t.getUniqueId());
        if (c == null) {
            plugin.send(s, "<#FF6B6B>" + Text.escape(a[0]) + " не на проверке.");
            return;
        }
        plugin.checks().fromStaff(s, c, String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
    }

    // ---------------------------------------------------------------- /spec

    private void spec(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            plugin.send(s, "Только для игроков.");
            return;
        }
        if (a.length == 0) {
            if (plugin.spec().watching(p.getUniqueId())) {
                plugin.spec().stop(p);
            } else {
                plugin.send(p, "<#B8A6CC>/spec <ник> — следить в ванише; /spec — вернуться.");
            }
            return;
        }
        Player target = Bukkit.getPlayerExact(a[0]);
        if (target == null) {
            plugin.send(p, "<#FF6B6B>Игрока нет в сети.");
            return;
        }
        String err = plugin.spec().start(p, target);
        if (err != null) {
            plugin.send(p, "<#FF6B6B>" + Text.escape(err));
        }
    }

    // ---------------------------------------------------------------- /moderation

    private void admin(CommandSender s, String[] a) {
        if (a.length > 0 && a[0].equalsIgnoreCase("buyout")) {
            // moderation buyout <ник> <ban|mute> [заказ] — разбан/размут, купленный на сайте (команда от Tebex)
            if (a.length < 3 || !(a[2].equalsIgnoreCase("ban") || a[2].equalsIgnoreCase("mute"))) {
                plugin.send(s, "<#B8A6CC>/moderation buyout <ник> <ban|mute> [заказ] — снять наказание, купленное на сайте");
                return;
            }
            String order = a.length > 3 && a[3].matches("[A-Za-z0-9_-]{1,64}") ? a[3] : null;
            plugin.buyouts().buy(s, a[1], a[2].equalsIgnoreCase("ban") ? PunishType.BAN : PunishType.MUTE, order);
            return;
        }
        if (a.length > 0 && a[0].equalsIgnoreCase("buyouts")) {
            String status = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "refund";
            plugin.storage().buyouts(status, 15).whenComplete((list, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (err != null || list.isEmpty()) {
                    plugin.send(s, err != null ? "<#FF6B6B>База недоступна." : "<#5FD08A>Выкупов со статусом " + status + " нет.");
                    return;
                }
                plugin.send(s, "<#FFC46B>Выкупы (" + status + "), сезон сейчас " + plugin.buyouts().season() + ":");
                for (var b : list) {
                    s.sendMessage(Text.mm("<#7C6C90> • <#FFF1E2>" + Text.escape(Text.date(b.at())) + " · "
                            + Text.escape(b.order() == null ? "без заказа" : b.order()) + " · " + Text.escape(b.targetName()) + " · "
                            + b.type().toLowerCase(Locale.ROOT) + (b.punishmentId() > 0 ? " #" + b.punishmentId() : "")
                            + "</#FFF1E2> <#B8A6CC>— " + Text.escape(b.note() == null ? "" : b.note())));
                }
            }));
            return;
        }
        if (a.length > 0 && a[0].equalsIgnoreCase("reload")) {
            plugin.reloadSettings();
            plugin.send(s, "<#5FD08A>Настройки перечитаны: " + plugin.settings().rules().size() + " пунктов правил, "
                    + plugin.settings().roles().size() + " роли.");
            return;
        }
        plugin.send(s, "<#FFF1E2>ArbuzikLand_Moderation " + plugin.getPluginMeta().getVersion() + "</#FFF1E2> <#B8A6CC>· банов: "
                + plugin.punish().activeBans() + " · мутов: " + plugin.punish().activeMutes() + " · проверок: "
                + plugin.checks().all().size() + " · /moderation reload");
    }

    // ---------------------------------------------------------------- подсказки

    @Override
    public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command cmd, @NotNull String label, @NotNull String[] a) {
        List<String> out = new ArrayList<>();
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        switch (cmd.getName()) {
            case "ban", "mute" -> {
                PunishType type = cmd.getName().equals("ban") ? PunishType.BAN : PunishType.MUTE;
                if (a.length == 1) {
                    players(out);
                } else if (a.length == 2) {
                    for (Rule r : plugin.settings().rules(type)) {
                        out.add(r.id());
                    }
                    out.addAll(List.of("30m", "1h", "1d", "7d"));
                } else if (a.length == 3) {
                    Rule r = plugin.settings().rule(a[1]);
                    if (r != null) {
                        for (long t : r.terms()) {
                            out.add(Durations.code(t));
                        }
                    }
                }
            }
            case "check" -> {
                if (a.length == 1) {
                    out.addAll(List.of("list", "log", "clean", "stop", "time", "pause", "take"));
                    players(out);
                } else if (a.length == 2) {
                    if (List.of("clean", "stop", "time", "pause", "take").contains(a[0].toLowerCase(Locale.ROOT))) {
                        for (CheckService.Check c : plugin.checks().all()) {
                            out.add(c.targetName);
                        }
                    } else if (a[0].equalsIgnoreCase("log")) {
                        players(out);
                    }
                }
            }
            case "cs" -> {
                if (a.length == 1) {
                    for (CheckService.Check c : plugin.checks().all()) {
                        out.add(c.targetName);
                    }
                }
            }
            case "spec", "kick", "unban", "unmute", "history" -> {
                if (a.length == 1) {
                    players(out);
                }
            }
            case "moderation" -> {
                if (a.length == 1) {
                    out.addAll(List.of("reload", "buyout", "buyouts"));
                } else if (a.length == 2 && a[0].equalsIgnoreCase("buyout")) {
                    players(out);
                } else if (a.length == 3 && a[0].equalsIgnoreCase("buyout")) {
                    out.addAll(List.of("ban", "mute"));
                }
            }
            default -> { }
        }
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private static void players(List<String> out) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            out.add(p.getName());
        }
    }
}
