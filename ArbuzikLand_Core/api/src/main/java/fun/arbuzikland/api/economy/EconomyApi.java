package fun.arbuzikland.api.economy;

import java.util.UUID;

/**
 * Кошелёк игрока: монеты и ломтики в одном месте. Поставщик — ArbuzikLand_Core
 * (поверх Vault и PlayerPoints). Каждое списание и начисление пишется в журнал и
 * вызывает {@link fun.arbuzikland.api.event.BalanceChangeEvent}.
 *
 * <p>Звать из главного потока. Ломтики игроков не в сети PlayerPoints читает из базы —
 * для них лучше подождать входа.</p>
 */
public interface EconomyApi {

    /** Подключена ли валюта (есть Vault с экономикой / PlayerPoints). */
    boolean ready(Currency currency);

    /** Баланс (монеты округляются вниз). */
    long balance(UUID player, Currency currency);

    default boolean has(UUID player, Currency currency, long amount) {
        return amount <= 0 || balance(player, currency) >= amount;
    }

    /**
     * Списать. {@code amount = 0} — всегда успех.
     *
     * @param reason коротко, для журнала: «аукцион: покупка лота 12»
     * @return false — не хватает денег, валюта не подключена или amount &lt; 0
     */
    boolean take(UUID player, Currency currency, long amount, String reason);

    /** Начислить. */
    boolean give(UUID player, Currency currency, long amount, String reason);

    /** Перевести от одного игрока другому: или всё, или ничего. */
    default boolean transfer(UUID from, UUID to, Currency currency, long amount, String reason) {
        if (!take(from, currency, amount, reason)) return false;
        if (give(to, currency, amount, reason)) return true;
        give(from, currency, amount, reason + " (возврат)");
        return false;
    }
}
