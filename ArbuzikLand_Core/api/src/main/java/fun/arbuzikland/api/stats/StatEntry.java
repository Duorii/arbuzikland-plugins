package fun.arbuzikland.api.stats;

import java.util.UUID;

/** Строчка топа: игрок, его последний известный ник и значение. */
public record StatEntry(UUID player, String name, long value) {}
