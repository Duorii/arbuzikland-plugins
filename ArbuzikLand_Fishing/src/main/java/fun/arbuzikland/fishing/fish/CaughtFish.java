package fun.arbuzikland.fishing.fish;

import fun.arbuzikland.fishing.model.FishType;
import fun.arbuzikland.fishing.model.Water;

/** Конкретная пойманная особь. {@code price} — цена без бонуса «Торговца» (он считается при продаже). */
public record CaughtFish(FishType type, double length, double weight, long price, String catcher, long at, Water water,
                         boolean trophy) {}
