package fun.arbuzikland.pvp;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Мирные зоны (регионы с pvp: deny): игрока в режиме боя от них отталкивает — убежать от драки
 * к себе в приват не получится. Внутри зоны урон между игроками и так запрещён (WorldGuard + DamageListener).
 */
public final class RegionGuard implements Listener {
    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(0xFF5A6E), 0.6f);
    private final ArbuzikPvP plugin;
    private final Map<UUID, Long> lastNotice = new HashMap<>();
    /** Последнее место игрока в режиме боя вне мирных зон — туда и возвращаем. */
    private final Map<UUID, Location> safe = new HashMap<>();
    private final Map<UUID, Long> lastWall = new HashMap<>();

    RegionGuard(ArbuzikPvP plugin) {
        this.plugin = plugin;
    }

    /** Должен ли игрок держаться подальше от мирных зон. */
    boolean keepOut(Player p) {
        if (p.hasPermission("arbuzik.pvp.bypass") || plugin.pvp().disabledIn(p.getWorld())) return false;
        return switch (plugin.settings().entryRule()) {
            case COMBAT -> plugin.combat().isTagged(p);
            case PVP_ON -> plugin.pvp().get(p).canFight();
            case OFF -> false;
        };
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom(), to = e.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) return;
        Player p = e.getPlayer();
        if (!keepOut(p)) {
            safe.remove(p.getUniqueId());
            return;
        }
        if (!plugin.regions().pvpDenied(to)) {
            safe.put(p.getUniqueId(), to.clone());
            return;
        }
        // Шаг в мирную зону. Возвращаем на последнее место снаружи: если клиент успел
        // проскочить на блок-другой (быстрый бег, лаг), «from» уже внутри и просто отменить шаг мало.
        Location back = safe.get(p.getUniqueId());
        if (back == null || !back.getWorld().equals(to.getWorld()) || back.distanceSquared(to) > 64) {
            if (plugin.regions().pvpDenied(from)) return; // попал внутрь не пешком (например, телепорт админа)
            back = from;
        }
        back = back.clone();
        back.setYaw(to.getYaw());
        back.setPitch(to.getPitch());
        e.setTo(back);
        Vector away = back.toVector().subtract(to.toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = p.getLocation().getDirection().multiply(-1).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = new Vector(1, 0, 0);
        away.normalize().multiply(plugin.settings().pushStrength()).setY(0.25);
        p.setVelocity(away);
        wall(p, back, to);
        notice(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        safe.remove(e.getPlayer().getUniqueId());
        lastWall.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    @SuppressWarnings("deprecation")
    public void onTeleport(PlayerTeleportEvent e) {
        PlayerTeleportEvent.TeleportCause c = e.getCause();
        if (c != PlayerTeleportEvent.TeleportCause.ENDER_PEARL && c != PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT) return;
        Player p = e.getPlayer();
        if (!keepOut(p)) return;
        if (plugin.regions().pvpDenied(e.getTo()) && !plugin.regions().pvpDenied(e.getFrom())) {
            e.setCancelled(true);
            notice(p);
        }
    }

    /** Тонкая красная «стенка» из частиц на границе, куда не пустило (только этому игроку). */
    private void wall(Player p, Location from, Location to) {
        long now = System.currentTimeMillis();
        Long last = lastWall.put(p.getUniqueId(), now);
        if (last != null && now - last < 400) return;
        int dx = Integer.signum(to.getBlockX() - from.getBlockX());
        int dz = Integer.signum(to.getBlockZ() - from.getBlockZ());
        if (dx == 0 && dz == 0) return;
        Location face = from.getBlock().getLocation().add(0.5 + dx * 1.1, 0, 0.5 + dz * 1.1);
        Vector side = new Vector(-dz, 0, dx).normalize();
        for (double s = -1.0; s <= 1.01; s += 0.5) {
            for (double h = 0.15; h <= 2.2; h += 0.5) {
                p.spawnParticle(Particle.DUST, face.clone().add(side.clone().multiply(s)).add(0, h, 0), 1, 0, 0, 0, 0, RED);
            }
        }
    }

    private void notice(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(p.getUniqueId());
        if (last != null && now - last < 1200) return;
        lastNotice.put(p.getUniqueId(), now);
        boolean combat = plugin.combat().isTagged(p);
        p.sendActionBar(combat
                ? Text.mm("<bad>✖</bad> <cream>В режиме боя в мирную зону нельзя — ещё <lamp><t></lamp>",
                    Placeholder.unparsed("t", Text.duration(plugin.combat().leftMs(p))))
                : Text.mm("<bad>✖</bad> <cream>С включённым PvP в мирную зону нельзя. Выключить: <lamp>/pvp off</lamp>"));
        p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.8f, 0.6f);
    }

    void cleanup() {
        long now = System.currentTimeMillis();
        lastNotice.values().removeIf(t -> now - t > 60_000);
    }
}
