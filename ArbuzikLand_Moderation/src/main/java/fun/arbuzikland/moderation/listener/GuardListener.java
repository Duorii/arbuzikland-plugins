package fun.arbuzikland.moderation.listener;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.gui.CheckMenu;
import fun.arbuzikland.moderation.model.Punishment;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Locale;
import java.util.UUID;

/**
 * Всё, что не даёт нарушать: вход забаненных, чат замученных, заморозка на проверке.
 * Слушаем на LOWEST, чтобы отменить событие раньше остальных плагинов (чат ArbuzikLand_Chat
 * пропускает отменённые сообщения).
 */
public final class GuardListener implements Listener {

    private final ArbuzikModeration plugin;

    public GuardListener(ArbuzikModeration plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- бан

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        Punishment ban = plugin.punish().ban(e.getUniqueId());
        if (ban != null) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.punish().screen(ban));
        }
    }

    // ---------------------------------------------------------------- чат и команды

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (plugin.checks().frozen(id)) {
            // на проверке чат идёт только модератору
            e.setCancelled(true);
            String text = PlainTextComponentSerializer.plainText().serialize(e.message());
            Bukkit.getScheduler().runTask(plugin, () -> plugin.checks().fromTarget(p, text));
            return;
        }
        Punishment mute = plugin.punish().mute(id);
        if (mute != null) {
            e.setCancelled(true);
            p.sendMessage(plugin.punish().muteNotice(mute));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        String label = label(e.getMessage());
        if (plugin.checks().frozen(p.getUniqueId())) {
            if (!plugin.settings().checkAllowed().contains(label)) {
                e.setCancelled(true);
                p.sendActionBar(Component.text("Во время проверки команды недоступны", fun.arbuzikland.moderation.util.Text.BAD));
            }
            return;
        }
        Punishment mute = plugin.punish().mute(p.getUniqueId());
        if (mute != null && plugin.settings().muteBlocked().contains(label)) {
            e.setCancelled(true);
            p.sendMessage(plugin.punish().muteNotice(mute));
        }
    }

    /** «/Minecraft:MSG ник привет» → «msg». */
    static String label(String message) {
        String s = message.startsWith("/") ? message.substring(1) : message;
        int sp = s.indexOf(' ');
        if (sp >= 0) {
            s = s.substring(0, sp);
        }
        int colon = s.indexOf(':');
        if (colon >= 0) {
            s = s.substring(colon + 1);
        }
        return s.toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------- вход и выход

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.spec().onJoin(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        plugin.checks().onQuit(e.getPlayer());
        plugin.spec().onQuit(e.getPlayer());
    }

    // ---------------------------------------------------------------- заморозка

    private boolean frozen(Entity en) {
        return en instanceof Player p && plugin.checks().frozen(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!frozen(e.getPlayer())) {
            return;
        }
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            // головой крутить можно, двигаться — нет
            Location back = from.clone();
            back.setYaw(to.getYaw());
            back.setPitch(to.getPitch());
            e.setTo(back);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (frozen(e.getPlayer()) && e.getCause() != PlayerTeleportEvent.TeleportCause.PLUGIN
                && e.getCause() != PlayerTeleportEvent.TeleportCause.COMMAND) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (frozen(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) {
            d = shooter;
        }
        if (frozen(d)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (frozen(e.getTarget())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (frozen(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
            // клик по воздуху — удобный способ снова открыть окно проверки
            var c = plugin.checks().get(e.getPlayer().getUniqueId());
            if (c != null && !(e.getPlayer().getOpenInventory().getTopInventory().getHolder() instanceof CheckMenu)) {
                new CheckMenu(plugin, e.getPlayer(), c).open();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (frozen(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        // на проверке открывается только наше окно (сундуки, верстаки и т. п. — нет)
        if (frozen(e.getPlayer()) && !(e.getInventory().getHolder() instanceof CheckMenu)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (frozen(e.getWhoClicked()) && !(e.getView().getTopInventory().getHolder() instanceof CheckMenu)) {
            e.setCancelled(true);
        }
    }
}
