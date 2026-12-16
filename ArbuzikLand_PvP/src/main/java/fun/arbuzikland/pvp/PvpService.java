package fun.arbuzikland.pvp;

import fun.arbuzikland.pvp.core.CoreLink;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Личный PvP игроков: защита новичка (идёт только онлайн), /pvp on|off с откатом, подтверждение
 * досрочного снятия защиты. Данные читаются при асинхронном входе, поэтому к моменту входа в мир
 * всё уже готово и сервер не ждёт базу.
 */
public final class PvpService implements Listener {
    private static final long CONFIRM_MS = 20_000;

    private final ArbuzikPvP plugin;
    private final Map<UUID, PlayerData> data = new ConcurrentHashMap<>();

    PvpService(ArbuzikPvP plugin) {
        this.plugin = plugin;
    }

    private Settings cfg() {
        return plugin.settings();
    }

    public PlayerData get(UUID id) {
        return data.get(id);
    }

    public PlayerData get(Player p) {
        PlayerData d = data.get(p.getUniqueId());
        if (d == null) {
            // вход мимо AsyncPlayerPreLoginEvent (например, плагин перезагрузили) — читаем сразу
            d = loadOrCreate(p.getUniqueId(), p.getName());
            data.put(p.getUniqueId(), d);
        }
        return d;
    }

    public boolean disabledIn(World w) {
        return w != null && cfg().disabledWorlds().contains(w.getName().toLowerCase(Locale.ROOT));
    }

    /** Может ли игрок участвовать в PvP прямо сейчас (выключенный мир — по ванильным правилам). */
    public boolean canFight(Player p) {
        if (disabledIn(p.getWorld())) return true;
        return get(p).canFight();
    }

    private PlayerData loadOrCreate(UUID id, String name) {
        PlayerData d = plugin.storage().loadPlayer(id);
        if (d == null) {
            d = new PlayerData(id, name, cfg().pvpAfterProtection(), cfg().protectionMs(), 0, System.currentTimeMillis(), 0);
            plugin.storage().savePlayer(d);
            plugin.storage().event(id, name, "first_join", "защита " + cfg().protectionMs() / 60000 + " мин");
        }
        d.name = name;
        return d;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        PlayerData cached = data.get(e.getUniqueId());
        if (cached != null) {
            cached.name = e.getName();
            return;
        }
        data.put(e.getUniqueId(), loadOrCreate(e.getUniqueId(), e.getName()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        PlayerData d = get(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            if (d.isProtected()) {
                Cards.show(plugin, p, Cards.Kind.NEWBIE, "<rind>Защита новичка</rind>: ещё <lamp><t></lamp> тебя никто не тронет. "
                        + "Хочешь драться раньше — <lamp>/pvp on</lamp>.",
                        List.of("Ещё <lamp><t></lamp> тебя никто не тронет.", "<muted>Хочешь драться раньше —</muted> <lamp>/pvp on</lamp>"),
                        Placeholder.unparsed("t", Text.duration(d.protectLeftMs)));
            } else if (d.pvp) {
                Cards.show(plugin, p, Cards.Kind.PVP_ON, "Твой PvP <melon>включён</melon>. Выключить — <lamp>/pvp off</lamp>.",
                        List.of("Твой PvP <melon>включён</melon>.", "<muted>Выключить —</muted> <lamp>/pvp off</lamp>"));
            } else {
                Cards.show(plugin, p, Cards.Kind.PVP_OFF, "Твой PvP <rind>выключен</rind>, тебя никто не тронет. Включить — <lamp>/pvp on</lamp>.",
                        List.of("Твой PvP <rind>выключен</rind>, тебя никто не тронет.", "<muted>Включить —</muted> <lamp>/pvp on</lamp>"));
            }
        }, 40);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        PlayerData d = data.get(e.getPlayer().getUniqueId());
        if (d != null) {
            plugin.storage().savePlayer(d);
        }
        // в памяти держим: при быстром перезаходе не надо ждать базу
    }

    /** Раз в секунду: защита новичка тает только пока игрок в сети. */
    void tickSecond() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data.get(p.getUniqueId());
            if (d == null || !d.isProtected()) continue;
            d.protectLeftMs = Math.max(0, d.protectLeftMs - 1000);
            if (d.protectLeftMs == 0) {
                d.pvp = cfg().pvpAfterProtection();
                plugin.storage().savePlayer(d);
                CoreLink.pvpToggled(d.id, d.pvp, "PROTECTION_END");
                plugin.storage().event(d.id, d.name, "protection_end", d.pvp ? "pvp on" : "pvp off");
                Cards.show(plugin, p, d.pvp ? Cards.Kind.PVP_ON : Cards.Kind.PVP_OFF,
                        "Защита новичка закончилась — теперь ты настоящий житель Арбузика! PvP "
                        + (d.pvp ? "<melon>включён</melon>, выключить: <lamp>/pvp off</lamp>." : "<rind>выключен</rind>, включить: <lamp>/pvp on</lamp>."),
                        List.of("Защита новичка закончилась — теперь ты",
                                "настоящий житель Арбузика!",
                                d.pvp ? "<muted>PvP включён, выключить —</muted> <lamp>/pvp off</lamp>"
                                        : "<muted>PvP выключен, включить —</muted> <lamp>/pvp on</lamp>"));
                p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
            } else if (d.protectLeftMs == 5 * 60_000L) {
                Text.send(p, "Защита новичка закончится через <lamp>5 минут</lamp>.");
            }
        }
    }

    void saveAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data.get(p.getUniqueId());
            if (d != null) plugin.storage().savePlayer(d);
        }
    }

    // ================================================================= /pvp on | off

    public void toggle(Player p, boolean on) {
        PlayerData d = get(p);
        long now = System.currentTimeMillis();
        if (disabledIn(p.getWorld())) {
            Text.send(p, "<muted>В этом мире личный PvP не работает.</muted>");
            return;
        }
        if (d.isProtected()) {
            if (!on) {
                Text.send(p, "У тебя и так <rind>защита новичка</rind> — ещё <lamp><t></lamp>.",
                        Placeholder.unparsed("t", Text.duration(d.protectLeftMs)));
                return;
            }
            if (now > d.confirmUntil) {
                d.confirmUntil = now + CONFIRM_MS;
                Text.send(p, "Точно снять <rind>защиту новичка</rind>? Осталось <lamp><t></lamp>, вернуть её будет нельзя. "
                        + "Напиши <lamp>/pvp on</lamp> ещё раз.", Placeholder.unparsed("t", Text.duration(d.protectLeftMs)));
                return;
            }
            d.confirmUntil = 0;
            d.protectLeftMs = 0;
            d.pvp = true;
            d.lastToggleMs = now;
            plugin.storage().savePlayer(d);
            plugin.storage().event(d.id, d.name, "protection_off", "снял сам");
            CoreLink.pvpToggled(d.id, true, "PROTECTION_REMOVED");
            Cards.show(plugin, p, Cards.Kind.PVP_ON, "Защита снята, PvP <melon>включён</melon>. Удачи в бою, герой!",
                    List.of("Защита снята, PvP <melon>включён</melon>.", "<muted>Удачи в бою, герой!</muted>"));
            p.playSound(p, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1f, 1f);
            return;
        }
        if (d.pvp == on) {
            Text.send(p, on ? "PvP уже <melon>включён</melon>." : "PvP уже <rind>выключен</rind>.");
            return;
        }
        if (plugin.combat().isTagged(p)) {
            Text.send(p, "<bad>В режиме боя переключать PvP нельзя.</bad> Подожди <lamp><t></lamp>.",
                    Placeholder.unparsed("t", Text.duration(plugin.combat().leftMs(p))));
            return;
        }
        long wait = d.lastToggleMs + cfg().toggleCooldownMs() - now;
        if (wait > 0 && !p.hasPermission("arbuzik.pvp.admin")) {
            Text.send(p, "Переключать PvP можно раз в <t>. Попробуй через <lamp><w></lamp>.",
                    Placeholder.unparsed("t", Text.duration(cfg().toggleCooldownMs())),
                    Placeholder.unparsed("w", Text.duration(wait)));
            return;
        }
        d.pvp = on;
        d.lastToggleMs = now;
        plugin.storage().savePlayer(d);
        plugin.storage().event(d.id, d.name, on ? "pvp_on" : "pvp_off", null);
        CoreLink.pvpToggled(d.id, on, "COMMAND");
        if (on) {
            Cards.show(plugin, p, Cards.Kind.PVP_ON, "PvP <melon>включён</melon>: теперь можно сражаться с теми, у кого он тоже включён.",
                    List.of("Теперь можно сражаться с теми,", "у кого PvP тоже включён.", "<muted>Выключить —</muted> <lamp>/pvp off</lamp>"));
            p.playSound(p, Sound.ITEM_ARMOR_EQUIP_IRON, 1f, 0.9f);
        } else {
            Cards.show(plugin, p, Cards.Kind.PVP_OFF, "PvP <rind>выключен</rind>: ты никого не бьёшь, и тебя никто не бьёт. Мир, дружба, арбуз!",
                    List.of("Ты никого не бьёшь, и тебя никто не бьёт.", "<rind>Мир, дружба, арбуз!</rind>"));
            p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        }
    }

    public void status(Player p) {
        PlayerData d = get(p);
        if (d.isProtected()) {
            Cards.show(plugin, p, Cards.Kind.NEWBIE, "<rind>Защита новичка</rind>: ещё <lamp><t></lamp>. Снять досрочно — <lamp>/pvp on</lamp>.",
                    List.of("Осталось <lamp><t></lamp>.", "<muted>Снять досрочно —</muted> <lamp>/pvp on</lamp>"),
                    Placeholder.unparsed("t", Text.duration(d.protectLeftMs)));
            return;
        }
        long wait = d.lastToggleMs + cfg().toggleCooldownMs() - System.currentTimeMillis();
        String cd = wait > 0 ? " <muted>(переключить можно через " + Text.duration(wait) + ")</muted>" : "";
        List<String> lines = new ArrayList<>(List.of(d.pvp ? "Твой PvP <melon>включён</melon>. <muted>Выключить —</muted> <lamp>/pvp off</lamp>"
                : "Твой PvP <rind>выключен</rind>. <muted>Включить —</muted> <lamp>/pvp on</lamp>"));
        if (wait > 0) lines.add("<muted>Переключить можно через " + Text.duration(wait) + "</muted>");
        Cards.show(plugin, p, d.pvp ? Cards.Kind.PVP_ON : Cards.Kind.PVP_OFF,
                (d.pvp ? "PvP <melon>включён</melon>. Выключить — <lamp>/pvp off</lamp>."
                : "PvP <rind>выключен</rind>. Включить — <lamp>/pvp on</lamp>.") + cd, lines);
    }

    /** Для /pvp admin: изменить данные игрока (в сети или по базе). */
    public PlayerData adminData(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return get(online);
        for (PlayerData d : data.values()) {
            if (d.name != null && d.name.equalsIgnoreCase(name)) return d;
        }
        UUID id = plugin.storage().findByName(name);
        if (id == null) return null;
        PlayerData d = plugin.storage().loadPlayer(id);
        if (d != null) data.put(id, d);
        return d;
    }
}
