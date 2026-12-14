package fun.arbuzikland.exchange.model;

import java.util.UUID;

/**
 * Заявка на бирже. Курс — монет за 1 ломтик. {@code remaining} меняется при сделках,
 * остальное неизменно. Трогать только из главного потока.
 */
public final class Order {

    private final long id;
    private final UUID owner;
    private final String ownerName;
    private final Side side;
    private final long rate;
    private final int amount;
    private int remaining;
    private final long createdAt;
    private final long expiresAt;

    public Order(long id, UUID owner, String ownerName, Side side, long rate, int amount, int remaining,
                 long createdAt, long expiresAt) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.side = side;
        this.rate = rate;
        this.amount = amount;
        this.remaining = remaining;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public long id() { return id; }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public Side side() { return side; }
    public long rate() { return rate; }
    public int amount() { return amount; }
    public int remaining() { return remaining; }
    public long createdAt() { return createdAt; }
    public long expiresAt() { return expiresAt; }

    /** Сколько монет стоят {@code qty} ломтиков по курсу заявки. */
    public long cost(int qty) {
        return rate * qty;
    }

    public boolean expired(long now) {
        return now >= expiresAt;
    }

    void take(int qty) {
        remaining -= qty;
    }

    /** Уменьшить остаток после сделки (вызывает только сервис биржи). */
    public void filled(int qty) {
        if (qty <= 0 || qty > remaining) {
            throw new IllegalArgumentException("qty " + qty + " > remaining " + remaining);
        }
        take(qty);
    }
}
