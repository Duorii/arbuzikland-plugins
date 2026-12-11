package fun.arbuzikland.fishing.listener;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Книги рыбацких зачарований и редкие снасти — только в сундуках данжей и руин.
 * Когда на сервере появятся свои данжи, достаточно выдавать книги командой
 * {@code /рыбалка админ книга <игрок> <чара> <уровень>} из их наград.
 */
public final class DungeonLoot implements Listener {

    private static final Gear[] RARE_GEAR = {Gear.LINE_NETHERITE, Gear.HOOK_DIAMOND, Gear.BAIT_MAGIC};

    private final ArbuzikFishing plugin;

    public DungeonLoot(ArbuzikFishing plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLoot(LootGenerateEvent e) {
        if (e.getInventoryHolder() == null) {
            return;
        }
        String table = e.getLootTable().getKey().getKey();
        if (!table.startsWith("chests/")) {
            return;
        }
        double chance = 0;
        for (Map.Entry<String, Double> en : plugin.settings().dungeonChance().entrySet()) {
            if (table.contains(en.getKey())) {
                chance = Math.max(chance, en.getValue());
            }
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (chance <= 0 || rnd.nextDouble() >= chance) {
            return;
        }
        e.getLoot().add(roll(plugin, rnd));
    }

    public static ItemStack roll(ArbuzikFishing plugin, ThreadLocalRandom rnd) {
        if (rnd.nextDouble() < plugin.settings().rareGearChance()) {
            Gear g = RARE_GEAR[rnd.nextInt(RARE_GEAR.length)];
            return GearItems.gear(g, g == Gear.BAIT_MAGIC ? rnd.nextInt(4, 13) : 1, plugin.models());
        }
        FishEnchant[] all = FishEnchant.values();
        FishEnchant ench = all[rnd.nextInt(all.length)];
        // уровень I чаще всего, III — редкость
        double x = rnd.nextDouble();
        int level = x < 0.62 ? 1 : x < 0.9 ? 2 : 3;
        level = Math.min(level, ench.maxLevel());
        return GearItems.book(ench, level, plugin.models());
    }
}
