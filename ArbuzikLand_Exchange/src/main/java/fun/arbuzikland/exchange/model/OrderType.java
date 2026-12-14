package fun.arbuzikland.exchange.model;

/**
 * Вид заявки.
 * SELL — автор продаёт ломтики за монеты (его ломтики лежат в заявке, пока её не купят);
 * BUY  — автор покупает ломтики за монеты (его монеты лежат в заявке, пока ему не продадут).
 */
public enum OrderType {
    SELL("Продаёт ломтики", "Продаю ломтики", "продают"),
    BUY("Покупает ломтики", "Покупаю ломтики", "покупают");

    private final String title;
    private final String mine;
    private final String verb;

    OrderType(String title, String mine, String verb) {
        this.title = title;
        this.mine = mine;
        this.verb = verb;
    }

    public String title() { return title; }
    public String mine() { return mine; }
    public String verb() { return verb; }

    public OrderType other() {
        return this == SELL ? BUY : SELL;
    }
}
