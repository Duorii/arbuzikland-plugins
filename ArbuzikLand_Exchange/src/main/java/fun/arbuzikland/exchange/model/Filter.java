package fun.arbuzikland.exchange.model;

/**
 * Категория главного окна. Ломтики и монеты не смешиваются: в «Ломтиках» — заявки, где продают
 * ломтики (их можно купить за монеты), в «Монетах» — где продают монеты за ломтики (туда можно
 * продать свои ломтики).
 */
public enum Filter {
    SLICES("Ломтики", "продают ломтики за монеты", Side.SELL),
    COINS("Монеты", "продают монеты за ломтики", Side.BUY);

    private final String title;
    private final String about;
    private final Side side;

    Filter(String title, String about, Side side) {
        this.title = title;
        this.about = about;
        this.side = side;
    }

    public String title() { return title; }
    public String about() { return about; }
    public Side side() { return side; }

    public boolean test(Order o) {
        return o.side() == side;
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
