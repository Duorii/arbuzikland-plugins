package fun.arbuzikland.exchange;

import fun.arbuzikland.exchange.command.ExchangeCommand;
import fun.arbuzikland.exchange.gui.ChatPrompt;
import fun.arbuzikland.exchange.gui.CreateMenu;
import fun.arbuzikland.exchange.gui.Menu;
import fun.arbuzikland.exchange.gui.MenuListener;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.storage.ExchangeStorage;
import fun.arbuzikland.exchange.util.CoreLink;
import fun.arbuzikland.exchange.util.Economy;
import fun.arbuzikland.exchange.util.Settings;
import fun.arbuzikland.exchange.util.Slices;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * ArbuzikLand_Exchange — биржа ломтиков: игроки выставляют заявки «продаю ломтики» и «покупаю ломтики»
 * со своим курсом, другие игроки берут их частями. Монеты — Vault (EssentialsX), ломтики — PlayerPoints.
 * Меню на 54 ячейки с нарисованными кнопками (ресурсы в моде лаунчера), всё хранится в SQLite.
 */
public final class ArbuzikExchange extends JavaPlugin implements Listener {

    /** Что игрок выбрал в меню биржи. Живёт, пока игрок онлайн. */
    public static final class Session {
        public int page;
        public SortMode sort = SortMode.NEWEST;
        public Filter filter = Filter.SLICES;
        public CreateMenu.Draft draft = new CreateMenu.Draft();
    }

    private Settings settings;
    private Economy economy;
    private Slices slices;
    private ExchangeStorage storage;
    private ExchangeService service;
    private ChatPrompt prompts;
    private final Map<UUID, Session> sessions = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.from(getConfig());
        CoreLink.init(this);
        economy = new Economy(this);
        slices = new Slices(this);
        storage = new ExchangeStorage(new File(getDataFolder(), "exchange.db"), getLogger());
        try {
            storage.open();
            service = new ExchangeService(this, storage, storage.loadAll());
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу биржи: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        prompts = new ChatPrompt(this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(this, this);

        ExchangeCommand cmd = new ExchangeCommand(this);
        PluginCommand c = Objects.requireNonNull(getCommand("exchange"), "exchange");
        c.setExecutor(cmd);
        c.setTabCompleter(cmd);

        // истёкшие заявки — раз в 20 секунд; повтор несостоявшихся выплат — раз в минуту
        getServer().getScheduler().runTaskTimer(this, service::expireTick, 100L, 400L);
        getServer().getScheduler().runTaskTimer(this, () -> service.retryOnline(getServer().getOnlinePlayers()), 1200L, 1200L);
        getLogger().info("Биржа ломтиков открыта: " + service.totalOrders() + " заявок.");
    }

    @Override
    public void onDisable() {
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
        if (storage != null) {
            storage.close();
        }
    }

    public void reloadSettings() {
        reloadConfig();
        settings = Settings.from(getConfig());
        economy.refresh();
        slices.refresh();
    }

    public Settings settings() { return settings; }
    public Economy economy() { return economy; }
    public Slices slices() { return slices; }
    public ExchangeService service() { return service; }
    public ChatPrompt prompts() { return prompts; }

    public Session session(Player p) {
        return sessions.computeIfAbsent(p.getUniqueId(), k -> new Session());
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

    /** Перерисовать меню биржи у всех, кто сейчас в нём. */
    public void refreshOpenMenus() {
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu) {
                menu.refresh();
            }
        }
    }

    // ---------- вход и выход ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!service.hasPayouts(id)) {
            return;
        }
        // чуть позже: EssentialsX и PlayerPoints должны успеть загрузить игрока
        getServer().getScheduler().runTaskLater(this, () -> {
            Player now = getServer().getPlayer(id);
            if (now != null) {
                service.deliver(now);
            }
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUniqueId());
        prompts.cancel(e.getPlayer());
    }
}
