package fun.arbuzikland.exchange.model;

import java.util.Comparator;

/** Сортировка заявок: по дате и по курсу. */
public enum SortMode {
    NEWEST("Сначала новые", Comparator.comparingLong(Order::createdAt).reversed()),
    OLDEST("Сначала старые", Comparator.comparingLong(Order::createdAt)),
    CHEAPEST("Курс: дешевле", Comparator.comparingLong(Order::rate).thenComparing(Comparator.comparingLong(Order::createdAt))),
    PRICIEST("Курс: дороже", Comparator.comparingLong(Order::rate).reversed().thenComparing(Comparator.comparingLong(Order::createdAt))),
    BIGGEST("Больше ломтиков", Comparator.comparingInt(Order::remaining).reversed().thenComparing(Comparator.comparingLong(Order::createdAt))),
    ENDING("Скоро закончатся", Comparator.comparingLong(Order::expiresAt));

    private final String title;
    private final Comparator<Order> comparator;

    SortMode(String title, Comparator<Order> comparator) {
        this.title = title;
        this.comparator = comparator;
    }

    public String title() { return title; }
    public Comparator<Order> comparator() { return comparator; }

    public SortMode next() {
        SortMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public SortMode prev() {
        SortMode[] all = values();
        return all[(ordinal() + all.length - 1) % all.length];
    }
}
