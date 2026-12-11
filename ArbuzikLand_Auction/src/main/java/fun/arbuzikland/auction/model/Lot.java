package fun.arbuzikland.auction.model;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Лот на аукционе: один вид предмета (образец в 1 шт.) и сколько штук осталось.
 * Цена — за одну штуку, покупатель сам выбирает, сколько взять.
 * Меняется только в главном потоке.
 */
public final class Lot {

    private final long id;
    private final UUID seller;
    private final String sellerName;
    private final ItemStack sample;
    private int amount;
    private final long unitPrice;
    private final long createdAt;
    private final long expiresAt;

    public Lot(long id, UUID seller, String sellerName, ItemStack sample, int amount,
               long unitPrice, long createdAt, long expiresAt) {
        this.id = id;
        this.seller = seller;
        this.sellerName = sellerName;
        this.sample = sample.asOne();
        this.amount = amount;
        this.unitPrice = unitPrice;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public long id() { return id; }
    public UUID seller() { return seller; }
    public String sellerName() { return sellerName; }
    /** Копия образца (1 шт.), её можно менять. */
    public ItemStack sample() { return sample.clone(); }
    public int amount() { return amount; }
    public long unitPrice() { return unitPrice; }
    public long createdAt() { return createdAt; }
    public long expiresAt() { return expiresAt; }

    public long totalPrice() { return unitPrice * amount; }
    public boolean expired(long now) { return now >= expiresAt; }
    public int maxStack() { return sample.getMaxStackSize(); }

    public void take(int n) {
        if (n <= 0 || n > amount) {
            throw new IllegalArgumentException("нельзя взять " + n + " из " + amount);
        }
        amount -= n;
    }
}
