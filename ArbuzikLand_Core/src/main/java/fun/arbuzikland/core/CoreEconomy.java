package fun.arbuzikland.core;

import fun.arbuzikland.api.economy.Currency;
import fun.arbuzikland.api.economy.EconomyApi;
import fun.arbuzikland.api.event.BalanceChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.sql.PreparedStatement;
import java.util.UUID;

/**
 * Монеты — Vault (EssentialsX), ломтики — PlayerPoints. Классы Vault и PlayerPoints трогаем только
 * во вложенных мостах: без этих плагинов ядро всё равно грузится, просто валюта «не готова».
 */
final class CoreEconomy implements EconomyApi {

    private final Plugin plugin;
    private final Database db;
    private volatile boolean journal;
    private VaultBridge vault;
    private PointsBridge points;

    CoreEconomy(Plugin plugin, Database db, boolean journal) {
        this.plugin = plugin;
        this.db = db;
        this.journal = journal;
    }

    void journal(boolean on) {
        this.journal = on;
    }

    /** Найти Vault-экономику и PlayerPoints. EssentialsX регистрируется позже нас — зовём ещё раз через тик. */
    void hook() {
        vault = null;
        if (Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            try {
                VaultBridge b = new VaultBridge();
                if (b.lookup()) vault = b;
            } catch (Throwable t) {
                plugin.getLogger().warning("Vault есть, но подключиться не вышло: " + t);
            }
        }
        points = null;
        if (Bukkit.getPluginManager().isPluginEnabled("PlayerPoints")) {
            try {
                PointsBridge b = new PointsBridge();
                if (b.ok()) points = b;
            } catch (Throwable t) {
                plugin.getLogger().warning("PlayerPoints есть, но подключиться не вышло: " + t);
            }
        }
    }

    @Override
    public boolean ready(Currency currency) {
        return switch (currency) {
            case COINS -> vault != null;
            case SLICES -> points != null;
        };
    }

    @Override
    public long balance(UUID player, Currency currency) {
        try {
            return switch (currency) {
                case COINS -> vault == null ? 0 : (long) Math.floor(vault.balance(Bukkit.getOfflinePlayer(player)) + 1e-6);
                case SLICES -> points == null ? 0 : points.look(player);
            };
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Override
    public boolean take(UUID player, Currency currency, long amount, String reason) {
        if (amount < 0) return false;
        if (amount == 0) return true;
        boolean ok;
        try {
            ok = switch (currency) {
                case COINS -> vault != null && vault.withdraw(Bukkit.getOfflinePlayer(player), amount);
                case SLICES -> points != null && amount <= Integer.MAX_VALUE
                        && points.look(player) >= amount && points.take(player, (int) amount);
            };
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Списание " + amount + " " + currency + " у " + player + " упало: " + e);
            ok = false;
        }
        if (ok) changed(player, currency, -amount, reason);
        return ok;
    }

    @Override
    public boolean give(UUID player, Currency currency, long amount, String reason) {
        if (amount < 0) return false;
        if (amount == 0) return true;
        boolean ok;
        try {
            ok = switch (currency) {
                case COINS -> vault != null && vault.deposit(Bukkit.getOfflinePlayer(player), amount);
                case SLICES -> points != null && amount <= Integer.MAX_VALUE && points.give(player, (int) amount);
            };
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Начисление " + amount + " " + currency + " игроку " + player + " упало: " + e);
            ok = false;
        }
        if (ok) changed(player, currency, amount, reason);
        return ok;
    }

    private void changed(UUID player, Currency currency, long delta, String reason) {
        String why = reason == null || reason.isBlank() ? "?" : reason;
        long balance = balance(player, currency);
        if (journal) {
            long now = System.currentTimeMillis();
            db.run(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO economy_log (ts, uuid, currency, delta, balance, reason) VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setLong(1, now);
                    ps.setString(2, player.toString());
                    ps.setString(3, currency.name());
                    ps.setLong(4, delta);
                    ps.setLong(5, balance);
                    ps.setString(6, why.length() > 200 ? why.substring(0, 200) : why);
                    ps.executeUpdate();
                }
                return null;
            });
        }
        BalanceChangeEvent event = new BalanceChangeEvent(player, currency, delta, balance, why);
        if (Bukkit.isPrimaryThread()) {
            Bukkit.getPluginManager().callEvent(event);
        } else if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, () -> Bukkit.getPluginManager().callEvent(event));
        }
    }

    // ================================================================= мосты

    private static final class VaultBridge {
        private net.milkbowl.vault.economy.Economy eco;

        boolean lookup() {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            eco = rsp == null ? null : rsp.getProvider();
            return eco != null;
        }

        double balance(OfflinePlayer p) {
            return eco.getBalance(p);
        }

        boolean withdraw(OfflinePlayer p, long amount) {
            if (eco.getBalance(p) + 1e-6 < amount) return false;
            return eco.withdrawPlayer(p, amount).transactionSuccess();
        }

        boolean deposit(OfflinePlayer p, long amount) {
            return eco.depositPlayer(p, amount).transactionSuccess();
        }
    }

    private static final class PointsBridge {
        private org.black_ixx.playerpoints.PlayerPointsAPI api() {
            org.black_ixx.playerpoints.PlayerPoints pp = org.black_ixx.playerpoints.PlayerPoints.getInstance();
            return pp == null ? null : pp.getAPI();
        }

        boolean ok() {
            return api() != null;
        }

        long look(UUID id) {
            return api().look(id);
        }

        boolean take(UUID id, int amount) {
            return api().take(id, amount);
        }

        boolean give(UUID id, int amount) {
            return api().give(id, amount);
        }
    }
}
