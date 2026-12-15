package fun.arbuzikland.exchange.util;

import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Ломтики живут в PlayerPoints. Биржа трогает их только у игроков онлайн (PlayerPoints держит
 * их в кэше — это быстро и в главном потоке); выплаты тем, кто не в сети, ждут их входа.
 * Классы PlayerPoints грузятся только в {@link Bridge}.
 */
public final class Slices {

    private final JavaPlugin plugin;
    private Bridge bridge;

    public Slices(JavaPlugin plugin) {
        this.plugin = plugin;
        refresh();
    }

    public void refresh() {
        if (Bukkit.getPluginManager().getPlugin("PlayerPoints") == null) {
            bridge = null;
            plugin.getLogger().warning("PlayerPoints не найден: ломтики на бирже не ходят.");
            return;
        }
        bridge = new Bridge();
    }

    public boolean ready() {
        if (CoreLink.slices()) return true;
        return bridge != null && bridge.api() != null;
    }

    public long balance(UUID id) {
        if (CoreLink.slices()) return CoreLink.balance(id, true);
        try {
            return ready() ? bridge.api().look(id) : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public boolean take(UUID id, int amount) {
        if (amount == 0) {
            return true;
        }
        if (CoreLink.slices()) return amount > 0 && CoreLink.take(id, true, amount, CoreLink.SOURCE);
        try {
            return ready() && amount > 0 && bridge.api().look(id) >= amount && bridge.api().take(id, amount);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean give(UUID id, int amount) {
        if (amount == 0) {
            return true;
        }
        if (CoreLink.slices()) return amount > 0 && CoreLink.give(id, true, amount, CoreLink.SOURCE);
        try {
            return ready() && amount > 0 && bridge.api().give(id, amount);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final class Bridge {
        PlayerPointsAPI api() {
            PlayerPoints pp = PlayerPoints.getInstance();
            return pp == null ? null : pp.getAPI();
        }
    }
}
