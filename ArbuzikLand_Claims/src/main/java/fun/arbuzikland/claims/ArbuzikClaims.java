package fun.arbuzikland.claims;

import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.espi.protectionstones.PSGroupRegion;
import dev.espi.protectionstones.PSPlayer;
import dev.espi.protectionstones.PSProtectBlock;
import dev.espi.protectionstones.PSRegion;
import dev.espi.protectionstones.ProtectionStones;
import dev.espi.protectionstones.event.PSCreateEvent;
import dev.espi.protectionstones.event.PSRemoveEvent;
import dev.espi.protectionstones.utils.LimitUtil;
import dev.espi.protectionstones.utils.UUIDCache;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Дополнение к ProtectionStones: изумрудные приваты, рисованное меню /приват (участники,
 * совладельцы, PvP, границы, название) и надпись над хотбаром при входе в чужой приват и выходе из него.
 */
public final class ArbuzikClaims extends JavaPlugin implements Listener {
    private static final Particle.DustOptions EDGE = new Particle.DustOptions(Color.fromRGB(0x5FD08A), 1.1f);
    private static final Particle.DustOptions CORNER = new Particle.DustOptions(Color.fromRGB(0xFFC46B), 1.4f);

    private final Map<UUID, RegionRef> currentRegions = new HashMap<>();
    private final Set<UUID> showBounds = new HashSet<>();
    private ClaimBlocks blocks;
    private ClaimsDb db;
    private Dialogs dialogs;

    @Override
    public void onEnable() {
        blocks = new ClaimBlocks(this);
        try {
            blocks.register();
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Не удалось подготовить блоки привата.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        db = new ClaimsDb(getLogger());
        try {
            getDataFolder().mkdirs();
            db.open(new File(getDataFolder(), "claims.db"));
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Не удалось открыть claims.db.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        dialogs = new Dialogs(this);
        getServer().getPluginManager().registerEvents(blocks, this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::updateRegions, 1, 10);
        CoreLink.init(this);
    }

    @Override
    public void onDisable() {
        if (blocks != null) {
            blocks.unregister();
        }
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof ClaimMenu) {
                player.closeInventory();
            }
        }
        currentRegions.clear();
        showBounds.clear();
        if (db != null) db.close();
    }

    ClaimsDb db() {
        return db;
    }

    Dialogs dialogs() {
        return dialogs;
    }

    // ================================================================= команда

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Меню привата доступно в игре.");
            return true;
        }
        PSRegion region = PSRegion.fromLocationGroupUnsafe(player.getLocation());
        if (region == null || !region.isOwner(player.getUniqueId())) {
            say(player, region == null ? "Встань в свой приват и напиши /приват." : "Это не твой приват — меню только у владельцев.", Art.BAD);
            return true;
        }
        RegionRef ref = RegionRef.of(region);
        if (args.length == 0) {
            openMenu(player, ref);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add", "добавить" -> addMember(player, ref, args.length >= 2 ? args[1] : "");
            case "rename", "название" -> rename(player, ref, String.join(" ", List.of(args).subList(1, args.length)).strip());
            default -> say(player, "/приват — меню, /приват add ник, /приват rename название", Art.MUTED);
        }
        return true;
    }

    void openMenu(Player p, RegionRef ref) {
        PSRegion r = ownedRegion(p, ref);
        if (r == null) {
            say(p, "Этот приват тебе больше не принадлежит.", Art.BAD);
            return;
        }
        rememberCreator(r);
        new ClaimMenu(this, p, r, 0).open();
    }

    /** Приват по ссылке, если игрок всё ещё его владелец (иначе null). */
    PSRegion ownedRegion(Player p, RegionRef ref) {
        World w = Bukkit.getWorld(ref.world());
        if (w == null) return null;
        var rm = com.sk89q.worldguard.WorldGuard.getInstance().getPlatform().getRegionContainer()
                .get(com.sk89q.worldedit.bukkit.BukkitAdapter.adapt(w));
        if (rm == null) return null;
        ProtectedRegion wg = rm.getRegion(ref.id());
        if (wg == null) return null;
        PSRegion r = PSRegion.fromWGRegion(w, wg);
        return r != null && r.isOwner(p.getUniqueId()) ? r : null;
    }

    // ================================================================= действия меню

    void addMember(Player p, RegionRef ref, String nick) {
        PSRegion region = ownedRegion(p, ref);
        if (region == null) return;
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            say(p, "Ник — от 3 до 16 латинских букв, цифр или «_».", Art.BAD);
            dialogs.addMember(p, ref);
            return;
        }
        Player online = Bukkit.getPlayerExact(nick);
        UUID target = online == null ? UUIDCache.getUUIDFromName(nick) : online.getUniqueId();
        if (target == null) {
            say(p, "Игрок " + nick + " ещё не заходил на сервер.", Art.BAD);
            dialogs.addMember(p, ref);
            return;
        }
        if (region.isOwner(target) || region.isMember(target)) {
            say(p, name(target) + " уже живёт в этом привате.", Art.LAMP);
        } else {
            region.addMember(target);
            db.action(ref.world(), ref.id(), p.getUniqueId(), "add_member", target.toString());
            say(p, name(target) + " теперь участник привата «" + title(region) + "».", Art.RIND);
            p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
            if (online != null && !online.equals(p)) {
                say(online, p.getName() + " добавил тебя в приват «" + title(region) + "». Добро пожаловать!", Art.RIND);
            }
        }
        reopen(p, ref);
    }

    void rename(Player p, RegionRef ref, String title) {
        PSRegion region = ownedRegion(p, ref);
        if (region == null) return;
        if (!title.matches("[\\p{L}\\p{N} _-]{1,32}")) {
            say(p, "Название — от 1 до 32 букв, цифр, пробелов, дефисов или «_».", Art.BAD);
            dialogs.rename(p, ref);
            return;
        }
        if (!title.equals(region.getName()) && !ProtectionStones.getInstance().getConfigOptions().allowDuplicateRegionNames
                && ProtectionStones.isPSNameAlreadyUsed(title)) {
            say(p, "Название «" + title + "» уже занято, придумай другое.", Art.BAD);
            dialogs.rename(p, ref);
            return;
        }
        region.setName(title);
        db.action(ref.world(), ref.id(), p.getUniqueId(), "rename", title);
        say(p, "Теперь приват называется «" + title + "».", Art.RIND);
        reopen(p, ref);
    }

    void promote(Player p, RegionRef ref, UUID target) {
        PSRegion region = ownedRegion(p, ref);
        if (region == null) return;
        if (region.isMember(target) && !region.isOwner(target)) {
            List<PSProtectBlock> claims = region instanceof PSGroupRegion group
                    ? group.getMergedRegions().stream().map(PSRegion::getTypeOptions).toList()
                    : java.util.Collections.singletonList(region.getTypeOptions());
            if (claims.stream().anyMatch(Objects::isNull)) {
                say(p, "Не удалось определить тип всех блоков этого привата.", Art.BAD);
                return;
            }
            String limit = LimitUtil.checkAddOwner(PSPlayer.fromUUID(target), claims);
            if (!limit.isEmpty()) {
                p.sendMessage(limit);
                return;
            }
            region.addOwner(target);
            region.removeMember(target);
            db.action(ref.world(), ref.id(), p.getUniqueId(), "promote", target.toString());
            say(p, name(target) + " теперь совладелец.", Art.LAMP);
            p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.3f);
        }
        reopen(p, ref);
    }

    void demote(Player p, RegionRef ref, UUID target) {
        PSRegion region = ownedRegion(p, ref);
        if (region == null) return;
        UUID creator = creator(region);
        if (creator != null && !creator.equals(p.getUniqueId())) {
            say(p, "Совладельцев меняет только хозяин привата.", Art.BAD);
            return;
        }
        if (region.isOwner(target) && !target.equals(creator) && !target.equals(p.getUniqueId())) {
            region.removeOwner(target);
            region.addMember(target);
            db.action(ref.world(), ref.id(), p.getUniqueId(), "demote", target.toString());
            say(p, name(target) + " теперь просто участник.", Art.MUTED);
        }
        reopen(p, ref);
    }

    void remove(Player p, RegionRef ref, UUID target) {
        PSRegion region = ownedRegion(p, ref);
        if (region == null) return;
        UUID creator = creator(region);
        if (target.equals(creator) || target.equals(p.getUniqueId())) {
            say(p, "Хозяина привата убрать нельзя.", Art.BAD);
        } else if (region.isOwner(target)) {
            if (creator != null && !creator.equals(p.getUniqueId())) {
                say(p, "Совладельцев меняет только хозяин привата.", Art.BAD);
            } else {
                region.removeOwner(target);
                region.removeMember(target);
                db.action(ref.world(), ref.id(), p.getUniqueId(), "remove_owner", target.toString());
                say(p, name(target) + " больше не живёт в привате.", Art.MUTED);
            }
        } else if (region.isMember(target)) {
            region.removeMember(target);
            db.action(ref.world(), ref.id(), p.getUniqueId(), "remove_member", target.toString());
            say(p, name(target) + " больше не живёт в привате.", Art.MUTED);
        }
        reopen(p, ref);
    }

    private void reopen(Player p, RegionRef ref) {
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof ClaimMenu m && m.ref().equals(ref)) {
            m.refresh();
        } else {
            openMenu(p, ref);
        }
    }

    // ================================================================= создатель

    UUID creator(PSRegion r) {
        return db.creator(r.getWorld().getName(), r.getId());
    }

    /** Старые приваты (до claims.db): если владелец один — он и есть хозяин. */
    private void rememberCreator(PSRegion r) {
        if (creator(r) == null && r.getOwners().size() == 1) {
            db.setCreator(r.getWorld().getName(), r.getId(), r.getOwners().getFirst());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreate(PSCreateEvent e) {
        UUID who = e.getPlayer() != null ? e.getPlayer().getUniqueId()
                : e.getRegion().getOwners().isEmpty() ? null : e.getRegion().getOwners().getFirst();
        if (who != null) db.setCreator(e.getRegion().getWorld().getName(), e.getRegion().getId(), who);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemove(PSRemoveEvent e) {
        db.forget(e.getRegion().getWorld().getName(), e.getRegion().getId());
    }

    // ================================================================= окно

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ClaimMenu menu)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        ClickType t = event.getClick();
        if (t == ClickType.LEFT || t == ClickType.RIGHT) {
            menu.click(event.getRawSlot(), t);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ClaimMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        currentRegions.remove(id);
        showBounds.remove(id);
        CoreLink.quit(id);
    }

    boolean showsBounds(Player p) {
        return showBounds.contains(p.getUniqueId());
    }

    void toggleBounds(Player p) {
        if (!showBounds.remove(p.getUniqueId())) showBounds.add(p.getUniqueId());
    }

    // ================================================================= вход и выход

    private void updateRegions() {
        for (Player player : getServer().getOnlinePlayers()) {
            Location location = player.getLocation();
            PSRegion region = PSRegion.fromLocationGroupUnsafe(location);
            UUID id = player.getUniqueId();
            CoreLink.at(player, region);
            if (region == null) {
                if (currentRegions.remove(id) != null) {
                    leaveBar(player);
                }
                continue;
            }
            RegionRef key = RegionRef.of(region);
            RegionRef previous = currentRegions.put(id, key);
            if (!key.equals(previous)) {
                enterBar(player, region);
            }
            if (showBounds.contains(id) && region.isOwner(id)) {
                drawBounds(player, region, location);
            }
        }
    }

    private void enterBar(Player p, PSRegion region) {
        UUID owner = creator(region);
        if (owner == null && !region.getOwners().isEmpty()) owner = region.getOwners().getFirst();
        boolean mine = region.isOwner(p.getUniqueId());
        boolean pvp = ClaimMenu.pvpAllowed(region.getWGRegion());
        var b = Component.text();
        if (Art.fancy(p)) b.append(Art.icon(Art.ENTER)).append(Component.text(" "));
        b.append(Art.line("«" + title(region) + "»", Art.RIND));
        if (mine) {
            b.append(Art.line(" · твой приват", Art.MUTED));
        } else if (owner != null) {
            b.append(Art.line(" · владелец ", Art.MUTED)).append(Art.line(name(owner), Art.LAMP));
        }
        if (pvp) b.append(Art.line(" · PvP", Art.MELON));
        p.sendActionBar(b.build());
    }

    private void leaveBar(Player p) {
        var b = Component.text();
        if (Art.fancy(p)) b.append(Art.icon(Art.LEAVE)).append(Component.text(" "));
        b.append(Art.line("Вы вышли из региона", Art.LAMP));
        p.sendActionBar(b.build());
    }

    // ================================================================= общие помощники

    static void say(Player p, String text, net.kyori.adventure.text.format.TextColor color) {
        p.sendMessage(Component.text()
                .append(Art.line("◆ ", Art.RIND))
                .append(Art.line("Приват", Art.CREAM))
                .append(Art.line(" · ", Art.MUTED))
                .append(Art.line(text, color))
                .build());
    }

    static String title(PSRegion region) {
        return region.getName() == null || region.getName().isBlank() ? "Приват" : region.getName();
    }

    static String name(UUID id) {
        if (id == null) return "—";
        String name = UUIDCache.getNameFromUUID(id);
        if (name == null) {
            name = Bukkit.getOfflinePlayer(id).getName();
        }
        return name == null ? id.toString().substring(0, 8) : name;
    }

    private static void drawBounds(Player player, PSRegion region, Location location) {
        List<BlockVector2> points = region.getPoints();
        if (points.size() < 3) {
            return;
        }
        double xCenter = (region.getWGRegion().getMinimumPoint().x() + region.getWGRegion().getMaximumPoint().x()) / 2.0;
        double zCenter = (region.getWGRegion().getMinimumPoint().z() + region.getWGRegion().getMaximumPoint().z()) / 2.0;
        boolean cuboid = region.getWGRegion() instanceof ProtectedCuboidRegion;
        double y = location.getBlockY() + 0.3;
        for (int i = 0; i < points.size(); i++) {
            BlockVector2 start = points.get(i);
            BlockVector2 end = points.get((i + 1) % points.size());
            double x1 = start.x() + (cuboid && start.x() > xCenter ? 1 : 0);
            double z1 = start.z() + (cuboid && start.z() > zCenter ? 1 : 0);
            double x2 = end.x() + (cuboid && end.x() > xCenter ? 1 : 0);
            double z2 = end.z() + (cuboid && end.z() > zCenter ? 1 : 0);
            // угол — столб на всю высоту вокруг игрока (видно издалека: force)
            if (Math.hypot(location.getX() - x1, location.getZ() - z1) < 96) {
                double from = Math.max(player.getWorld().getMinHeight(), location.getY() - 32);
                double to = Math.min(player.getWorld().getMaxHeight(), location.getY() + 64);
                for (double h = from; h <= to; h += 0.75) {
                    Particle.DUST.builder().receivers(player).location(player.getWorld(), x1, h, z1)
                            .data(CORNER).force(true).spawn();
                }
            }
            int steps = Math.max(1, Math.min(80, (int) Math.ceil(Math.hypot(x2 - x1, z2 - z1))));
            for (int step = 1; step < steps; step++) {
                double ratio = (double) step / steps;
                double x = x1 + (x2 - x1) * ratio;
                double z = z1 + (z2 - z1) * ratio;
                if (Math.hypot(location.getX() - x, location.getZ() - z) < 56) {
                    player.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, EDGE);
                }
            }
        }
    }
}
