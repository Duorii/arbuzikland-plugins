package fun.arbuzikland.fishing.fight;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.gui.Menu;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Все идущие подсечки: тик физики, шкала над хотбаром, полоса улова сверху, итог. */
public final class FightManager {

    private final ArbuzikFishing plugin;
    private final Map<UUID, Fight> fights = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Boolean> fancy = new HashMap<>();
    private BukkitTask task;

    public FightManager(ArbuzikFishing plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
        for (UUID id : Map.copyOf(fights).keySet()) {
            Player p = Bukkit.getPlayer(id);
            end(id, p, false);
        }
    }

    public boolean fighting(Player p) {
        return fights.containsKey(p.getUniqueId());
    }

    public void begin(Player p, FishHook hook, CaughtFish fish, RodData rod, int rodSlot, double zoneBonus, double hold) {
        Fight f = new Fight(p, hook, fish, rod, rodSlot, plugin.settings().fight(), zoneBonus, hold,
                rod.level(FishEnchant.CALM_WATER) > 0);
        fights.put(p.getUniqueId(), f);
        fancy.put(p.getUniqueId(), Menu.isFancy(plugin, p));
        BossBar bar = BossBar.bossBar(title(f), (float) f.progress, color(f), BossBar.Overlay.NOTCHED_10);
        bars.put(p.getUniqueId(), bar);
        p.showBossBar(bar);
        plugin.sound(p, Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.8f);
        p.sendActionBar(FightHud.render(f, fancy.get(p.getUniqueId())));
    }

    private static Component title(Fight f) {
        String hint = switch (f.fish.type().rarity()) {
            case COMMON -> "Что-то клюнуло";
            case UNCOMMON -> "Неплохая поклёвка";
            case RARE -> "Тянет сильно!";
            case EPIC -> "Ого, какая сила!";
            case LEGENDARY -> "Это что-то огромное!";
        };
        return Component.text()
                .append(Component.text(hint, f.fish.type().rarity().color()))
                .append(Component.text("  ·  держи ПКМ, чтобы поднимать зону", Text.MUTED))
                .build();
    }

    private static BossBar.Color color(Fight f) {
        return switch (f.fish.type().rarity()) {
            case COMMON -> BossBar.Color.WHITE;
            case UNCOMMON -> BossBar.Color.GREEN;
            case RARE -> BossBar.Color.BLUE;
            case EPIC -> BossBar.Color.PURPLE;
            case LEGENDARY -> BossBar.Color.YELLOW;
        };
    }

    /** ПКМ удочкой во время подсечки. */
    public void click(Player p) {
        Fight f = fights.get(p.getUniqueId());
        if (f != null) {
            f.click();
            p.playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.35f, 1.4f + (float) f.zone * 0.4f);
        }
    }

    public void quit(Player p) {
        end(p.getUniqueId(), p, false);
    }

    private void tick() {
        Iterator<Map.Entry<UUID, Fight>> it = fights.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Fight> e = it.next();
            Fight f = e.getValue();
            Player p = f.player;
            if (!p.isOnline() || !f.hook.isValid() || p.getInventory().getHeldItemSlot() != f.rodSlot
                    || !RodData.isRod(p.getInventory().getItemInMainHand())) {
                it.remove();
                cleanup(e.getKey(), p);
                if (p.isOnline()) {
                    fail(p, "Леска ослабла — рыба ушла.");
                }
                continue;
            }
            Fight.Result r = f.tick();
            if (f.ticks % 2 == 0 || r != Fight.Result.RUNNING) {
                p.sendActionBar(FightHud.render(f, fancy.getOrDefault(e.getKey(), false)));
                BossBar bar = bars.get(e.getKey());
                if (bar != null) {
                    bar.progress((float) Math.max(0, Math.min(1, f.progress)));
                }
            }
            if (f.ticks % 8 == 0) {
                f.hook.getWorld().spawnParticle(Particle.SPLASH, f.hook.getLocation(), 6, 0.2, 0.05, 0.2, 0.05);
            }
            if (r == Fight.Result.RUNNING) {
                continue;
            }
            it.remove();
            cleanup(e.getKey(), p);
            switch (r) {
                case CAUGHT -> success(p, f);
                case ESCAPED -> fail(p, f.fish.type().rarity().ordinal() >= 3
                        ? "Сорвалась... но ты видел, какая она была?!" : "Сорвалась! Бывает.");
                case TIMEOUT -> fail(p, "Рыба устала ждать и ушла на глубину.");
                default -> { }
            }
        }
    }

    private void cleanup(UUID id, Player p) {
        BossBar bar = bars.remove(id);
        fancy.remove(id);
        if (bar != null && p != null) {
            p.hideBossBar(bar);
        }
    }

    private void end(UUID id, Player p, boolean ok) {
        Fight f = fights.remove(id);
        cleanup(id, p);
        if (f != null && f.hook.isValid()) {
            f.hook.remove();
        }
    }

    private void success(Player p, Fight f) {
        f.hook.getWorld().spawnParticle(Particle.SPLASH, f.hook.getLocation(), 30, 0.3, 0.1, 0.3, 0.1);
        f.hook.remove();
        plugin.sound(p, Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.0f);
        plugin.catches().finish(p, f.fish, f.rodSlot);
    }

    private void fail(Player p, String why) {
        p.sendActionBar(Text.line(why, Text.BAD));
        plugin.sound(p, Sound.ENTITY_FISH_SWIM, 0.7f);
        ItemStack rod = p.getInventory().getItemInMainHand();
        if (RodData.isRod(rod)) {
            p.damageItemStack(EquipmentSlot.HAND, 1);
        }
    }
}
