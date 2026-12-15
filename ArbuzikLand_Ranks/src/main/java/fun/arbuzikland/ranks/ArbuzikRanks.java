package fun.arbuzikland.ranks;

import fun.arbuzikland.ranks.command.GrantCommand;
import fun.arbuzikland.ranks.command.NameColorCommand;
import fun.arbuzikland.ranks.command.RanksCommand;
import fun.arbuzikland.ranks.gui.ChatPrompt;
import fun.arbuzikland.ranks.gui.Menu;
import fun.arbuzikland.ranks.gui.MenuListener;
import fun.arbuzikland.ranks.hook.LuckHook;
import fun.arbuzikland.ranks.storage.RanksStorage;
import fun.arbuzikland.ranks.util.Settings;
import fun.arbuzikland.ranks.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * ArbuzikLand_Ranks — арбузные привилегии на LuckPerms. Только косметика и удобство:
 * значки рангов в чате/TAB/над головой (картинки из мода), цвет ника, походки и эффекты в моде,
 * удобные команды EssentialsX, подарки Чародея (/grant). Ранги покупаются на сайте и выдаются
 * командой {@code ranks give <ник> <ранг> [дней]}; сроки хранит LuckPerms, вайп их не трогает.
 */
public final class ArbuzikRanks extends JavaPlugin implements Listener {

    private Settings settings;
    private RanksStorage storage;
    private LuckHook luck;
    private RankService service;
    private ShopService shop;
    private ChatPrompt prompts;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.from(getConfig());
        if (settings.ranks().isEmpty()) {
            getLogger().severe("В config.yml нет рангов — плагин выключается.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        storage = new RanksStorage(new File(getDataFolder(), "ranks.db"), getLogger());
        try {
            storage.open();
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу рангов: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        luck = new LuckHook(this);
        service = new RankService(this, luck);
        shop = new ShopService(this);
        storage.loadColors().thenAccept(colors -> Bukkit.getScheduler().runTask(this, () -> {
            service.loadColors(colors);
            Bukkit.getOnlinePlayers().forEach(p -> service.refresh(p, false));
        }));
        if (settings.setupLuckPerms()) {
            luck.setup(settings).thenCompose(v -> luck.setupRoles(settings));
        }
        luck.onRecalculate(uuid -> Bukkit.getScheduler().runTask(this, () -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                service.refresh(p, true);
            }
        }));

        prompts = new ChatPrompt(this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, RankService.MOD_CHANNEL);
        fun.arbuzikland.ranks.core.CoreLink.init(this);

        register("ranks", new RanksCommand(this));
        register("grant", new GrantCommand(this));
        register("namecolor", new NameColorCommand(this));

        // LuckPerms снимает истёкшие ранги сам; раз в минуту сверяемся на случай, если событие не пришло
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                Instant until = service.held(p).until();
                if (until != null && until.isBefore(Instant.now())) {
                    service.refresh(p, true);
                }
            }
        }, 1200L, 1200L);
        getLogger().info("Ранги: " + settings.ranks().size() + " ступеней, от «" + settings.ranks().getFirst().name()
                + "» до «" + settings.ranks().getLast().name() + "».");
    }

    private <T extends CommandExecutor & TabCompleter> void register(String name, T cmd) {
        PluginCommand c = Objects.requireNonNull(getCommand(name), name);
        c.setExecutor(cmd);
        c.setTabCompleter(cmd);
    }

    @Override
    public void onDisable() {
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
        if (luck != null) {
            luck.close();
        }
        if (storage != null) {
            storage.close();
        }
    }

    public void reloadSettings() {
        reloadConfig();
        settings = Settings.from(getConfig());
        if (settings.setupLuckPerms()) {
            luck.setup(settings).thenCompose(v -> luck.setupRoles(settings));
        }
        getServer().getOnlinePlayers().forEach(p -> service.refresh(p, false));
    }

    public Settings settings() { return settings; }
    public RanksStorage storage() { return storage; }
    public RankService service() { return service; }
    public ShopService shop() { return shop; }
    public ChatPrompt prompts() { return prompts; }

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

    // ---------- вход и выход ----------

    /** Чародей заходит и на заполненный сервер. LuckPerms к этому моменту уже загрузил права. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(PlayerLoginEvent e) {
        if (e.getResult() == PlayerLoginEvent.Result.KICK_FULL && e.getPlayer().hasPermission("arbuzik.ranks.joinfull")) {
            e.allow();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        service.refresh(p, false);
        storage.popNotices(id).thenAccept(notes -> {
            if (notes.isEmpty()) {
                return;
            }
            getServer().getScheduler().runTaskLater(this, () -> {
                Player now = getServer().getPlayer(id);
                if (now != null) {
                    notes.forEach(n -> send(now, n));
                    sound(now, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
                }
            }, 60L);
        });
        Instant until = service.held(p).until();
        if (until != null) {
            long left = until.toEpochMilli() - System.currentTimeMillis();
            if (left > 0 && left < settings.remindDays() * 86_400_000L) {
                getServer().getScheduler().runTaskLater(this, () -> {
                    Player now = getServer().getPlayer(id);
                    if (now != null) {
                        var r = service.rank(now);
                        send(now, "<#FFC46B>Ранг <" + r.hex() + ">" + r.name() + "</" + r.hex() + "> закончится через "
                                + Text.left(left) + ". <click:open_url:'" + settings.shopUrl() + "'><#5FD08A><u>Продлить на сайте</u></click>");
                    }
                }, 100L);
            }
        }
    }

    /** Мод подключил канал — отдаём ему значки и стили всех, кто онлайн. */
    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent e) {
        if (RankService.MOD_CHANNEL.equals(e.getChannel())) {
            getServer().getScheduler().runTask(this, () -> service.sendTo(e.getPlayer()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        service.forget(e.getPlayer().getUniqueId());
        prompts.cancel(e.getPlayer());
    }
}
