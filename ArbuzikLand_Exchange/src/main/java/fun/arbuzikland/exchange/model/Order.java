package fun.arbuzikland.exchange.model;

import java.util.UUID;

/**
 * Заявка на бирже. {@code rate} — монет за 1 ломтик, {@code left} — сколько ломтиков ещё доступно
 * (у SELL столько ломтиков лежит в заявке, у BUY в заявке лежит left × rate монет).
 */
public final class Order {

    private final long id;
    private final UUID owner;
    private final String ownerName;
    private final OrderType type;
    private final long rate;
    private final int total;
    private int left;
    private final long createdAt;
    private final long expiresAt;

    public Order(long id, UUID owner, String ownerName, OrderType type, long rate, int total, int left,
                 long createdAt, long expiresAt) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.type = type;
        this.rate = rate;
        this.total = total;
        this.left = left;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public long id() { return id; }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public OrderType type() { return type; }
    public long rate() { return rate; }
    public int total() { return total; }
    public int left() { return left; }
    public void left(int v) { this.left = v; }
    public long createdAt() { return createdAt; }
    public long expiresAt() { return expiresAt; }

    public long cost(int qty) {
        return rate * (long) qty;
    }

    public boolean expired(long now) {
        return now >= expiresAt;
    }
}
