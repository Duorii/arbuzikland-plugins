package fun.arbuzikland.api.rank;

import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Донат-ранги. Поставщик — ArbuzikLand_Ranks. Все методы быстрые (кэш онлайн-игроков),
 * их можно звать из главного потока; для игроков не в сети вернётся ранг по умолчанию.
 */
public interface RanksApi {

    /** Вся лестница рангов снизу вверх. */
    List<RankInfo> ladder();

    /** Ранг по id из конфига. */
    Optional<RankInfo> byId(String id);

    /** Текущий ранг игрока (для игрока не в сети — ранг по умолчанию). */
    RankInfo rank(UUID player);

    /** До какого момента действует ранг; пусто — навсегда или ранг по умолчанию. */
    Optional<Instant> until(UUID player);

    /** Есть ли у игрока ранг не ниже указанного (по id). Неизвестный id — false. */
    default boolean atLeast(UUID player, String rankId) {
        return byId(rankId).map(r -> rank(player).atLeast(r)).orElse(false);
    }

    /** Роль игрока (персонал или медиа), если есть. */
    default Optional<RoleInfo> role(UUID player) {
        return Optional.empty();
    }

    /** Цвет ника, выбранный командой /цвет, {@code #RRGGBB}; null — обычный. */
    @Nullable String nameColor(UUID player);
}
