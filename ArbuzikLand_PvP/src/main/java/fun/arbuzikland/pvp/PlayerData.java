package fun.arbuzikland.pvp;

import java.util.UUID;

/** PvP-состояние одного игрока. Меняется только в главном потоке, в базу уходит копией. */
public final class PlayerData {
    public final UUID id;
    public volatile String name;
    /** Выбор игрока: включён ли PvP (действует, когда кончилась защита новичка). */
    public volatile boolean pvp;
    /** Сколько ещё онлайн-времени длится защита новичка, мс. 0 — защиты нет. */
    public volatile long protectLeftMs;
    /** Когда игрок последний раз переключал /pvp, мс эпохи (для отката). */
    public volatile long lastToggleMs;
    public volatile long firstJoinMs;
    /** Сколько раз сбегал из боя и рассыпался. */
    public volatile int escapes;
    /** Когда игрок впервые написал /pvp on под защитой — ждём подтверждения. */
    public transient long confirmUntil;

    public PlayerData(UUID id, String name, boolean pvp, long protectLeftMs, long lastToggleMs, long firstJoinMs, int escapes) {
        this.id = id;
        this.name = name;
        this.pvp = pvp;
        this.protectLeftMs = protectLeftMs;
        this.lastToggleMs = lastToggleMs;
        this.firstJoinMs = firstJoinMs;
        this.escapes = escapes;
    }

    public boolean isProtected() {
        return protectLeftMs > 0;
    }

    /** Может ли игрок сейчас драться с другими игроками. */
    public boolean canFight() {
        return !isProtected() && pvp;
    }

    PlayerData copy() {
        return new PlayerData(id, name, pvp, protectLeftMs, lastToggleMs, firstJoinMs, escapes);
    }
}
