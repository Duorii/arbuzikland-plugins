package fun.arbuzikland.chat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Снимок игроков для асинхронного чата: где стоит, видит ли картинки мода, следит ли за локальным чатом.
 * Обновляется в главном потоке раз в полсекунды — сам чат Bukkit API не трогает.
 */
public final class PlayerCache {

    public record Snap(UUID world, double x, double y, double z, boolean glyphs, boolean spy) {
    }

    /** Канал, который регистрирует мод arbuzik-client вместе со шрифтом чата. */
    public static final String MOD_CHANNEL = "arbuzik:chat";

    private final ArbuzikChat plugin;
    private final Map<UUID, Snap> snaps = new ConcurrentHashMap<>();

    public PlayerCache(ArbuzikChat plugin) {
        this.plugin = plugin;
    }

    public void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
        snaps.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    public void refresh(Player p) {
        Location l = p.getLocation();
        boolean glyphs = switch (plugin.settings().glyphMode()) {
            case "always" -> true;
            case "never" -> false;
            default -> p.getListeningPluginChannels().contains(MOD_CHANNEL);
        };
        snaps.put(p.getUniqueId(), new Snap(l.getWorld().getUID(), l.getX(), l.getY(), l.getZ(), glyphs,
                p.hasPermission("arbuzik.chat.spy")));
    }

    public void remove(UUID id) {
        snaps.remove(id);
    }

    public Snap get(UUID id) {
        return snaps.get(id);
    }

    public boolean glyphs(UUID id) {
        Snap s = snaps.get(id);
        return s != null && s.glyphs();
    }

    public boolean near(UUID a, UUID b, double radius) {
        Snap sa = snaps.get(a), sb = snaps.get(b);
        if (sa == null || sb == null || !sa.world().equals(sb.world())) return false;
        double dx = sa.x() - sb.x(), dy = sa.y() - sb.y(), dz = sa.z() - sb.z();
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }
}
