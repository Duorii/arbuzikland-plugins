package fun.arbuzikland.hud.slices;

import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.storage.Database;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ломтики: кэш балансов онлайн-игроков + операции с базой в её потоке.
 * Для других плагинов: {@code JavaPlugin.getPlugin(ArbuzikHud.class).slices()}.
 */
public final class SliceService {

    private final ArbuzikHud plugin;
    private final Database db;
    private final Map<UUID, Long> cache = new ConcurrentHashMap<>();

    public SliceService(ArbuzikHud plugin, Database db) throws SQLException {
        this.plugin = plugin;
        this.db = db;
        SliceStorage.createTables(db.connection());
    }

    /** Баланс онлайн-игрока из кэша (для HUD). -1 — ещё грузится. */
    public long cached(UUID uuid) {
        return cache.getOrDefault(uuid, -1L);
    }

    public void load(Player player) {
        UUID id = player.getUniqueId();
        String name = player.getName();
        long start = plugin.getConfig().getLong("slices.start-amount", 0);
        db.run(c -> SliceStorage.load(c, id, name, start)).thenAccept(balance -> {
            if (Bukkit.getPlayer(id) != null) {
                cache.put(id, balance);
            }
        });
    }

    public void unload(UUID uuid) {
        cache.remove(uuid);
    }

    public CompletableFuture<Long> balance(OfflinePlayer target) {
        Long cached = cache.get(target.getUniqueId());
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return db.run(c -> SliceStorage.balance(c, target.getUniqueId()));
    }

    /** Начислить (delta > 0) или списать (delta < 0). */
    public CompletableFuture<SliceStorage.Result> change(OfflinePlayer target, long delta, String source, String reason) {
        UUID id = target.getUniqueId();
        String name = nameOf(target);
        return db.tx(c -> SliceStorage.change(c, id, name, delta, source, reason)).thenApply(r -> remember(id, r));
    }

    public CompletableFuture<SliceStorage.Result> set(OfflinePlayer target, long amount, String source, String reason) {
        UUID id = target.getUniqueId();
        String name = nameOf(target);
        return db.tx(c -> SliceStorage.set(c, id, name, amount, source, reason)).thenApply(r -> remember(id, r));
    }

    /** Перевод между игроками. Результат — баланс отправителя. */
    public CompletableFuture<SliceStorage.Result> transfer(Player from, OfflinePlayer to, long amount) {
        UUID fromId = from.getUniqueId();
        UUID toId = to.getUniqueId();
        String fromName = from.getName();
        String toName = nameOf(to);
        return db.tx(c -> {
            SliceStorage.Result out = SliceStorage.change(c, fromId, fromName, -amount, "pay", "to " + toName);
            if (out.ok()) {
                SliceStorage.Result in = SliceStorage.change(c, toId, toName, amount, "pay", "from " + fromName);
                if (cache.containsKey(toId)) {
                    cache.put(toId, in.balance());
                }
            }
            return out;
        }).thenApply(r -> remember(fromId, r));
    }

    public CompletableFuture<List<SliceStorage.TopEntry>> top(int limit) {
        return db.run(c -> SliceStorage.top(c, limit));
    }

    private SliceStorage.Result remember(UUID id, SliceStorage.Result r) {
        if (cache.containsKey(id) || Bukkit.getPlayer(id) != null) {
            cache.put(id, r.balance());
        }
        return r;
    }

    static String nameOf(OfflinePlayer p) {
        String n = p.getName();
        return n == null ? p.getUniqueId().toString() : n;
    }
}
