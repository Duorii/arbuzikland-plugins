package fun.arbuzikland.moderation;

import fun.arbuzikland.moderation.command.ModCommands;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.gui.Menu;
import fun.arbuzikland.moderation.gui.MenuListener;
import fun.arbuzikland.moderation.listener.GuardListener;
import fun.arbuzikland.moderation.service.CheckService;
import fun.arbuzikland.moderation.service.PunishService;
import fun.arbuzikland.moderation.service.SpecService;
import fun.arbuzikland.moderation.storage.ModStorage;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * ArbuzikLand_Moderation — проверки на читы (заморозка, окно с кодом AnyDesk или признанием, таймер, журнал),
 * слежка /spec в ванише и режиме наблюдателя, баны и муты через меню по пунктам правил.
 * Всё хранится в SQLite (moderation.db), права — arbuzik.mod.* (группы LuckPerms admin/moder/helper).
 */
public final class ArbuzikModeration extends JavaPlugin {

    private static ArbuzikModeration instance;

    private Settings settings;
    private ModStorage storage;
    private PunishService punish;
    private CheckService checks;
    private SpecService spec;
    private fun.arbuzikland.moderation.service.BuyoutService buyouts;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        settings = Settings.from(getConfig(), getLogger());
        storage = new ModStorage(new File(getDataFolder(), "moderation.db"), getLogger());
        ModStorage.Loaded loaded;
        try {
            storage.open();
            loaded = storage.load(System.currentTimeMillis());
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу модерации: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        punish = new PunishService(this, storage, loaded);
        checks = new CheckService(this, storage, loaded.maxCheckId());
        spec = new SpecService(this);
        buyouts = new fun.arbuzikland.moderation.service.BuyoutService(this);

        getServer().getPluginManager().registerEvents(new GuardListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);

        ModCommands cmd = new ModCommands(this);
        for (String name : List.of("check", "cs", "spec", "ban", "mute", "kick", "unban", "unmute", "history", "moderation")) {
            PluginCommand c = Objects.requireNonNull(getCommand(name), name);
            c.setExecutor(cmd);
            c.setTabCompleter(cmd);
        }

        getServer().getScheduler().runTaskTimer(this, checks::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, spec::tick, 10L, 10L);
        getServer().getScheduler().runTaskTimer(this, punish::expireTick, 100L, 100L);

        // если плагин перезапустили при игроках — спрятать уже следящих и вернуть вылетевших
        for (Player p : getServer().getOnlinePlayers()) {
            spec.onJoin(p);
        }
        getLogger().info("Модерация на месте: банов " + punish.activeBans() + ", мутов " + punish.activeMutes()
                + ", пунктов правил " + settings.rules().size() + ".");
    }

    @Override
    public void onDisable() {
        if (checks != null) {
            for (CheckService.Check c : List.copyOf(checks.all())) {
                checks.cancel(Bukkit.getConsoleSender(), c, "сервер выключается");
            }
        }
        if (spec != null) {
            spec.stopAll();
        }
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
        if (storage != null) {
            storage.close();
        }
        instance = null;
    }

    public void reloadSettings() {
        reloadConfig();
        settings = Settings.from(getConfig(), getLogger());
    }

    public Settings settings() { return settings; }
    public ModStorage storage() { return storage; }
    public PunishService punish() { return punish; }
    public CheckService checks() { return checks; }
    public SpecService spec() { return spec; }
    public fun.arbuzikland.moderation.service.BuyoutService buyouts() { return buyouts; }

    // ---------- для других плагинов ----------

    /** Заморожен ли игрок проверкой (PvP, телепорты, приваты могут его не трогать). */
    public static boolean frozen(UUID player) {
        ArbuzikModeration p = instance;
        return p != null && p.checks != null && p.checks.frozen(player);
    }

    /** Замучен ли игрок сейчас. */
    public static boolean muted(UUID player) {
        ArbuzikModeration p = instance;
        return p != null && p.punish != null && p.punish.mute(player) != null;
    }

    /** Следит ли модератор (он невидим). */
    public static boolean vanished(Player player) {
        ArbuzikModeration p = instance;
        return p != null && p.spec != null && p.spec.vanished(player);
    }

    // ---------- сообщения и звуки ----------

    public void send(CommandSender to, String miniMessage, TagResolver... resolvers) {
        Component prefix = Text.mm(settings.prefix());
        to.sendMessage(prefix.append(Text.mm(miniMessage, resolvers)));
    }

    public void sound(Player p, Sound sound, float pitch) {
        if (settings.sounds()) {
            p.playSound(p.getLocation(), sound, 0.6f, pitch);
        }
    }

    /** Сообщение всему персоналу онлайн (право arbuzik.mod.notify) и в консоль. */
    public void staffBroadcast(String miniMessage) {
        staffBroadcast(miniMessage, null);
    }

    public void staffBroadcast(String miniMessage, Player except) {
        Component line = Text.mm(settings.prefix()).append(Text.mm(miniMessage));
        for (Player p : getServer().getOnlinePlayers()) {
            if (!p.equals(except) && p.hasPermission("arbuzik.mod.notify")) {
                p.sendMessage(line);
            }
        }
        getServer().getConsoleSender().sendMessage(line);
    }
}
