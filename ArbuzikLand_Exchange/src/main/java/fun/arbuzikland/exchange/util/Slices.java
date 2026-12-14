package fun.arbuzikland.exchange.util;

import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Ломтики (донат-валюта) живут в PlayerPoints. Классы PlayerPoints трогаем только внутри {@link Bridge},
 * чтобы без него плагин загрузился и честно сказал, что ломтиков нет.
 */
public final class Slices {

    private final JavaPlugin plugin;
    private boolean present;

    public Slices(JavaPlugin plugin) {
        this.plugin = plugin;
        refresh();
    }

    public void refresh() {
        present = Bukkit.getPluginManager().getPlugin("PlayerPoints") != null;
        if (!present) {
            plugin.getLogger().warning("PlayerPoints не найден: биржа не сможет двигать ломтики.");
        }
    }

    public boolean ready() {
        return present && Bridge.api() != null;
    }

    public long balance(UUID uuid) {
        if (!ready()) {
            return 0;
        }
        try {
            return Bridge.api().look(uuid);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public boolean take(UUID uuid, int amount) {
        if (amount == 0) {
            return true;
        }
        try {
            return ready() && Bridge.api().take(uuid, amount);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean give(UUID uuid, int amount) {
        if (amount == 0) {
            return true;
        }
        try {
            return ready() && Bridge.api().give(uuid, amount);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final class Bridge {
        static PlayerPointsAPI api() {
            PlayerPoints pp = PlayerPoints.getInstance();
            return pp == null ? null : pp.getAPI();
        }
    }
}
