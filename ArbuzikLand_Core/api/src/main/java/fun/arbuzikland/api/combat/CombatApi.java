package fun.arbuzikland.api.combat;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Бой и личный PvP. Поставщик — ArbuzikLand_PvP. Только из главного потока.
 */
public interface CombatApi {

    /** Игрок сейчас в режиме боя (после удара по игроку или от игрока). */
    boolean inCombat(UUID player);

    /** Сколько ещё длится режим боя, мс; 0 — не в бою. */
    long combatLeftMs(UUID player);

    /** С кем игрок дерётся (последний противник), если в бою. */
    @Nullable UUID opponent(UUID player);

    /** Включён ли у игрока личный PvP (и не действует ли защита новичка). */
    boolean pvpEnabled(UUID player);

    /** Действует ли защита новичка. */
    boolean newbieProtected(UUID player);

    /** Сколько осталось защиты новичка (онлайн-время), мс. */
    long protectionLeftMs(UUID player);

    /** Можно ли этому игроку сейчас драться с другими (учитывает миры без личного PvP). */
    boolean canFight(Player player);
}
