package fun.arbuzikland.exchange.model;

/** Какие заявки показывать в главном окне. */
public enum Filter {
    ALL("Все заявки", null),
    SELL("Продают ломтики", Side.SELL),
    BUY("Покупают ломтики", Side.BUY);

    private final String title;
    private final Side side;

    Filter(String title, Side side) {
        this.title = title;
        this.side = side;
    }

    public String title() { return title; }

    public boolean test(Order o) {
        return side == null || o.side() == side;
    }

    public Filter next() {
        Filter[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public Filter prev() {
        Filter[] all = values();
        return all[(ordinal() + all.length - 1) % all.length];
    }
}
