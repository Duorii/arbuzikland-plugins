package fun.arbuzikland.api.moderation;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Состояние игрока для модерации. Поставщик — ArbuzikLand_Moderation. Только главный поток.
 * Без поставщика: ваниш — по метаданным {@code vanished} (SuperVanish/EssentialsX), остальное — false.
 */
public interface ModerationApi {

    /** Игрок в ванише (/spec): не показывать в TAB, топах «кто в сети», не считать онлайн. */
    boolean vanished(Player player);

    /** Игрок заморожен на проверке: не двигать, не телепортировать, не тегать боем. */
    boolean frozen(UUID player);

    /** Игроку запрещено писать в чат. */
    boolean muted(UUID player);
}
