package fun.arbuzikland.pvp;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.RespawnAnchor;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.projectiles.ProjectileSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Кто кого ударил. Игрок не может ранить игрока, если у любого из двоих PvP выключен
 * (или защита новичка), или кто-то из них стоит в мирной зоне. Считается всё, что игрок может
 * «подстроить»: удары, стрелы и трезубцы, зелья, огонь, кристаллы Края, динамит, взрыв кровати
 * в Незере и якоря возрождения в обычном мире, собаки-питомцы, крючок удочки.
 * Если игрок под защитой, «бесхозные» рукотворные взрывы (динамит без поджигателя и т. п.) его тоже не ранят.
 */
public final class DamageListener implements Listener {
    private static final long BLAST_MEMORY_MS = 4000;
    private static final long NOTICE_MS = 1500;

    private record Blast(UUID player, long at) {}

    private final ArbuzikPvP plugin;
    /** Кто последним ударил кристалл (на случай, если ядро не знает виновника). */
    private final Map<UUID, Blast> crystals = new HashMap<>();
    /** Кто «взорвал» кровать/якорь: координаты блока → игрок. */
    private final Map<String, Blast> blocks = new HashMap<>();
    private final Map<UUID, Long> lastNotice = new HashMap<>();

    DamageListener(ArbuzikPvP plugin) {
        this.plugin = plugin;
    }

    // ================================================================= кто виноват

    /** Игрок, стоящий за сущностью: сам игрок, стрелок, поджигатель динамита, хозяин собаки… */
    Player owner(Entity e) {
        for (int depth = 0; e != null && depth < 4; depth++) {
            if (e instanceof Player p) {
                return p.hasMetadata("NPC") ? null : p;
            }
            if (e instanceof Projectile pr) {
                ProjectileSource s = pr.getShooter();
                e = s instanceof Entity se ? se : null;
            } else if (e instanceof TNTPrimed tnt) {
                e = tnt.getSource();
            } else if (e instanceof AreaEffectCloud cloud) {
                ProjectileSource s = cloud.getSource();
                e = s instanceof Entity se ? se : null;
            } else if (e instanceof Tameable pet && pet.isTamed() && pet.getOwner() instanceof Player op) {
                return op;
            } else if (e instanceof EnderCrystal crystal) {
                Blast b = crystals.get(crystal.getUniqueId());
                return b != null && fresh(b) ? plugin.getServer().getPlayer(b.player()) : null;
            } else {
                return null;
            }
        }
        return null;
    }

    private static boolean fresh(Blast b) {
        return System.currentTimeMillis() - b.at() < BLAST_MEMORY_MS;
    }

    private static boolean manMade(Entity damager) {
        return damager instanceof TNTPrimed || damager instanceof ExplosiveMinecart || damager instanceof EnderCrystal;
    }

    /**
     * Можно ли attacker ранить victim. Сам себя — всегда можно.
     * @param notify сказать нападающему, почему нельзя
     */
    boolean allowed(Player attacker, Player victim, boolean notify) {
        if (attacker.equals(victim)) return true;
        if (plugin.pvp().disabledIn(victim.getWorld())) return true;
        PlayerData a = plugin.pvp().get(attacker), v = plugin.pvp().get(victim);
        String why = null;
        if (a.isProtected()) why = "У тебя <rind>защита новичка</rind> — ты не можешь бить игроков. Снять: <lamp>/pvp on</lamp>";
        else if (!a.pvp) why = "У тебя <rind>выключен PvP</rind>. Включить: <lamp>/pvp on</lamp>";
        else if (v.isProtected()) why = "<cream><n></cream> — новичок под защитой, не обижай!";
        else if (!v.pvp) why = "У <cream><n></cream> выключен PvP.";
        else if (plugin.regions().pvpDenied(victim.getLocation()) || plugin.regions().pvpDenied(attacker.getLocation())) {
            why = "Здесь <rind>мирная зона</rind> — PvP запрещён.";
        }
        if (plugin.settings().debug()) {
            plugin.getLogger().info("[debug] " + attacker.getName() + " -> " + victim.getName() + ": " + (why == null ? "можно" : why));
        }
        if (why == null) return true;
        if (notify) notice(attacker, why, victim.getName());
        return false;
    }

    private void notice(Player p, String text, String victimName) {
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(p.getUniqueId());
        if (last != null && now - last < NOTICE_MS) return;
        lastNotice.put(p.getUniqueId(), now);
        p.sendActionBar(Text.mm("<bad>✖</bad> <cream>" + text, Placeholder.unparsed("n", victimName)));
    }

    // ================================================================= урон

    /** debug: true в config.yml — в консоль пишется каждый удар игрока по игроку и решение. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void debugFirst(EntityDamageByEntityEvent e) {
        if (plugin.settings().debug() && e.getEntity() instanceof Player) {
            plugin.getLogger().info("[debug] до плагинов: " + (e.isCancelled() ? "уже отменён ядром" : "не отменён"));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void debug(EntityDamageByEntityEvent e) {
        if (plugin.settings().debug() && e.getEntity() instanceof Player) {
            plugin.getLogger().info("[debug] " + e.getDamager().getType() + " -> " + e.getEntity().getName()
                    + " урон " + e.getFinalDamage() + (e.isCancelled() ? " ОТМЕНЁН" : ""));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity victimEntity = e.getEntity();
        Entity damager = e.getDamager();
        Entity causing = e.getDamageSource().getCausingEntity();
        Player attacker = owner(causing != null ? causing : damager);
        if (attacker == null && causing != null && causing != damager) attacker = owner(damager);

        if (victimEntity instanceof EnderCrystal crystal) {
            // запоминаем, кто разбил кристалл (и цепочки: кристалл взорвал кристалл)
            if (attacker != null) crystals.put(crystal.getUniqueId(), new Blast(attacker.getUniqueId(), System.currentTimeMillis()));
            return;
        }
        if (!(victimEntity instanceof Player victim) || victim.hasMetadata("NPC")) return;
        if (plugin.bodies().isBody(victimEntity)) return;

        if (attacker == null) {
            // рукотворный взрыв без хозяина: тех, кто не участвует в PvP, не ранит
            if (manMade(damager) && !plugin.pvp().canFight(victim)) e.setCancelled(true);
            return;
        }
        if (attacker.equals(victim)) return;
        if (!allowed(attacker, victim, damager instanceof Player || damager instanceof Projectile)) {
            e.setCancelled(true);
            if (damager instanceof Projectile pr && !(pr instanceof ThrownPotion)) {
                pr.remove();
            }
            return;
        }
        plugin.combat().hit(attacker, victim);
    }

    /** Взрыв кровати в Незере/Крае и якоря возрождения в обычном мире. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDamage(EntityDamageByBlockEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) return;
        if (!(e.getEntity() instanceof Player victim) || victim.hasMetadata("NPC")) return;
        BlockState st = e.getDamagerBlockState();
        Player attacker = null;
        if (st != null) {
            Blast b = blocks.get(key(st.getLocation()));
            if (b != null && fresh(b)) attacker = plugin.getServer().getPlayer(b.player());
        }
        if (attacker == null) {
            if (!plugin.pvp().canFight(victim)) e.setCancelled(true);
            return;
        }
        if (attacker.equals(victim)) return;
        if (!allowed(attacker, victim, true)) {
            e.setCancelled(true);
            return;
        }
        plugin.combat().hit(attacker, victim);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        World w = b.getWorld();
        boolean blast = false;
        if (b.getBlockData() instanceof Bed bed && !w.isBedWorks()) {
            blast = true;
            // запомним обе половинки кровати
            Block other = bed.getPart() == Bed.Part.HEAD ? b.getRelative(bed.getFacing().getOppositeFace()) : b.getRelative(bed.getFacing());
            blocks.put(key(other.getLocation()), new Blast(e.getPlayer().getUniqueId(), System.currentTimeMillis()));
        } else if (b.getType() == Material.RESPAWN_ANCHOR && b.getBlockData() instanceof RespawnAnchor anchor
                && anchor.getCharges() > 0 && !w.isRespawnAnchorWorks()) {
            blast = true;
        }
        if (blast) {
            blocks.put(key(b.getLocation()), new Blast(e.getPlayer().getUniqueId(), System.currentTimeMillis()));
        }
    }

    private static String key(Location l) {
        return l.getWorld().getName() + ':' + l.getBlockX() + ':' + l.getBlockY() + ':' + l.getBlockZ();
    }

    /** Поджог (огненный меч, горящие стрелы). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombust(EntityCombustByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim) || victim.hasMetadata("NPC")) return;
        Player attacker = owner(e.getCombuster());
        if (attacker != null && !allowed(attacker, victim, false)) e.setCancelled(true);
    }

    /** Взрывные зелья: вредные эффекты не действуют на тех, кого бить нельзя. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent e) {
        ThrownPotion potion = e.getPotion();
        if (!(potion.getShooter() instanceof Player attacker)) return;
        if (!harmful(potion.getEffects())) return;
        for (LivingEntity le : e.getAffectedEntities()) {
            if (!(le instanceof Player victim) || victim.equals(attacker) || victim.hasMetadata("NPC")) continue;
            if (!allowed(attacker, victim, true)) {
                e.setIntensity(victim, 0);
            } else {
                plugin.combat().hit(attacker, victim);
            }
        }
    }

    /** Оседающие зелья (облака). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCloud(AreaEffectCloudApplyEvent e) {
        AreaEffectCloud cloud = e.getEntity();
        if (!(cloud.getSource() instanceof Player attacker)) return;
        List<PotionEffect> effects = new ArrayList<>(cloud.getCustomEffects());
        if (cloud.getBasePotionType() != null) effects.addAll(cloud.getBasePotionType().getPotionEffects());
        if (!harmful(effects)) return;
        e.getAffectedEntities().removeIf(le -> le instanceof Player victim && !victim.equals(attacker)
                && !victim.hasMetadata("NPC") && !allowed(attacker, victim, false));
    }

    private static boolean harmful(java.util.Collection<PotionEffect> effects) {
        for (PotionEffect pe : effects) {
            PotionEffectType t = pe.getType();
            if (t.getCategory() == PotionEffectTypeCategory.HARMFUL) return true;
        }
        return false;
    }

    /** Крючок удочки тоже тянет игрока — только по правилам PvP. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() == PlayerFishEvent.State.CAUGHT_ENTITY && e.getCaught() instanceof Player victim
                && !victim.hasMetadata("NPC") && !allowed(e.getPlayer(), victim, true)) {
            e.setCancelled(true);
        }
    }

    /** Раз в минуту чистим старые записи. */
    void cleanup() {
        crystals.values().removeIf(b -> !fresh(b));
        blocks.values().removeIf(b -> !fresh(b));
        long now = System.currentTimeMillis();
        lastNotice.values().removeIf(t -> now - t > 60_000);
    }
}
