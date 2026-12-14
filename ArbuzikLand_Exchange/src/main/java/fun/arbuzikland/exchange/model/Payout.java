package fun.arbuzikland.exchange.model;

import java.util.UUID;

/**
 * Выплата, которая ждёт игрока: монеты и/или ломтики и строка «за что». Появляется, когда игрок
 * не в сети (продалась его заявка, истёк срок) или выплата не прошла. Выдаётся при входе.
 */
public record Payout(long id, UUID owner, long coins, int slices, String note, long at) {}
