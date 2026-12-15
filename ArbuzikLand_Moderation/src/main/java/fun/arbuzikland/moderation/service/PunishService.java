package fun.arbuzikland.moderation.service;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.api.PlayerPunishedEvent;
import fun.arbuzikland.moderation.api.PunishmentRemovedEvent;
import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.config.StaffRole;
import fun.arbuzikland.moderation.model.Punishment;
import fun.arbuzikland.moderation.storage.ModStorage;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Баны, муты и кики. Действующие баны и муты держим в памяти (проверка при входе и в чате — без диска),
 * каждое изменение сразу уходит в базу.
 */
public final class PunishService {

    /** Кого наказываем: UUID, ник и сам игрок, если он онлайн. */
    public record Target(UUID id, String name, Player online) {}

    private final ArbuzikModeration plugin;
    private final ModStorage storage;
    private final Map<UUID, Punishment> bans = new ConcurrentHashMap<>();
    private final Map<UUID, Punishment> mutes = new ConcurrentHashMap<>();
    private final AtomicLong nextId;

    public PunishService(ArbuzikModeration plugin, ModStorage storage, ModStorage.Loaded loaded) {
        this.plugin = plugin;
        this.storage = storage;
        this.nextId = new AtomicLong(loaded.maxPunishmentId());
        for (Punishment p : loaded.active()) {
            (p.type() == PunishType.BAN ? bans : mutes).put(p.target(), p);
        }
    }

    // ---------------------------------------------------------------- поиск игрока

    /** Найти игрока по нику: онлайн, кэш сервера или наша база. Ответ — в главном потоке. */
    public void resolve(String name, Consumer<Target> found, Runnable notFound) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            found.accept(new Target(online.getUniqueId(), online.getName(), online));
            return;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null && cached.getName() != null) {
            found.accept(new Target(cached.getUniqueId(), cached.getName(), null));
            return;
        }
        storage.findByName(name).whenComplete((entry, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (entry == null) {
                notFound.run();
            } else {
                found.accept(new Target(entry.getKey(), entry.getValue(), Bukkit.getPlayer(entry.getKey())));
            }
        }));
    }

    // ---------------------------------------------------------------- проверки прав

    /**
     * Можно ли {@code sender} наказать {@code target} так. @return текст ошибки или null, если можно.
     */
    public String deny(CommandSender sender, Target target, PunishType type, long term) {
        StaffRole role = plugin.settings().role(sender);
        if (role == null) {
            return "Ты не в команде модерации.";
        }
        if (sender instanceof Player p && p.getUniqueId().equals(target.id())) {
            return "Себя наказывать не нужно — мы и так тебя любим 🍉";
        }
        boolean superior = role.removeOthers();
        if (target.online() != null && isStaff(target.online()) && !superior) {
            return "Персонал наказывает только админ.";
        }
        if (type == PunishType.KICK) {
            return null;
        }
        if (role.max(type) == 0) {
            return "Твоей роли (" + role.name() + ") нельзя выдавать " + type.word() + ".";
        }
        if (!Settings.allowed(role, type, term)) {
            return "Слишком долго для роли " + role.name() + ": можно до " + Durations.human(role.max(type)) + ".";
        }
        return null;
    }

    public boolean isStaff(Player p) {
        for (StaffRole r : plugin.settings().roles()) {
            if (p.hasPermission(r.permission())) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- выдать

    /**
     * Наказать (без проверки прав — её делает {@link #deny} до вызова).
     *
     * @param rule пункт правил или null (тогда причина — {@code reasonText})
     * @param term срок в мс или {@link Durations#PERMANENT}; для кика не важен
     */
    public Punishment punish(CommandSender sender, Target target, PunishType type, Rule rule, String reasonText,
                             long term, String note) {
        long now = System.currentTimeMillis();
        UUID staffId = sender instanceof Player p ? p.getUniqueId() : null;
        String staffName = sender instanceof Player p ? p.getName() : "Консоль";
        String reason = rule != null ? rule.label() : (reasonText == null || reasonText.isBlank() ? "Без причины" : reasonText);
        long expires = type == PunishType.KICK ? now : (term == Durations.PERMANENT ? Durations.PERMANENT : now + term);
        Punishment p = new Punishment(nextId.incrementAndGet(), type, target.id(), target.name(),
                rule == null ? null : rule.id(), reason, blankToNull(note), staffId, staffName, now, expires, 0, null, null);

        if (type != PunishType.KICK) {
            Map<UUID, Punishment> map = type == PunishType.BAN ? bans : mutes;
            Punishment old = map.put(target.id(), p);
            if (old != null) {
                storage.markRemoved(old.id(), now, staffName, "заменено наказанием #" + p.id());
            }
        }
        storage.insert(p);

        if (type == PunishType.BAN) {
            plugin.checks().onBanned(target.id());
        }
        Player online = target.online() != null ? target.online() : Bukkit.getPlayer(target.id());
        if (online != null && !online.isOnline()) {
            online = null;
        }
        if (online != null) {
            switch (type) {
                case BAN, KICK -> online.kick(screen(p));
                case MUTE -> {
                    online.sendMessage(muteNotice(p));
                    plugin.sound(online, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f);
                }
            }
        }
        announce(p);
        Bukkit.getPluginManager().callEvent(new PlayerPunishedEvent(p));
        plugin.getLogger().info(String.format("#%d %s %s (%s) на %s, выдал %s%s", p.id(), type.name(), p.targetName(),
                p.reason(), type == PunishType.KICK ? "-" : Durations.human(term), staffName,
                p.note() == null ? "" : ", заметка: " + p.note()));
        return p;
    }

    private void announce(Punishment p) {
        String term = p.type() == PunishType.KICK ? "" : " " + (p.permanent() ? "навсегда" : "на " + Durations.human(p.duration()));
        // персоналу — с подробностями и кнопкой «снять»
        Component staffLine = Text.mm(plugin.settings().prefix()
                        + "<#FFF1E2><target></#FFF1E2> <#B8A6CC><done><term> · <#FFC46B><reason></#FFC46B> · выдал <staff> · #<id>",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("target", p.targetName()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("done", p.type().done()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("term", term),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("reason", p.reason()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("staff", p.staffName()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("id", Long.toString(p.id())));
        if (p.note() != null) {
            staffLine = staffLine.hoverEvent(HoverEvent.showText(Component.text("Заметка: " + p.note(), Text.MUTED)));
        }
        if (p.type() != PunishType.KICK) {
            String cmd = (p.type() == PunishType.BAN ? "/unban " : "/unmute ") + p.targetName();
            staffLine = staffLine.append(Component.text(" [снять]", Text.RIND)
                    .clickEvent(ClickEvent.suggestCommand(cmd + " "))
                    .hoverEvent(HoverEvent.showText(Component.text(cmd, Text.MUTED))));
        }
        Component publicLine = Text.mm(plugin.settings().prefix() + "<#FFF1E2><target></#FFF1E2> <#B8A6CC><done><term> · <#FFC46B><reason>",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("target", p.targetName()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("done", p.type().done()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("term", term),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("reason", p.reason()));
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (pl.hasPermission("arbuzik.mod.notify")) {
                pl.sendMessage(staffLine);
            } else if (plugin.settings().announcePublic() && !pl.getUniqueId().equals(p.target())) {
                pl.sendMessage(publicLine);
            }
        }
        Bukkit.getConsoleSender().sendMessage(staffLine);
    }

    // ---------------------------------------------------------------- снять

    /** Снять бан или мут. @return текст ошибки или null. */
    public String remove(CommandSender sender, UUID target, PunishType type, String why) {
        Map<UUID, Punishment> map = type == PunishType.BAN ? bans : mutes;
        Punishment p = map.get(target);
        if (p == null || !p.active(System.currentTimeMillis())) {
            map.remove(target);
            return "У игрока нет " + (type == PunishType.BAN ? "бана" : "мута") + ".";
        }
        StaffRole role = plugin.settings().role(sender);
        if (role == null) {
            return "Ты не в команде модерации.";
        }
        boolean own = sender instanceof Player pl && pl.getUniqueId().equals(p.staff());
        if (!own && !role.removeOthers()) {
            return "Это наказание выдал " + p.staffName() + " — снять его может он сам или админ.";
        }
        long now = System.currentTimeMillis();
        String by = sender instanceof Player pl ? pl.getName() : "Консоль";
        Punishment removed = p.removed(now, by, why == null || why.isBlank() ? "снято" : why);
        map.remove(target);
        storage.markRemoved(p.id(), now, by, removed.removedReason());
        Player online = Bukkit.getPlayer(target);
        if (online != null && type == PunishType.MUTE) {
            plugin.send(online, "<#5FD08A>С тебя сняли мут. Чат снова твой — пиши по-доброму 🍉");
        }
        plugin.staffBroadcast("<#FFF1E2>" + Text.escape(p.targetName()) + "</#FFF1E2> <#B8A6CC>— "
                + (type == PunishType.BAN ? "бан" : "мут") + " #" + p.id() + " снял " + Text.escape(by)
                + (why == null || why.isBlank() ? "" : " (" + Text.escape(why) + ")"));
        Bukkit.getPluginManager().callEvent(new PunishmentRemovedEvent(removed, false));
        return null;
    }

    /** Раз в несколько секунд: убрать истёкшие баны и муты из памяти. */
    public void expireTick() {
        long now = System.currentTimeMillis();
        for (Map<UUID, Punishment> map : List.of(bans, mutes)) {
            List<Punishment> done = new ArrayList<>();
            for (Punishment p : map.values()) {
                if (!p.active(now)) {
                    done.add(p);
                }
            }
            for (Punishment p : done) {
                map.remove(p.target(), p);
                Player online = Bukkit.getPlayer(p.target());
                if (online != null && p.type() == PunishType.MUTE) {
                    plugin.send(online, "<#5FD08A>Мут закончился — можно снова писать в чат. С возвращением! 🍉");
                }
                Bukkit.getPluginManager().callEvent(new PunishmentRemovedEvent(p, true));
            }
        }
    }

    // ---------------------------------------------------------------- состояние

    public Punishment ban(UUID id) {
        Punishment p = bans.get(id);
        return p != null && p.active(System.currentTimeMillis()) ? p : null;
    }

    public Punishment mute(UUID id) {
        Punishment p = mutes.get(id);
        return p != null && p.active(System.currentTimeMillis()) ? p : null;
    }

    public int activeBans() {
        return bans.size();
    }

    public int activeMutes() {
        return mutes.size();
    }

    // ---------------------------------------------------------------- тексты

    /** Экран бана или кика (показывается вместо мира). */
    public Component screen(Punishment p) {
        long now = System.currentTimeMillis();
        String head = switch (p.type()) {
            case BAN -> p.permanent() ? "Ты забанен навсегда" : "Ты забанен";
            case KICK -> "Тебя кикнули с сервера";
            case MUTE -> "Мут";
        };
        var b = Component.text()
                .append(Component.text("🍉 Arbuzik Land", Text.MELON, TextDecoration.BOLD))
                .append(Component.newline()).append(Component.newline())
                .append(Component.text(head, Text.CREAM, TextDecoration.BOLD))
                .append(Component.newline()).append(Component.newline())
                .append(Text.kv("Причина", p.reason(), Text.LAMP));
        if (p.type() == PunishType.BAN && !p.permanent()) {
            b.append(Component.newline())
                    .append(Text.kv("Осталось", Text.left(p.left(now)), Text.CREAM))
                    .append(Component.text("  (до " + Text.date(p.expiresAt()) + ")", Text.DIM));
        }
        b.append(Component.newline()).append(Text.kv("Выдал", p.staffName(), Text.CREAM))
                .append(Component.newline()).append(Text.kv("Номер", "#" + p.id(), Text.CREAM));
        if (p.type() == PunishType.BAN && !plugin.settings().appeal().isBlank()) {
            b.append(Component.newline()).append(Component.newline())
                    .append(Component.text(plugin.settings().appeal(), Text.MUTED));
        }
        return b.build();
    }

    /** Сообщение замученному игроку (при выдаче и при попытке написать). */
    public Component muteNotice(Punishment p) {
        long now = System.currentTimeMillis();
        String left = p.permanent() ? "навсегда" : "ещё " + Text.left(p.left(now));
        Component c = Text.mm(plugin.settings().prefix() + "<#FF6B6B>Ты в муте <#FFF1E2><left></#FFF1E2></#FF6B6B> <#B8A6CC>· <#FFC46B><reason></#FFC46B> · #<id>",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("left", left),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("reason", p.reason()),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("id", Long.toString(p.id())));
        if (!plugin.settings().appeal().isBlank()) {
            c = c.hoverEvent(HoverEvent.showText(Component.text(plugin.settings().appeal(), Text.MUTED)));
        }
        return c;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
