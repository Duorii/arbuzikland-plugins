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
    /** Ники онлайн (в нижнем регистре) → UUID, для упоминаний. */
    private final Map<String, UUID> names = new ConcurrentHashMap<>();
    private volatile java.util.regex.Pattern namePattern;

    public PlayerCache(ArbuzikChat plugin) {
        this.plugin = plugin;
    }

    public void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
        snaps.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        names.values().removeIf(id -> Bukkit.getPlayer(id) == null);
        rebuildPattern();
    }

    private void rebuildPattern() {
        if (names.isEmpty()) {
            namePattern = null;
            return;
        }
        StringBuilder b = new StringBuilder("(?<![A-Za-z0-9_])(");
        boolean first = true;
        // длинные ники раньше коротких, чтобы «Vova228» не съел «Vova»
        for (String n : names.keySet().stream().sorted((x, y) -> y.length() - x.length()).toList()) {
            if (!first) b.append('|');
            b.append(java.util.regex.Pattern.quote(n));
            first = false;
        }
        b.append(")(?![A-Za-z0-9_])");
        namePattern = java.util.regex.Pattern.compile(b.toString(), java.util.regex.Pattern.CASE_INSENSITIVE);
    }

    /** Регулярка «любой ник онлайн целым словом» (без учёта регистра) или null. */
    public java.util.regex.Pattern namePattern() {
        return namePattern;
    }

    public UUID byName(String name) {
        return names.get(name.toLowerCase(java.util.Locale.ROOT));
    }

    public void refresh(Player p) {
        if (names.put(p.getName().toLowerCase(java.util.Locale.ROOT), p.getUniqueId()) == null) rebuildPattern();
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
        if (names.values().remove(id)) rebuildPattern();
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
