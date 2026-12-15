package fun.arbuzikland.auction.util;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Монеты через Vault (EssentialsX). Класс Vault трогаем только внутри {@link Bridge},
 * чтобы плагин хотя бы загрузился и честно сказал, что экономики нет.
 */
public final class Economy {

    private final JavaPlugin plugin;
    private Bridge bridge;

    public Economy(JavaPlugin plugin) {
        this.plugin = plugin;
        refresh();
        // EssentialsX регистрирует экономику позже нас: проверим ещё раз, когда сервер догрузится.
        Bukkit.getScheduler().runTask(plugin, this::refresh);
    }

    public void refresh() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            bridge = null;
            plugin.getLogger().warning("Vault не найден: аукцион не сможет брать и платить монеты.");
            return;
        }
        Bridge b = new Bridge();
        if (b.lookup()) {
            bridge = b;
        } else {
            bridge = null;
            plugin.getLogger().warning("Vault есть, но экономики нет (нужен EssentialsX): аукцион ждёт.");
        }
    }

    public boolean ready() {
        return CoreLink.coins() || bridge != null;
    }

    public double balance(OfflinePlayer p) {
        if (CoreLink.coins()) return CoreLink.balance(p.getUniqueId(), false);
        return bridge == null ? 0 : bridge.balance(p);
    }

    public boolean has(OfflinePlayer p, long amount) {
        if (CoreLink.coins()) return amount <= 0 || CoreLink.balance(p.getUniqueId(), false) >= amount;
        return bridge != null && bridge.balance(p) + 1e-6 >= amount;
    }

    public boolean withdraw(OfflinePlayer p, long amount) {
        return withdraw(p, amount, CoreLink.SOURCE);
    }

    /** reason — для журнала ядра (если ядро стоит). */
    public boolean withdraw(OfflinePlayer p, long amount, String reason) {
        if (CoreLink.coins()) return CoreLink.take(p.getUniqueId(), false, amount, reason);
        return bridge != null && bridge.withdraw(p, amount);
    }

    public boolean deposit(OfflinePlayer p, long amount) {
        return deposit(p, amount, CoreLink.SOURCE);
    }

    /** reason — для журнала ядра (если ядро стоит). */
    public boolean deposit(OfflinePlayer p, long amount, String reason) {
        if (CoreLink.coins()) return CoreLink.give(p.getUniqueId(), false, amount, reason);
        return bridge != null && bridge.deposit(p, amount);
    }

    private static final class Bridge {
        private net.milkbowl.vault.economy.Economy eco;

        boolean lookup() {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            eco = rsp == null ? null : rsp.getProvider();
            return eco != null;
        }

        double balance(OfflinePlayer p) {
            try {
                return eco.getBalance(p);
            } catch (RuntimeException e) {
                return 0;
            }
        }

        boolean withdraw(OfflinePlayer p, long amount) {
            if (amount == 0) {
                return true;
            }
            try {
                return eco.withdrawPlayer(p, amount).transactionSuccess();
            } catch (RuntimeException e) {
                return false;
            }
        }

        boolean deposit(OfflinePlayer p, long amount) {
            if (amount == 0) {
                return true;
            }
            try {
                return eco.depositPlayer(p, amount).transactionSuccess();
            } catch (RuntimeException e) {
                return false;
            }
        }
    }
}
