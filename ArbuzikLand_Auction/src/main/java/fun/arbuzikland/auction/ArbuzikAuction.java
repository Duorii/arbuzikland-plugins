package fun.arbuzikland.auction;

import fun.arbuzikland.auction.command.AuctionCommand;
import fun.arbuzikland.auction.gui.ChatPrompt;
import fun.arbuzikland.auction.gui.Menu;
import fun.arbuzikland.auction.gui.MenuListener;
import fun.arbuzikland.auction.model.Category;
import fun.arbuzikland.auction.model.SortMode;
import fun.arbuzikland.auction.service.AuctionService;
import fun.arbuzikland.auction.storage.AuctionStorage;
import fun.arbuzikland.auction.util.CoreLink;
import fun.arbuzikland.auction.util.Economy;
import fun.arbuzikland.auction.util.Settings;
import fun.arbuzikland.auction.util.Text;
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
 * ArbuzikLand_Auction — арбузный аукцион: красивые меню на 45 ячеек с нарисованными кнопками
 * (ресурсы в моде лаунчера), страницы, сортировка, фильтры, «Мои товары», «Просроченные»,
 * выбор количества при покупке. Валюта — монеты через Vault.
 */
public final class ArbuzikAuction extends JavaPlugin implements Listener {

    /** Что игрок выбрал в меню аукциона: страница, сортировка, фильтр. Живёт, пока игрок онлайн. */
    public static final class Session {
        public int page;
        public SortMode sort = SortMode.NEWEST;
        public Category category = Category.ALL;
    }

    private Settings settings;
    private Economy economy;
    private AuctionStorage storage;
    private AuctionService service;
    private ChatPrompt prompts;
    private final Map<UUID, Session> sessions = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.from(getConfig());
        CoreLink.init(this);
        economy = new Economy(this);
        storage = new AuctionStorage(new File(getDataFolder(), "auction.db"), getLogger());
        try {
            storage.open();
            service = new AuctionService(this, storage, storage.loadAll());
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу аукциона: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        prompts = new ChatPrompt(this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(this, this);

        AuctionCommand cmd = new AuctionCommand(this);
        PluginCommand c = Objects.requireNonNull(getCommand("auction"), "auction");
        c.setExecutor(cmd);
        c.setTabCompleter(cmd);

        getServer().getScheduler().runTaskTimer(this, service::expireTick, 100L, 400L);
        getLogger().info("Арбузный аукцион открыт: " + service.totalLots() + " лотов на прилавке.");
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
    }

    public Settings settings() { return settings; }
    public Economy economy() { return economy; }
    public AuctionService service() { return service; }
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

    /** Перерисовать меню аукциона у всех, кто сейчас в нём (после покупки, продажи, просрочки). */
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
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        storage.popNotices(id, notes -> {
            if (notes.isEmpty()) {
                return;
            }
            getServer().getScheduler().runTaskLater(this, () -> {
                Player now = getServer().getPlayer(id);
                if (now == null) {
                    return;
                }
                send(now, "<#FFC46B>Пока тебя не было, на аукционе:");
                for (String n : notes) {
                    now.sendMessage(Text.mm("<#7C6C90> • </#7C6C90>" + n));
                }
                sound(now, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
            }, 60L);
        });
        int waiting = service.storedOf(id).size();
        if (waiting > 0) {
            getServer().getScheduler().runTaskLater(this, () -> {
                Player now = getServer().getPlayer(id);
                if (now != null) {
                    send(now, "<#FFC46B>В «Просроченных» ждут тебя предметы (" + waiting + "). "
                            + "<click:run_command:'/аукцион просроченные'><#5FD08A><u>Забрать</u></click>");
                }
            }, 80L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUniqueId());
        prompts.cancel(e.getPlayer());
    }
}
