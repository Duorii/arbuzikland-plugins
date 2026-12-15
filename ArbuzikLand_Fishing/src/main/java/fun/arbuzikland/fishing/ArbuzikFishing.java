package fun.arbuzikland.fishing;

import fun.arbuzikland.fishing.command.FishingCommand;
import fun.arbuzikland.fishing.fight.FightManager;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.gui.MenuListener;
import fun.arbuzikland.fishing.listener.DungeonLoot;
import fun.arbuzikland.fishing.listener.FishingListener;
import fun.arbuzikland.fishing.model.Catalog;
import fun.arbuzikland.fishing.model.FishRecord;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.storage.FishingStorage;
import fun.arbuzikland.fishing.tournament.TournamentManager;
import fun.arbuzikland.fishing.util.CoreLink;
import fun.arbuzikland.fishing.util.Economy;
import fun.arbuzikland.fishing.util.Keys;
import fun.arbuzikland.fishing.util.Settings;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Арбузная рыбалка: рыба по биомам с редкостью, размером и весом, подсечка-мини-игра, снасти и
 * рыбацкие зачарования из данжей, навыки, коллекция, рекорды и турниры раз в 3 часа.
 */
public final class ArbuzikFishing extends JavaPlugin {

    private Settings settings;
    private Catalog catalog;
    private FishingStorage storage;
    private Economy economy;
    private final Map<UUID, Profile> profiles = new HashMap<>();
    private final Map<String, FishRecord> records = new HashMap<>();
    private FishingService service;
    private FightManager fights;
    private TournamentManager tournament;
    private FishingListener catches;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "fish.yml").exists()) {
            saveResource("fish.yml", false);
        }
        Keys.init(this);
        loadConfigs();

        storage = new FishingStorage(new File(getDataFolder(), "fishing.db"), getLogger());
        long lastTournament;
        try {
            storage.open();
            FishingStorage.Loaded loaded = storage.loadAll();
            profiles.putAll(loaded.profiles());
            records.putAll(loaded.records());
            lastTournament = loaded.lastTournamentId();
        } catch (SQLException e) {
            getLogger().severe("База рыбалки не открылась: " + e.getMessage() + ". Плагин выключается.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        CoreLink.init(this);
        economy = new Economy(this);
        service = new FishingService(this);
        fights = new FightManager(this);
        tournament = new TournamentManager(this, lastTournament);
        catches = new FishingListener(this);

        getServer().getPluginManager().registerEvents(catches, this);
        getServer().getPluginManager().registerEvents(new DungeonLoot(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        FishingCommand.register(this);

        fights.start();
        tournament.start();
        getLogger().info("Рыбалка готова: " + catalog.size() + " видов рыбы, " + profiles.size() + " рыбаков в базе.");
    }

    @Override
    public void onDisable() {
        if (fights != null) {
            fights.stop();
        }
        if (tournament != null) {
            tournament.stop();
        }
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof fun.arbuzikland.fishing.gui.Menu) {
                p.closeInventory();
            }
        }
        if (storage != null) {
            storage.close();
        }
    }

    public void loadConfigs() {
        reloadConfig();
        settings = Settings.load(getConfig(), getLogger());
        YamlConfiguration fish = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "fish.yml"));
        catalog = Catalog.load(fish, settings.prices(), getLogger());
        if (tournament != null) {
            tournament.reschedule();
        }
    }

    public Settings settings() { return settings; }
    public Catalog catalog() { return catalog; }
    public FishingStorage storage() { return storage; }
    public Economy economy() { return economy; }
    public FishingService service() { return service; }
    public FightManager fights() { return fights; }
    public TournamentManager tournament() { return tournament; }
    public FishingListener catches() { return catches; }
    public Map<String, FishRecord> records() { return records; }
    public Map<UUID, Profile> profiles() { return profiles; }

    /** Рисованные модели на настоящих предметах (рыба, снасти, книги). Вход на сервер только с модом. */
    public boolean models() {
        return settings.visuals() != Settings.VisualMode.NEVER;
    }

    public Profile profile(Player p) {
        return profileOf(p.getUniqueId(), p.getName());
    }

    public Profile profileOf(UUID id, String name) {
        return profiles.computeIfAbsent(id, k -> new Profile(k, name));
    }

    public void sound(Player p, Sound s, float pitch) {
        p.playSound(p.getLocation(), s, 0.8f, pitch);
    }

    /** Новый сезон: стереть прогресс рыбаков. */
    public void wipe() {
        profiles.clear();
        records.clear();
        storage.wipeProgress();
    }
}
