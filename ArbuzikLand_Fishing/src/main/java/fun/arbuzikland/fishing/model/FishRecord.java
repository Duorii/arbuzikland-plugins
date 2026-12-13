package fun.arbuzikland.fishing.model;

import java.util.UUID;

/** Рекорд сервера по виду: самая тяжёлая пойманная особь. */
public record FishRecord(String fish, UUID uuid, String name, double length, double weight, long at) {}
