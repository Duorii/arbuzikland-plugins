package fun.arbuzikland.core;

import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.economy.EconomyApi;
import fun.arbuzikland.api.mod.ModApi;
import fun.arbuzikland.api.stats.Stats;
import fun.arbuzikland.api.stats.StatsApi;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.YearMonth;
import java.util.Objects;
import java.util.logging.Level;

/**
 * ArbuzikLand_Core — общий API плагинов Арбузика. Сам даёт кошелёк (монеты + ломтики), статистику и
 * единый канал к моду; ранги, бой и приваты регистрируют их плагины. Подробности — README.md и
 * пакет {@code fun.arbuzikland.api}.
 */
public final class ArbuzikCore extends JavaPlugin implements Listener {

    private Database db;
    private CoreEconomy economy;
    private CoreStats stats;
    private ModBridge mod;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        db = new Database(new File(getDataFolder(), "core.db"), getLogger());
        try {
            db.open();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Не удалось открыть core.db — ядро выключено.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        economy = new CoreEconomy(this, db, getConfig().getBoolean("economy.journal", true));
        stats = new CoreStats(this, db, season());
        mod = new ModBridge(this);

        ArbuzikApi.provide(EconomyApi.class, economy, this);
        ArbuzikApi.provide(StatsApi.class, stats, this);
        ArbuzikApi.provide(ModApi.class, mod, this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(stats, this);
        pm.registerEvents(mod, this);
        pm.registerEvents(this, this);
        mod.start();
        stats.loadOnline();

        economy.hook();
        // EssentialsX регистрирует экономику в Vault позже нас
        Bukkit.getScheduler().runTask(this, economy::hook);

        // время в игре: раз в минуту +1 всем в сети
        if (getConfig().getBoolean("stats.playtime", true)) {
            Bukkit.getScheduler().runTaskTimer(this, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    stats.add(p.getUniqueId(), Stats.PLAYTIME_MIN, 1);
                }
            }, 1200L, 1200L);
        }

        CoreCommand cmd = new CoreCommand(this);
        var c = Objects.requireNonNull(getCommand("arbuzik"), "arbuzik");
        c.setExecutor(cmd);
        c.setTabCompleter(cmd);
        getLogger().info("Арбузное ядро готово: API v" + ArbuzikApi.VERSION + ", сезон статистики «" + stats.season() + "».");
    }

    @Override
    public void onDisable() {
        if (mod != null) mod.stop();
        if (db != null) db.close();
    }

    /** Сезон из config.yml; «auto» — год-месяц (вайп раз в месяц). */
    String season() {
        String s = getConfig().getString("stats.season", "auto");
        if (s == null || s.isBlank() || s.equalsIgnoreCase("auto")) {
            return YearMonth.now().toString();
        }
        return s.trim();
    }

    void reload() {
        reloadConfig();
        economy.journal(getConfig().getBoolean("economy.journal", true));
        economy.hook();
        stats.season(season());
    }

    // Vault/EssentialsX/PlayerPoints могут включиться или выключиться на ходу (PlugMan и т.п.)
    @EventHandler
    public void onPluginEnable(PluginEnableEvent e) {
        String n = e.getPlugin().getName();
        if (n.equals("Vault") || n.equals("Essentials") || n.equals("PlayerPoints")) economy.hook();
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent e) {
        String n = e.getPlugin().getName();
        if (n.equals("Vault") || n.equals("Essentials") || n.equals("PlayerPoints")) {
            Bukkit.getScheduler().runTask(this, economy::hook);
        }
    }

    CoreEconomy economy() { return economy; }
    CoreStats stats() { return stats; }
    ModBridge mod() { return mod; }
}
