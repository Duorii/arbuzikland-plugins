package fun.arbuzikland.exchange.model;

/**
 * Какая заявка.
 * <ul>
 *   <li>{@link #SELL} — владелец продаёт ломтики за монеты (ломтики лежат у биржи);</li>
 *   <li>{@link #BUY} — владелец покупает ломтики за монеты (монеты лежат у биржи).</li>
 * </ul>
 */
public enum Side {
    SELL("Продаёт ломтики", "Продаю ломтики"),
    BUY("Покупает ломтики", "Покупаю ломтики");

    private final String title;
    private final String mine;

    Side(String title, String mine) {
        this.title = title;
        this.mine = mine;
    }

    /** Как заявку видят другие: «Продаёт ломтики». */
    public String title() { return title; }

    /** Как её называет сам владелец: «Продаю ломтики». */
    public String mine() { return mine; }

    public Side other() {
        return this == SELL ? BUY : SELL;
    }
}
