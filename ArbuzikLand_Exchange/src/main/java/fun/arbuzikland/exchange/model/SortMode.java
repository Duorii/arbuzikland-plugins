package fun.arbuzikland.exchange.model;

import java.util.Comparator;

/** Сортировка заявок (как на аукционе: по дате и по цене). */
public enum SortMode {
    NEWEST("Сначала новые", Comparator.comparingLong(Order::createdAt).reversed()),
    OLDEST("Сначала старые", Comparator.comparingLong(Order::createdAt)),
    CHEAPEST("Сначала дешёвые", Comparator.comparingLong(Order::rate).thenComparing(Comparator.comparingLong(Order::createdAt).reversed())),
    PRICIEST("Сначала дорогие", Comparator.comparingLong(Order::rate).reversed().thenComparing(Comparator.comparingLong(Order::createdAt).reversed()));

    private final String title;
    private final Comparator<Order> comparator;

    SortMode(String title, Comparator<Order> comparator) {
        this.title = title;
        this.comparator = comparator;
    }

    public String title() { return title; }
    public Comparator<Order> comparator() { return comparator; }

    public SortMode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
