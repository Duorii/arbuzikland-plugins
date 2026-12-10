package fun.arbuzikland.hud;

import fun.arbuzikland.hud.client.ClientBridge;
import fun.arbuzikland.hud.friends.FriendCommand;
import fun.arbuzikland.hud.friends.FriendService;
import fun.arbuzikland.hud.hud.HudCommand;
import fun.arbuzikland.hud.hud.HudListener;
import fun.arbuzikland.hud.hud.HudService;
import fun.arbuzikland.hud.slices.SliceService;
import fun.arbuzikland.hud.slices.SlicesCommand;
import fun.arbuzikland.hud.stats.StatsService;
import fun.arbuzikland.hud.storage.Database;
import fun.arbuzikland.hud.util.Messages;
import fun.arbuzikland.hud.util.VaultHook;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Objects;

/**
 * ArbuzikLand_Hud: данные для арбузного HUD и TAB в моде лаунчера (пакет arbuzik:hud),
 * запасной ванильный скорборд/TAB, донат-валюта «ломтики», статистика PvP и друзья.
 */
public final class ArbuzikHud extends JavaPlugin {

    private Messages messages;
    private VaultHook vault;
    private Database database;
    private SliceService slices;
    private StatsService stats;
    private FriendService friends;
    private HudService hud;
    private ClientBridge bridge;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(this);
        vault = new VaultHook(this);

        database = new Database(new File(getDataFolder(), "data.db"), getLogger());
        try {
            database.open();
            hud = new HudService(this);
            slices = new SliceService(this, database);
            stats = new StatsService(this, database);
            friends = new FriendService(this, database);
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        bridge = new ClientBridge(this);

        getServer().getPluginManager().registerEvents(new HudListener(this), this);
        getServer().getPluginManager().registerEvents(stats, this);
        getServer().getPluginManager().registerEvents(bridge, this);

        command("slices", new SlicesCommand(this));
        command("hud", new HudCommand(this));
        command("friends", new FriendCommand(this));

        // На случай запуска на живом сервере (без /reload лучше, но пусть не ломается).
        for (Player p : getServer().getOnlinePlayers()) {
            slices.load(p);
            stats.load(p);
            friends.load(p);
        }
        hud.start();
        getLogger().info("Арбуз нарезан: HUD, ломтики, статистика и друзья готовы.");
    }

    private void command(String name, TabExecutor executor) {
        PluginCommand c = Objects.requireNonNull(getCommand(name), name);
        c.setExecutor(executor);
        c.setTabCompleter(executor);
    }

    @Override
    public void onDisable() {
        if (hud != null) {
            hud.stop();
        }
        if (bridge != null) {
            bridge.shutdown();
        }
        if (database != null) {
            database.close();
        }
    }

    /** Перечитать config.yml и применить без перезапуска. */
    public void reload() {
        reloadConfig();
        messages.reload();
        vault.refresh();
        hud.reload();
        stats.tick();
    }

    public Messages messages() {
        return messages;
    }

    public VaultHook vault() {
        return vault;
    }

    public SliceService slices() {
        return slices;
    }

    public StatsService stats() {
        return stats;
    }

    public FriendService friends() {
        return friends;
    }

    public HudService hud() {
        return hud;
    }

    public ClientBridge bridge() {
        return bridge;
    }
}
