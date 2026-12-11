package fun.arbuzikland.auction.model;

import java.util.Comparator;

/** Сортировка лотов. Переключается кнопкой по кругу. */
public enum SortMode {
    NEWEST("Сначала новые", Comparator.comparingLong(Lot::createdAt).reversed()),
    CHEAPEST("Сначала дешёвые", Comparator.comparingDouble(Lot::unitPrice).thenComparing(Comparator.comparingLong(Lot::createdAt).reversed())),
    EXPENSIVE("Сначала дорогие", Comparator.comparingDouble(Lot::unitPrice).reversed().thenComparing(Comparator.comparingLong(Lot::createdAt).reversed())),
    ENDING("Скоро закончатся", Comparator.comparingLong(Lot::expiresAt)),
    OLDEST("Сначала старые", Comparator.comparingLong(Lot::createdAt));

    private final String title;
    private final Comparator<Lot> comparator;

    SortMode(String title, Comparator<Lot> comparator) {
        this.title = title;
        this.comparator = comparator;
    }

    public String title() { return title; }
    public Comparator<Lot> comparator() { return comparator; }

    public SortMode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
