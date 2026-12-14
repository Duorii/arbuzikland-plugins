package fun.arbuzikland.exchange.model;

/** Какие заявки показывать в главном окне. */
public enum Filter {
    ALL("Все заявки", null),
    SELL("Продают ломтики", OrderType.SELL),
    BUY("Покупают ломтики", OrderType.BUY);

    private final String title;
    private final OrderType type;

    Filter(String title, OrderType type) {
        this.title = title;
        this.type = type;
    }

    public String title() { return title; }

    public boolean test(Order o) {
        return type == null || o.type() == type;
    }

    public Filter next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
