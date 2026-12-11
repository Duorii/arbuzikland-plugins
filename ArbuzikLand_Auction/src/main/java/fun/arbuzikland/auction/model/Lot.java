package fun.arbuzikland.auction.model;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Лот на аукционе: один вид предмета (образец в 1 шт.), сколько штук осталось
 * и сколько стоит весь остаток. Продавец назначает цену за всё, что выставил;
 * часть стоит пропорционально (2 дуба за 400 — один за 200).
 * Лот «целиком» ({@link #whole()}) продаётся только весь сразу.
 * Меняется только в главном потоке.
 */
public final class Lot {

    private final long id;
    private final UUID seller;
    private final String sellerName;
    private final ItemStack sample;
    private int amount;
    private long price;
    private final boolean whole;
    private final long createdAt;
    private final long expiresAt;

    public Lot(long id, UUID seller, String sellerName, ItemStack sample, int amount,
               long price, boolean whole, long createdAt, long expiresAt) {
        this.id = id;
        this.seller = seller;
        this.sellerName = sellerName;
        this.sample = sample.asOne();
        this.amount = amount;
        this.price = price;
        this.whole = whole;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public long id() { return id; }
    public UUID seller() { return seller; }
    public String sellerName() { return sellerName; }
    /** Копия образца (1 шт.), её можно менять. */
    public ItemStack sample() { return sample.clone(); }
    public int amount() { return amount; }
    /** Цена всего остатка. */
    public long totalPrice() { return price; }
    public boolean whole() { return whole; }
    public long createdAt() { return createdAt; }
    public long expiresAt() { return expiresAt; }

    /** Цена одной штуки (для показа и сортировки). */
    public double unitPrice() { return amount <= 0 ? price : (double) price / amount; }

    /** Сколько стоят n штук: доля от цены остатка, последние штуки забирают ровно остаток. */
    public long costOf(int n) {
        if (n <= 0) {
            return 0;
        }
        if (n >= amount) {
            return price;
        }
        long cost = Math.round((double) price * n / amount);
        return Math.max(1, Math.min(price, cost));
    }

    /** Наименьшее количество, которое можно купить. */
    public int minQty() { return whole ? amount : 1; }

    public boolean expired(long now) { return now >= expiresAt; }
    public int maxStack() { return sample.getMaxStackSize(); }

    /** Забрать n штук, вернуть их цену. */
    public long take(int n) {
        if (n <= 0 || n > amount || (whole && n != amount)) {
            throw new IllegalArgumentException("нельзя взять " + n + " из " + amount);
        }
        long cost = costOf(n);
        amount -= n;
        price -= cost;
        return cost;
    }
}
