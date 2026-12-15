package fun.arbuzikland.moderation.service;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.api.CheckStateEvent;
import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.gui.CheckMenu;
import fun.arbuzikland.moderation.model.CheckResult;
import fun.arbuzikland.moderation.storage.ModStorage;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Проверка на читы. Игрок замораживается (ходить, бить, ломать, писать команды нельзя — крутить головой можно),
 * перед ним открывается окно: ввести код AnyDesk или признаться. Тикает таймер; вышло время или вышел
 * с сервера — бан по пункту «отказ от проверки». Всё, что происходит, пишется в check_log.
 */
public final class CheckService {

    /** AnyDesk-адрес: 9–10 цифр (часто с пробелами) или псевдоним вида name@ad. */
    private static final Pattern DIGITS = Pattern.compile("\\d{8,12}");
    private static final Pattern ALIAS = Pattern.compile("[a-z0-9._-]{2,40}@[a-z0-9._-]{1,20}");

    /** Идущая проверка. Меняется только в главном потоке (чат проверки читает её из потока чата — только поля volatile). */
    public static final class Check {
        public final long id;
        public final UUID target;
        public final String targetName;
        public volatile UUID staff;
        public volatile String staffName;
        public final long startedAt;
        public final Location frozenAt;
        /** когда кончится время; пока таймер на паузе — {@code pausedLeft} > 0 */
        long deadline;
        long pausedLeft;
        public volatile String code;
        /** последние сообщения модератора — их видно прямо в окне проверки */
        public final Deque<String> staffLines = new ArrayDeque<>();
        public volatile long lastChatAt;
        long menuClosedAt;
        long dialogUntil;
        final BossBar bar;

        Check(long id, Player target, Player staff, long now, long millis) {
            this.id = id;
            this.target = target.getUniqueId();
            this.targetName = target.getName();
            this.staff = staff == null ? null : staff.getUniqueId();
            this.staffName = staff == null ? "Консоль" : staff.getName();
            this.startedAt = now;
            this.frozenAt = target.getLocation().clone();
            this.deadline = now + millis;
            this.bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        }

        public boolean paused() {
            return pausedLeft > 0;
        }

        public long left(long now) {
            return paused() ? pausedLeft : Math.max(0, deadline - now);
        }
    }

    private final ArbuzikModeration plugin;
    private final ModStorage storage;
    private final Map<UUID, Check> checks = new ConcurrentHashMap<>();
    private final AtomicLong nextId;

    public CheckService(ArbuzikModeration plugin, ModStorage storage, long maxId) {
        this.plugin = plugin;
        this.storage = storage;
        this.nextId = new AtomicLong(maxId);
    }

    // ---------------------------------------------------------------- состояние

    public Check get(UUID target) {
        return checks.get(target);
    }

    public boolean frozen(UUID target) {
        return checks.containsKey(target);
    }

    public Collection<Check> all() {
        return checks.values();
    }

    /** Проверки, которые ведёт этот модератор. */
    public List<Check> byStaff(UUID staff) {
        List<Check> out = new ArrayList<>();
        for (Check c : checks.values()) {
            if (staff.equals(c.staff)) {
                out.add(c);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- начать

    /** @return текст ошибки или null. */
    public String start(CommandSender sender, Player target) {
        if (checks.containsKey(target.getUniqueId())) {
            return target.getName() + " уже на проверке.";
        }
        if (sender instanceof Player p && p.getUniqueId().equals(target.getUniqueId())) {
            return "Себя проверять не нужно 🙂";
        }
        if (plugin.punish().isStaff(target) && !(plugin.settings().role(sender) != null && plugin.settings().role(sender).removeOthers())) {
            return "Персонал проверяет только админ.";
        }
        long now = System.currentTimeMillis();
        Player staff = sender instanceof Player p ? p : null;
        Check c = new Check(nextId.incrementAndGet(), target, staff, now, plugin.settings().checkMillis());
        checks.put(target.getUniqueId(), c);
        storage.insertCheck(c.id, c.target, c.targetName, c.staff, c.staffName, now);
        log(c, c.staffName, "вызвал на проверку");

        target.closeInventory();
        target.setSprinting(false);
        target.setGliding(false);
        if (target.isInsideVehicle()) {
            target.leaveVehicle();
        }
        target.showTitle(Title.title(
                Component.text("Проверка на читы", Text.MELON, TextDecoration.BOLD),
                Component.text("Не выходи с сервера — сейчас откроется окно", Text.CREAM),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(4), Duration.ofMillis(600))));
        plugin.sound(target, Sound.BLOCK_BELL_USE, 0.8f);
        target.showBossBar(c.bar);
        updateBar(c, now);
        plugin.send(target, "<#FF6B6B>Тебя вызвал на проверку <#FFF1E2>" + Text.escape(c.staffName)
                + "</#FFF1E2>.</#FF6B6B> <#B8A6CC>У тебя " + plugin.settings().checkMinutes()
                + " мин., чтобы прислать код AnyDesk. Выйдешь с сервера — бан.");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player now2 = Bukkit.getPlayer(c.target);
            if (now2 != null && checks.get(c.target) == c) {
                new CheckMenu(plugin, now2, c).open();
            }
        }, 30L);

        if (staff != null) {
            staff.sendMessage(panel(c));
        }
        plugin.staffBroadcast("<#FFF1E2>" + Text.escape(c.staffName) + "</#FFF1E2> <#B8A6CC>вызвал на проверку</#B8A6CC> <#FFF1E2>"
                + Text.escape(c.targetName) + "</#FFF1E2> <#7C6C90>(#" + c.id + ")", staff);
        Bukkit.getPluginManager().callEvent(new CheckStateEvent(target, CheckResult.RUNNING));
        return null;
    }

    /** Кнопки для модератора в чате. */
    public Component panel(Check c) {
        String n = c.targetName;
        return Component.text()
                .append(Text.mm(plugin.settings().prefix() + "<#FFF1E2>Проверка #" + c.id + " · " + Text.escape(n) + "</#FFF1E2> "))
                .append(button("[Чисто]", Text.RIND, "/check clean " + n, "Отпустить: читов нет", false))
                .append(Component.space())
                .append(button("[Бан]", Text.BAD, "/ban " + n, "Открыть меню бана", false))
                .append(Component.space())
                .append(button("[+5 мин]", Text.LAMP, "/check time " + n + " 5", "Добавить игроку 5 минут", false))
                .append(Component.space())
                .append(button("[Написать]", Text.CREAM, "/cs " + n + " ", "Сообщение игроку на проверке", true))
                .append(Component.space())
                .append(button("[Следить]", Text.MUTED, "/spec " + n, "Смотреть в ванише", false))
                .append(Component.space())
                .append(button("[Отменить]", Text.DIM, "/check stop " + n, "Отменить проверку без итога", false))
                .build();
    }

    private static Component button(String label, net.kyori.adventure.text.format.TextColor color, String cmd, String hover, boolean suggest) {
        return Component.text(label, color)
                .clickEvent(suggest ? ClickEvent.suggestCommand(cmd) : ClickEvent.runCommand(cmd))
                .hoverEvent(HoverEvent.showText(Component.text(hover, Text.MUTED)));
    }

    // ---------------------------------------------------------------- действия игрока

    /** Игрок прислал код AnyDesk. @return текст ошибки или null. */
    public String submitCode(Player target, String raw) {
        Check c = checks.get(target.getUniqueId());
        if (c == null) {
            return "Проверка уже закончилась.";
        }
        String code = normalizeCode(raw);
        if (code == null) {
            return "Это не похоже на код AnyDesk: нужно 9–10 цифр (как в окне AnyDesk «Это рабочее место») или адрес вида имя@ad.";
        }
        c.code = code;
        long now = System.currentTimeMillis();
        if (plugin.settings().pauseAfterCode() && !c.paused()) {
            c.pausedLeft = Math.max(1, c.deadline - now);
        }
        log(c, c.targetName, "прислал код AnyDesk " + code);
        updateBar(c, now);
        plugin.send(target, "<#5FD08A>Код отправлен модератору.</#5FD08A> <#B8A6CC>Таймер на паузе. Когда AnyDesk спросит, "
                + "нажми «Принять». Не закрывай AnyDesk до конца проверки.");
        plugin.sound(target, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        Component msg = Text.mm(plugin.settings().prefix() + "<#FFF1E2>" + Text.escape(c.targetName)
                        + "</#FFF1E2> <#B8A6CC>прислал код AnyDesk:</#B8A6CC> ")
                .append(Component.text(spaced(code), Text.LAMP, TextDecoration.BOLD)
                        .clickEvent(ClickEvent.copyToClipboard(code))
                        .hoverEvent(HoverEvent.showText(Component.text("Нажми — скопировать", Text.MUTED))));
        Player staff = c.staff == null ? null : Bukkit.getPlayer(c.staff);
        if (staff != null) {
            staff.sendMessage(msg);
            staff.sendMessage(panel(c));
            plugin.sound(staff, Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f);
        }
        notifyOthers(msg, staff);
        Bukkit.getConsoleSender().sendMessage(msg);
        return null;
    }

    /** Признание: бан по пункту confess-rule на confess-term. */
    public void confess(Player target) {
        Check c = checks.get(target.getUniqueId());
        if (c == null) {
            return;
        }
        log(c, c.targetName, "признался");
        Rule rule = plugin.settings().rule(plugin.settings().confessRule());
        end(c, CheckResult.CONFESSED, null);
        CommandSender by = c.staff == null ? Bukkit.getConsoleSender() : orConsole(c.staff);
        plugin.punish().punish(by, new PunishService.Target(target.getUniqueId(), target.getName(), target), PunishType.BAN,
                rule, "Признание в читах", plugin.settings().confessTerm(), "Признался на проверке #" + c.id);
    }

    /** Сообщение от игрока на проверке модератору (из окна или из чата). */
    public void fromTarget(Player target, String text) {
        Check c = checks.get(target.getUniqueId());
        if (c == null) {
            return;
        }
        c.lastChatAt = System.currentTimeMillis();
        Component line = Text.mm("<#FF5A6E>[Проверка #" + c.id + "]</#FF5A6E> <#FFF1E2>" + Text.escape(c.targetName)
                + "</#FFF1E2><#7C6C90>:</#7C6C90> <#FFF1E2>" + Text.escape(text));
        line = line.clickEvent(ClickEvent.suggestCommand("/cs " + c.targetName + " "))
                .hoverEvent(HoverEvent.showText(Component.text("Ответить", Text.MUTED)));
        target.sendMessage(line);
        Player staff = c.staff == null ? null : Bukkit.getPlayer(c.staff);
        if (staff != null) {
            staff.sendMessage(line);
            plugin.sound(staff, Sound.BLOCK_NOTE_BLOCK_HAT, 1.4f);
        }
        notifyOthers(line, staff);
        log(c, c.targetName, "написал: " + text);
    }

    /** Сообщение модератора игроку на проверке (/cs). */
    public void fromStaff(CommandSender staff, Check c, String text) {
        String name = staff instanceof Player p ? p.getName() : "Консоль";
        Component line = Text.mm("<#FF5A6E>[Проверка #" + c.id + "]</#FF5A6E> <#FFC46B>" + Text.escape(name)
                + "</#FFC46B><#7C6C90> → " + Text.escape(c.targetName) + ":</#7C6C90> <#FFF1E2>" + Text.escape(text));
        synchronized (c.staffLines) {
            c.staffLines.addLast(text);
            while (c.staffLines.size() > 5) {
                c.staffLines.removeFirst();
            }
        }
        Player target = Bukkit.getPlayer(c.target);
        if (target != null) {
            target.sendMessage(line);
            target.sendActionBar(Component.text(name + ": ", Text.LAMP).append(Component.text(text, Text.CREAM)));
            plugin.sound(target, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.2f);
            if (target.getOpenInventory().getTopInventory().getHolder() instanceof CheckMenu m) {
                m.refresh();
            }
        }
        staff.sendMessage(line);
        notifyOthers(line, staff instanceof Player p ? p : null);
        log(c, name, "написал: " + text);
    }

    // ---------------------------------------------------------------- действия модератора

    public void clean(CommandSender staff, Check c) {
        log(c, name(staff), "отпустил: чисто");
        Player target = Bukkit.getPlayer(c.target);
        end(c, CheckResult.CLEAN, staff);
        if (target != null) {
            target.showTitle(Title.title(Component.text("Проверка пройдена", Text.RIND, TextDecoration.BOLD),
                    Component.text("Спасибо за терпение — хорошей игры! 🍉", Text.CREAM)));
            plugin.sound(target, Sound.ENTITY_PLAYER_LEVELUP, 1.2f);
        }
    }

    public void cancel(CommandSender staff, Check c, String why) {
        log(c, name(staff), "отменил проверку" + (why == null ? "" : ": " + why));
        Player target = Bukkit.getPlayer(c.target);
        end(c, CheckResult.CANCELLED, staff);
        if (target != null) {
            plugin.send(target, "<#5FD08A>Проверку отменили — можешь играть дальше.");
        }
    }

    public void addTime(CommandSender staff, Check c, int minutes) {
        long add = minutes * 60_000L;
        long now = System.currentTimeMillis();
        if (c.paused()) {
            c.pausedLeft += add;
        } else {
            c.deadline = Math.max(c.deadline, now) + add;
        }
        log(c, name(staff), "добавил " + minutes + " мин.");
        updateBar(c, now);
        Player target = Bukkit.getPlayer(c.target);
        if (target != null) {
            plugin.send(target, "<#B8A6CC>Модератор добавил тебе <#FFF1E2>" + minutes + " мин.</#FFF1E2>");
        }
    }

    /** Пауза/продолжение таймера (например, пока модератор подключается). */
    public void togglePause(CommandSender staff, Check c) {
        long now = System.currentTimeMillis();
        if (c.paused()) {
            c.deadline = now + c.pausedLeft;
            c.pausedLeft = 0;
            log(c, name(staff), "запустил таймер");
        } else {
            c.pausedLeft = Math.max(1, c.deadline - now);
            log(c, name(staff), "поставил таймер на паузу");
        }
        updateBar(c, now);
    }

    /** Модератор взял проверку себе (например, первый вышел). */
    public void takeOver(Player staff, Check c) {
        c.staff = staff.getUniqueId();
        c.staffName = staff.getName();
        log(c, staff.getName(), "взял проверку себе");
        staff.sendMessage(panel(c));
    }

    // ---------------------------------------------------------------- завершение

    /** Закончить проверку: разморозить, убрать полосу и окно, записать итог. */
    public void end(Check c, CheckResult result, CommandSender by) {
        if (!checks.remove(c.target, c)) {
            return;
        }
        long now = System.currentTimeMillis();
        storage.finishCheck(c.id, now, c.code, result);
        log(c, by == null ? "система" : name(by), "итог: " + result.title());
        Player target = Bukkit.getPlayer(c.target);
        if (target != null) {
            target.hideBossBar(c.bar);
            if (target.getOpenInventory().getTopInventory().getHolder() instanceof CheckMenu) {
                target.closeInventory();
            }
            target.closeDialog();
            target.clearTitle();
            Bukkit.getPluginManager().callEvent(new CheckStateEvent(target, result));
        }
        plugin.staffBroadcast("<#B8A6CC>Проверка #" + c.id + " <#FFF1E2>" + Text.escape(c.targetName)
                + "</#FFF1E2> закончена: <#FFC46B>" + result.title(), null);
    }

    /** Бан игрока на проверке (через /ban или меню) закрывает проверку итогом «забанен». */
    public void onBanned(UUID target) {
        Check c = checks.get(target);
        if (c != null) {
            end(c, CheckResult.BANNED, null);
        }
    }

    /** Игрок вышел во время проверки. */
    public void onQuit(Player p) {
        Check c = checks.get(p.getUniqueId());
        if (c != null) {
            log(c, c.targetName, "вышел с сервера");
            end(c, CheckResult.LEFT, null);
            if (plugin.settings().banOnQuit()) {
                refuseBan(c, p.getUniqueId(), p.getName(), "Вышел с сервера во время проверки #" + c.id);
            }
        }
        // модератор вышел — его проверки отдаём другим или отменяем
        for (Check mine : byStaff(p.getUniqueId())) {
            Player other = anyOtherStaff(p);
            if (other != null) {
                takeOver(other, mine);
                plugin.send(other, "<#FFC46B>" + Text.escape(p.getName()) + " вышел — проверка #" + mine.id + " теперь твоя.");
            } else {
                cancel(Bukkit.getConsoleSender(), mine, "модератор вышел, больше никого нет");
            }
        }
    }

    private Player anyOtherStaff(Player except) {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (!pl.equals(except) && pl.hasPermission("arbuzik.mod.check") && !checks.containsKey(pl.getUniqueId())) {
                return pl;
            }
        }
        return null;
    }

    private void refuseBan(Check c, UUID id, String name, String note) {
        Rule rule = plugin.settings().rule(plugin.settings().refuseRule());
        if (rule == null) {
            plugin.getLogger().warning("check.refuse-rule «" + plugin.settings().refuseRule() + "» нет в rules — бан не выдан");
            return;
        }
        CommandSender by = c.staff == null ? Bukkit.getConsoleSender() : orConsole(c.staff);
        PunishService.Target t = new PunishService.Target(id, name, null);
        storage.ruleCounts(id).whenComplete((counts, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            int prev = counts == null ? 0 : counts.getOrDefault(rule.id(), 0);
            plugin.punish().punish(by, new PunishService.Target(t.id(), t.name(), Bukkit.getPlayer(id)), PunishType.BAN,
                    rule, null, rule.suggested(prev), note);
        }));
    }

    // ---------------------------------------------------------------- раз в секунду

    public void tick() {
        long now = System.currentTimeMillis();
        for (Check c : List.copyOf(checks.values())) {
            Player target = Bukkit.getPlayer(c.target);
            if (target == null) {
                continue;
            }
            if (!c.paused() && now >= c.deadline) {
                log(c, "система", "время вышло");
                end(c, CheckResult.TIMEOUT, null);
                refuseBan(c, c.target, c.targetName, "Время на проверку #" + c.id + " вышло");
                continue;
            }
            updateBar(c, now);
            boolean menuOpen = target.getOpenInventory().getTopInventory().getHolder() instanceof CheckMenu;
            if (menuOpen) {
                c.menuClosedAt = 0;
                if (target.getOpenInventory().getTopInventory().getHolder() instanceof CheckMenu m) {
                    m.tick();
                }
                continue;
            }
            if (now < c.dialogUntil) {
                continue;
            }
            if (c.menuClosedAt == 0) {
                c.menuClosedAt = now;
                target.sendActionBar(Component.text("Окно проверки откроется снова через "
                        + plugin.settings().reopenSeconds() + " с. Можно написать модератору в чат.", Text.MUTED));
            }
            long quiet = plugin.settings().reopenSeconds() * 1000L;
            if (now - c.menuClosedAt >= quiet && now - c.lastChatAt >= quiet) {
                c.menuClosedAt = 0;
                new CheckMenu(plugin, target, c).open();
            }
        }
    }

    /** Окно ввода кода / подтверждения открыто — не открывать поверх него окно проверки. */
    public void dialogOpened(Check c) {
        c.dialogUntil = System.currentTimeMillis() + 120_000L;
    }

    public void dialogClosed(Check c) {
        c.dialogUntil = 0;
        c.menuClosedAt = 0;
    }

    private void updateBar(Check c, long now) {
        long left = c.left(now);
        long total = Math.max(1, plugin.settings().checkMillis());
        float progress = Math.max(0f, Math.min(1f, (float) left / total));
        String time = clock(left);
        Component title;
        if (c.paused()) {
            title = Component.text("Проверка · ", Text.CREAM)
                    .append(Component.text(c.code != null ? "код отправлен, ждём модератора" : "таймер на паузе", Text.RIND))
                    .append(Component.text(" · " + time, Text.MUTED));
            c.bar.color(BossBar.Color.GREEN);
        } else {
            title = Component.text("Проверка на читы · ", Text.CREAM)
                    .append(Component.text("осталось " + time, left < 60_000 ? Text.BAD : Text.LAMP))
                    .append(Component.text(" · не выходи с сервера", Text.MUTED));
            c.bar.color(left < 60_000 ? BossBar.Color.RED : BossBar.Color.YELLOW);
        }
        c.bar.name(title);
        c.bar.progress(progress);
    }

    // ---------------------------------------------------------------- вспомогательное

    public void log(Check c, String who, String event) {
        storage.logCheck(c.id, System.currentTimeMillis(), who, event);
    }

    private void notifyOthers(Component line, Player except) {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (!pl.equals(except) && pl.hasPermission("arbuzik.mod.check.spy") && !checks.containsKey(pl.getUniqueId())) {
                pl.sendMessage(line);
            }
        }
    }

    private static CommandSender orConsole(UUID staff) {
        Player p = Bukkit.getPlayer(staff);
        return p != null ? p : Bukkit.getConsoleSender();
    }

    private static String name(CommandSender s) {
        return s instanceof Player p ? p.getName() : "Консоль";
    }

    /** «6:05». */
    public static String clock(long millis) {
        long s = Math.max(0, millis) / 1000;
        return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    /** Код к виду, в котором его вставляют в AnyDesk: только цифры или псевдоним. null — не код. */
    public static String normalizeCode(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        String digits = s.replaceAll("[\\s\\-_.]", "");
        if (DIGITS.matcher(digits).matches()) {
            return digits;
        }
        if (ALIAS.matcher(s).matches()) {
            return s;
        }
        return null;
    }

    /** «123456789» → «123 456 789». */
    public static String spaced(String code) {
        if (!code.chars().allMatch(Character::isDigit)) {
            return code;
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < code.length(); i++) {
            if (i > 0 && (code.length() - i) % 3 == 0) {
                b.append(' ');
            }
            b.append(code.charAt(i));
        }
        return b.toString();
    }
}
