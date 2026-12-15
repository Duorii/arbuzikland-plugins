package fun.arbuzikland.menu.util;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Монеты, ломтики и ранг игрока — без жёстких зависимостей. Vault и PlayerPoints вызываются через
 * отражение (меню работает и без них, просто покажет «—»), ранг читается из PDC игрока, который
 * пишет ArbuzikLand_Ranks ({@code arbuzikland:rank_name}, {@code arbuzikland:rank_color}).
 */
public final class Hooks {

    private static final NamespacedKey RANK_NAME = new NamespacedKey("arbuzikland", "rank_name");
    private static final NamespacedKey RANK_COLOR = new NamespacedKey("arbuzikland", "rank_color");

    private final Logger log;
    private Object economy;
    private Method balance;
    private Object pointsApi;
    private Method look;
    private boolean warned;

    public Hooks(Logger log) {
        this.log = log;
    }

    /** Найти Vault-экономику и API PlayerPoints (вызывать после загрузки всех плагинов). */
    public void connect() {
        economy = null;
        pointsApi = null;
        try {
            Plugin vault = Bukkit.getPluginManager().getPlugin("Vault");
            if (vault != null && vault.isEnabled()) {
                Class<?> type = Class.forName("net.milkbowl.vault.economy.Economy", true, vault.getClass().getClassLoader());
                RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(type);
                if (rsp != null) {
                    economy = rsp.getProvider();
                    balance = type.getMethod("getBalance", OfflinePlayer.class);
                }
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            log.warning("Vault найден, но экономику прочитать не вышло: " + e);
        }
        try {
            Plugin pp = Bukkit.getPluginManager().getPlugin("PlayerPoints");
            if (pp != null && pp.isEnabled()) {
                pointsApi = pp.getClass().getMethod("getAPI").invoke(pp);
                look = pointsApi.getClass().getMethod("look", UUID.class);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            log.warning("PlayerPoints найден, но ломтики прочитать не вышло: " + e);
        }
    }

    /** Монеты или -1, если экономики нет. */
    public long coins(Player p) {
        if (economy == null) {
            return -1;
        }
        try {
            return (long) Math.floor(((Number) balance.invoke(economy, p)).doubleValue());
        } catch (ReflectiveOperationException | RuntimeException e) {
            warnOnce(e);
            return -1;
        }
    }

    /** Ломтики или -1, если PlayerPoints нет. */
    public long slices(Player p) {
        if (pointsApi == null) {
            return -1;
        }
        try {
            return ((Number) look.invoke(pointsApi, p.getUniqueId())).longValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            warnOnce(e);
            return -1;
        }
    }

    public String rankName(Player p) {
        String name = p.getPersistentDataContainer().get(RANK_NAME, PersistentDataType.STRING);
        return name == null || name.isBlank() ? "Крестьянин" : name;
    }

    /** Цвет ранга «#RRGGBB» или null. */
    public String rankColor(Player p) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        String c = pdc.get(RANK_COLOR, PersistentDataType.STRING);
        return c != null && c.matches("#[0-9A-Fa-f]{6}") ? c : null;
    }

    private void warnOnce(Exception e) {
        if (!warned) {
            warned = true;
            log.warning("Не удалось прочитать баланс игрока: " + e);
        }
    }
}
