package fun.arbuzikland.pvp.core;

import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.combat.CombatApi;
import fun.arbuzikland.api.event.CombatEndEvent;
import fun.arbuzikland.api.event.CombatStartEvent;
import fun.arbuzikland.api.event.PvpToggleEvent;
import fun.arbuzikland.api.stats.Stats;
import fun.arbuzikland.pvp.ArbuzikPvP;
import fun.arbuzikland.pvp.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/** {@link CombatApi} поверх CombatManager и PvpService. Загружается, только если ядро есть. */
final class CoreProvider implements CombatApi {
    private final ArbuzikPvP plugin;

    private CoreProvider(ArbuzikPvP plugin) {
        this.plugin = plugin;
    }

    static void register(ArbuzikPvP plugin) {
        ArbuzikApi.provide(CombatApi.class, new CoreProvider(plugin), plugin);
    }

    @Override
    public boolean inCombat(UUID player) {
        Player p = Bukkit.getPlayer(player);
        return p != null && plugin.combat().isTagged(p);
    }

    @Override
    public long combatLeftMs(UUID player) {
        Player p = Bukkit.getPlayer(player);
        return p == null ? 0 : plugin.combat().leftMs(p);
    }

    @Override
    public UUID opponent(UUID player) {
        Player p = Bukkit.getPlayer(player);
        if (p == null || !plugin.combat().isTagged(p)) return null;
        String name = plugin.combat().opponentName(p);
        Player o = name == null ? null : Bukkit.getPlayerExact(name);
        return o == null ? null : o.getUniqueId();
    }

    private PlayerData data(UUID player) {
        Player p = Bukkit.getPlayer(player);
        return p != null ? plugin.pvp().get(p) : plugin.pvp().get(player);
    }

    @Override
    public boolean pvpEnabled(UUID player) {
        PlayerData d = data(player);
        return d != null && d.canFight();
    }

    @Override
    public boolean newbieProtected(UUID player) {
        PlayerData d = data(player);
        return d != null && d.isProtected();
    }

    @Override
    public long protectionLeftMs(UUID player) {
        PlayerData d = data(player);
        return d == null ? 0 : d.protectLeftMs;
    }

    @Override
    public boolean canFight(Player player) {
        return plugin.pvp().canFight(player);
    }

    // ================================================================= события

    static void combatStart(Player p, Player opponent, long durationMs) {
        Bukkit.getPluginManager().callEvent(new CombatStartEvent(p, opponent, durationMs));
    }

    static void combatEnd(Player p, String reason) {
        CombatEndEvent.Reason r;
        try {
            r = CombatEndEvent.Reason.valueOf(reason);
        } catch (IllegalArgumentException e) {
            r = CombatEndEvent.Reason.OTHER;
        }
        Bukkit.getPluginManager().callEvent(new CombatEndEvent(p, r));
    }

    static void pvpToggled(UUID player, boolean enabled, String cause) {
        PvpToggleEvent.Cause c;
        try {
            c = PvpToggleEvent.Cause.valueOf(cause);
        } catch (IllegalArgumentException e) {
            c = PvpToggleEvent.Cause.ADMIN;
        }
        Bukkit.getPluginManager().callEvent(new PvpToggleEvent(player, enabled, c));
    }

    static void kill(UUID killer, UUID victim) {
        ArbuzikApi.stats().add(killer, Stats.PVP_KILLS, 1);
        ArbuzikApi.stats().add(victim, Stats.PVP_DEATHS, 1);
    }
}
