package fun.arbuzikland.api.event;

import fun.arbuzikland.api.economy.Currency;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Баланс изменился через {@link fun.arbuzikland.api.economy.EconomyApi} (уже после изменения).
 * Переводы мимо ядра (/pay EssentialsX, /points) сюда не попадают. Главный поток.
 */
public final class BalanceChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID player;
    private final Currency currency;
    private final long delta;
    private final long balance;
    private final String reason;

    public BalanceChangeEvent(@NotNull UUID player, @NotNull Currency currency, long delta, long balance, @NotNull String reason) {
        this.player = player;
        this.currency = currency;
        this.delta = delta;
        this.balance = balance;
        this.reason = reason;
    }

    public @NotNull UUID player() { return player; }
    public @NotNull Currency currency() { return currency; }
    /** Сколько прибавилось (отрицательное — списание). */
    public long delta() { return delta; }
    /** Баланс после изменения. */
    public long balance() { return balance; }
    public @NotNull String reason() { return reason; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
