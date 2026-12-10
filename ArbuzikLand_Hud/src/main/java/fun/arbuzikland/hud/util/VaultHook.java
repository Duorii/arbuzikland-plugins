package fun.arbuzikland.hud.util;

import net.milkbowl.vault.chat.Chat;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Мостик к Vault: монеты (EssentialsX), группа и префикс (LuckPerms).
 * Если Vault нет, всё тихо возвращает значения по умолчанию.
 */
public final class VaultHook {

    private final JavaPlugin plugin;
    private Bridge bridge;

    public VaultHook(JavaPlugin plugin) {
        this.plugin = plugin;
        refresh();
        // Экономика и права регистрируются позже нас: проверим ещё раз, когда сервер догрузится.
        Bukkit.getScheduler().runTask(plugin, this::refresh);
    }

    public void refresh() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            bridge = null;
            return;
        }
        bridge = new Bridge();
        bridge.lookup();
        if (bridge.economy == null) {
            plugin.getLogger().warning("Vault есть, но экономики нет: монеты будут показаны как 0.");
        }
    }

    public double balance(Player player) {
        return bridge == null ? 0 : bridge.balance(player);
    }

    public String primaryGroup(Player player) {
        return bridge == null ? "default" : bridge.group(player);
    }

    /** Префикс из LuckPerms в «&»-формате, или пустая строка. */
    public String prefix(Player player) {
        return bridge == null ? "" : bridge.prefix(player);
    }

    /** Всё, что знает о Vault, живёт здесь: класс грузится, только если Vault установлен. */
    private static final class Bridge {
        Economy economy;
        Permission permission;
        Chat chat;

        void lookup() {
            economy = service(Economy.class);
            permission = service(Permission.class);
            chat = service(Chat.class);
        }

        private static <T> T service(Class<T> type) {
            RegisteredServiceProvider<T> rsp = Bukkit.getServicesManager().getRegistration(type);
            return rsp == null ? null : rsp.getProvider();
        }

        double balance(Player player) {
            if (economy == null) {
                return 0;
            }
            try {
                return economy.getBalance(player);
            } catch (RuntimeException e) {
                return 0;
            }
        }

        String group(Player player) {
            if (permission == null || !permission.hasGroupSupport()) {
                return "default";
            }
            try {
                String g = permission.getPrimaryGroup(player);
                return g == null ? "default" : g.toLowerCase(java.util.Locale.ROOT);
            } catch (RuntimeException e) {
                return "default";
            }
        }

        String prefix(Player player) {
            if (chat == null) {
                return "";
            }
            try {
                String p = chat.getPlayerPrefix(player);
                return p == null ? "" : p;
            } catch (RuntimeException e) {
                return "";
            }
        }
    }
}
