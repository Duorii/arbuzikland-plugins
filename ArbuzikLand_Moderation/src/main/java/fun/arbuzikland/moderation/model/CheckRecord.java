package fun.arbuzikland.moderation.model;

import java.util.UUID;

/** Запись о проверке из базы (для /check log). */
public record CheckRecord(long id, UUID target, String targetName, String staffName, long startedAt, long endedAt,
                          String code, CheckResult result) {}
