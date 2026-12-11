package fun.arbuzikland.auction.model;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Предмет на «складе» игрока: лот, который не купили вовремя, или снятый с продажи.
 * Игрок забирает его в меню «Просроченные».
 */
public final class StoredItem {

    public enum Reason { EXPIRED, CANCELLED, REMOVED_BY_ADMIN, UNDELIVERED }

    private final long id;
    private final UUID owner;
    private final ItemStack sample;
    private int amount;
    private final Reason reason;
    private final long storedAt;

    public StoredItem(long id, UUID owner, ItemStack sample, int amount, Reason reason, long storedAt) {
        this.id = id;
        this.owner = owner;
        this.sample = sample.asOne();
        this.amount = amount;
        this.reason = reason;
        this.storedAt = storedAt;
    }

    public long id() { return id; }
    public UUID owner() { return owner; }
    public ItemStack sample() { return sample.clone(); }
    public int amount() { return amount; }
    public Reason reason() { return reason; }
    public long storedAt() { return storedAt; }

    public void take(int n) {
        if (n <= 0 || n > amount) {
            throw new IllegalArgumentException("нельзя взять " + n + " из " + amount);
        }
        amount -= n;
    }
}
