package fun.arbuzikland.hud.slices;

import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.black_ixx.playerpoints.models.SortedPlayer;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ломтики живут в PlayerPoints (донат-валюта, хранится вне мира и переживает вайп).
 * Этот класс — тонкий мостик к его API. Если PlayerPoints не установлен, ломтиков просто нет.
 * Методы, кроме {@link #lookOnline}, могут ходить в базу PlayerPoints — вызывать их не в главном потоке.
 */
public final class SlicesHook {

    public record TopEntry(String name, long amount) {
    }

    private final JavaPlugin plugin;
    private Bridge bridge;

    public SlicesHook(JavaPlugin plugin) {
        this.plugin = plugin;
        refresh();
    }

    public void refresh() {
        if (Bukkit.getPluginManager().getPlugin("PlayerPoints") == null) {
            bridge = null;
            plugin.getLogger().warning("PlayerPoints не найден: ломтики показываться не будут.");
            return;
        }
        bridge = new Bridge();
    }

    public boolean available() {
        return bridge != null && bridge.api() != null;
    }

    /** Баланс онлайн-игрока (PlayerPoints держит их в кэше). -1 — недоступно. */
    public long lookOnline(UUID uuid) {
        return available() ? bridge.api().look(uuid) : -1;
    }

    public long look(UUID uuid) {
        return available() ? bridge.api().look(uuid) : 0;
    }

    public boolean give(UUID uuid, int amount) {
        return available() && bridge.api().give(uuid, amount);
    }

    public boolean take(UUID uuid, int amount) {
        return available() && bridge.api().take(uuid, amount);
    }

    public boolean set(UUID uuid, int amount) {
        return available() && bridge.api().set(uuid, amount);
    }

    public boolean pay(UUID from, UUID to, int amount) {
        return available() && bridge.api().pay(from, to, amount);
    }

    public List<TopEntry> top(int limit) {
        List<TopEntry> out = new ArrayList<>();
        if (!available()) {
            return out;
        }
        for (SortedPlayer p : bridge.api().getTopSortedPoints(limit)) {
            String name = p.getUsername();
            if (name == null || name.isBlank() || name.equalsIgnoreCase("Unknown")) {
                String bukkit = Bukkit.getOfflinePlayer(p.getUniqueId()).getName();
                name = bukkit != null ? bukkit : "?";
            }
            out.add(new TopEntry(name, p.getPoints()));
        }
        return out;
    }

    /** Классы PlayerPoints грузятся только здесь и только если плагин установлен. */
    private static final class Bridge {
        PlayerPointsAPI api() {
            PlayerPoints pp = PlayerPoints.getInstance();
            return pp == null ? null : pp.getAPI();
        }
    }
}
