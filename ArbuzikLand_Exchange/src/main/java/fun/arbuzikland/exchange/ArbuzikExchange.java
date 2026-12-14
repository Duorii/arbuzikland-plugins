package fun.arbuzikland.exchange;

import fun.arbuzikland.exchange.command.ExchangeCommand;
import fun.arbuzikland.exchange.gui.ChatPrompt;
import fun.arbuzikland.exchange.gui.Menu;
import fun.arbuzikland.exchange.gui.MenuListener;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.storage.ExchangeStorage;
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
 * ArbuzikLand_Exchange — биржа ломтиков: игроки сами меняют монеты на ломтики и обратно.
 * Окно как у аукциона (54 ячейки, 45 заявок), заявки на продажу и покупку, курс ставит игрок,
 * сортировка по дате и цене, комиссия 5 % монетами, заявка живёт 12 часов.
 * Монеты — Vault (EssentialsX), ломтики — PlayerPoints.
 */
public final class ArbuzikExchange extends JavaPlugin implements Listener {

    /** Выбор игрока в главном окне: страница, сортировка, фильтр. Живёт, пока игрок онлайн. */
    public static final class Session {
        public int page;
        public SortMode sort = SortMode.CHEAPEST;
        public Filter filter = Filter.ALL;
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

        // истёкшие заявки закрываются, всё возвращается авторам (в том числе тем, что истекли, пока сервер спал)
        getServer().getScheduler().runTaskTimer(this, service::expireTick, 100L, 400L);
        getLogger().info("Биржа ломтиков открыта: " + service.total() + " заявок.");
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

    public void refreshOpenMenus() {
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu) {
                menu.refresh();
            }
        }
    }

    /** Почему не получилось — одной фразой. */
    public void explain(Player p, ExchangeService.Result r) {
        switch (r) {
            case OK -> { }
            case GONE -> send(p, "<#FFC46B>Ой, эту заявку уже выполнили или сняли.");
            case OWN -> send(p, "<#FFC46B>Со своей заявкой торговать нельзя :)");
            case NOT_ENOUGH_LEFT -> send(p, "<#FFC46B>Столько в заявке уже нет — кто-то успел раньше.");
            case NO_COINS -> send(p, "<#FF6B6B>Не хватает монет.");
            case NO_SLICES -> send(p, "<#FF6B6B>Не хватает ломтиков.");
            case TOO_MANY_ORDERS -> send(p, "<#FFC46B>У тебя уже " + settings.maxOrdersPerPlayer() + " открытых заявок. Сними одну в «Мои заявки».");
            case BAD_AMOUNT -> send(p, "<#FF6B6B>Количество — от " + settings.minAmount() + " до " + Text.num(settings.maxAmount()) + ".");
            case BAD_RATE -> send(p, "<#FF6B6B>Курс — от " + Text.num(settings.minRate()) + " до " + Text.num(settings.maxRate()) + " монет.");
            case ECONOMY_ERROR -> send(p, "<#FF6B6B>Монеты сейчас не проходят. Попробуй позже или напиши админу.");
            case SLICES_ERROR -> send(p, "<#FF6B6B>Ломтики сейчас не проходят. Попробуй позже или напиши админу.");
        }
    }

    // ---------- вход и выход ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        storage.popNotices(id).thenAccept(notes -> {
            if (notes.isEmpty()) {
                return;
            }
            getServer().getScheduler().runTaskLater(this, () -> {
                Player now = getServer().getPlayer(id);
                if (now == null) {
                    return;
                }
                send(now, "<#FFC46B>Пока тебя не было, на бирже:");
                for (String n : notes) {
                    now.sendMessage(Text.mm("<#7C6C90> • </#7C6C90>" + n));
                }
                sound(now, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
            }, 70L);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUniqueId());
        prompts.cancel(e.getPlayer());
    }
}
