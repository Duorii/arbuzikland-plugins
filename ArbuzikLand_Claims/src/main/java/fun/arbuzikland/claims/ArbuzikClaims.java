package fun.arbuzikland.claims;

import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import dev.espi.protectionstones.PSGroupRegion;
import dev.espi.protectionstones.PSPlayer;
import dev.espi.protectionstones.PSProtectBlock;
import dev.espi.protectionstones.PSRegion;
import dev.espi.protectionstones.ProtectionStones;
import dev.espi.protectionstones.utils.LimitUtil;
import dev.espi.protectionstones.utils.UUIDCache;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class ArbuzikClaims extends JavaPlugin implements Listener {
    private static final int MEMBERS_PER_PAGE = 45;

    private final Map<UUID, RegionKey> currentRegions = new HashMap<>();
    private final Set<UUID> showBounds = new HashSet<>();
    private ClaimBlocks blocks;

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
        getServer().getPluginManager().registerEvents(blocks, this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::updateRegions, 1, 10);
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
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Меню привата доступно в игре.");
            return true;
        }
        PSRegion region = ownedRegion(player);
        if (region == null) {
            player.sendMessage(Component.text("Встань в приват, которым владеешь.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            openSettings(player, region);
            return true;
        }
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "add" -> addMember(player, region, args);
            case "rename" -> rename(player, region, args);
            default -> player.sendMessage("/privat [add ник | rename название]");
        }
        return true;
    }

    private static PSRegion ownedRegion(Player player) {
        PSRegion region = PSRegion.fromLocationGroupUnsafe(player.getLocation());
        return region != null && region.isOwner(player.getUniqueId()) ? region : null;
    }

    private static void addMember(Player player, PSRegion region, String[] args) {
        if (args.length != 2 || !args[1].matches("[A-Za-z0-9_]{3,16}")) {
            player.sendMessage("/privat add ник");
            return;
        }
        Player online = Bukkit.getPlayerExact(args[1]);
        UUID target = online == null ? UUIDCache.getUUIDFromName(args[1]) : online.getUniqueId();
        if (target == null) {
            player.sendMessage("Игрок с таким ником ещё не заходил на сервер.");
        } else if (region.isOwner(target) || region.isMember(target)) {
            player.sendMessage("Игрок уже имеет доступ к привату.");
        } else {
            region.addMember(target);
            player.sendMessage("Участник добавлен: " + name(target));
        }
    }

    private static void rename(Player player, PSRegion region, String[] args) {
        String title = String.join(" ", List.of(args).subList(1, args.length)).strip();
        if (!title.matches("[\\p{L}\\p{N} _-]{1,32}")) {
            player.sendMessage("Название должно содержать от 1 до 32 букв, цифр, пробелов, дефисов или подчёркиваний.");
        } else if (!title.equals(region.getName()) && !ProtectionStones.getInstance().getConfigOptions().allowDuplicateRegionNames
                && ProtectionStones.isPSNameAlreadyUsed(title)) {
            player.sendMessage("Это название уже занято.");
        } else {
            region.setName(title);
            player.sendMessage("Название привата: " + title);
        }
    }

    private void openSettings(Player player, PSRegion region) {
        ClaimMenu menu = new ClaimMenu(region, 27, "Приват · " + title(region));
        menu.button(10, Material.PLAYER_HEAD, "Добавить участника", List.of(), e ->
                suggest(player, menu, "Укажи ник игрока", "/privat add "));
        menu.button(11, Material.WRITABLE_BOOK, "Участники", List.of("Доступ, совладельцы и удаление"), e ->
                later(player, menu, r -> openMembers(player, r, 0)));
        StateFlag.State pvp = region.getWGRegion().getFlag(Flags.PVP);
        String pvpLabel = pvp == null ? "PvP по правилам мира"
                : pvp == StateFlag.State.ALLOW ? "PvP разрешено" : "PvP запрещено";
        menu.button(13, pvp == StateFlag.State.ALLOW ? Material.IRON_SWORD : Material.SHIELD, pvpLabel,
                List.of("ЛКМ — разрешить", "ПКМ — запретить"), e -> {
                    StateFlag.State next = e.isRightClick() ? StateFlag.State.DENY : StateFlag.State.ALLOW;
                    later(player, menu, r -> {
                        r.getWGRegion().setFlag(Flags.PVP, next);
                        r.getWGRegion().setFlag(Flags.PVP.getRegionGroupFlag(), null);
                        openSettings(player, r);
                    });
                });
        boolean visible = showBounds.contains(player.getUniqueId());
        menu.button(15, Material.ENDER_EYE, visible ? "Скрыть границы" : "Показать границы",
                List.of("Границы видны только тебе"), e -> later(player, menu, r -> {
                    if (!showBounds.remove(player.getUniqueId())) {
                        showBounds.add(player.getUniqueId());
                    }
                    openSettings(player, r);
                }));
        menu.button(16, Material.NAME_TAG, "Переименовать приват", List.of(), e ->
                suggest(player, menu, "Введи новое название", "/privat rename "));
        player.openInventory(menu.inventory);
    }

    private void openMembers(Player player, PSRegion region, int requestedPage) {
        List<UUID> people = new ArrayList<>(region.getOwners());
        people.addAll(region.getMembers().stream().filter(id -> !region.isOwner(id)).toList());
        int maxPage = Math.max(0, (people.size() - 1) / MEMBERS_PER_PAGE);
        int page = Math.min(requestedPage, maxPage);
        ClaimMenu menu = new ClaimMenu(region, 54, "Участники · " + title(region));
        int offset = page * MEMBERS_PER_PAGE;
        for (int i = offset; i < Math.min(offset + MEMBERS_PER_PAGE, people.size()); i++) {
            UUID id = people.get(i);
            boolean owner = region.isOwner(id);
            if (owner) {
                menu.button(i - offset, Material.GOLDEN_HELMET, name(id), List.of("Владелец"), null);
            } else {
                menu.button(i - offset, Material.PLAYER_HEAD, name(id),
                        List.of("ЛКМ — сделать совладельцем", "ПКМ — удалить участника"), e ->
                                later(player, menu, r -> changeMember(player, r, id, e.isRightClick(), page)));
            }
        }
        menu.button(45, Material.ARROW, "Назад", List.of(), e -> later(player, menu, r -> openSettings(player, r)));
        if (page > 0) {
            menu.button(48, Material.PAPER, "Предыдущая страница", List.of(), e ->
                    later(player, menu, r -> openMembers(player, r, page - 1)));
        }
        if (page < maxPage) {
            menu.button(50, Material.PAPER, "Следующая страница", List.of(), e ->
                    later(player, menu, r -> openMembers(player, r, page + 1)));
        }
        player.openInventory(menu.inventory);
    }

    private void changeMember(Player player, PSRegion region, UUID target, boolean remove, int page) {
        if (region.isMember(target) && !region.isOwner(target)) {
            if (!remove) {
                List<PSProtectBlock> claims = region instanceof PSGroupRegion group
                        ? group.getMergedRegions().stream().map(PSRegion::getTypeOptions).toList()
                        : java.util.Collections.singletonList(region.getTypeOptions());
                if (claims.stream().anyMatch(java.util.Objects::isNull)) {
                    player.sendMessage("Не удалось определить тип всех блоков этого привата.");
                    return;
                }
                String limit = LimitUtil.checkAddOwner(PSPlayer.fromUUID(target), claims);
                if (!limit.isEmpty()) {
                    player.sendMessage(limit);
                    return;
                }
                region.addOwner(target);
            }
            region.removeMember(target);
        }
        openMembers(player, region, page);
    }

    private void suggest(Player player, ClaimMenu menu, String label, String command) {
        later(player, menu, region -> {
            player.closeInventory();
            player.sendMessage(Component.text(label, NamedTextColor.GREEN)
                    .decorate(TextDecoration.UNDERLINED).clickEvent(ClickEvent.suggestCommand(command)));
        });
    }

    private void later(Player player, ClaimMenu menu, Consumer<PSRegion> action) {
        getServer().getScheduler().runTask(this, () -> {
            PSRegion region = ownedRegion(player);
            if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == menu
                    && region != null && menu.region.equals(RegionKey.of(region))) {
                action.accept(region);
            }
        });
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ClaimMenu menu)) {
            return;
        }
        event.setCancelled(true);
        var action = menu.actions.get(event.getRawSlot());
        if (action != null && (event.getClick() == org.bukkit.event.inventory.ClickType.LEFT
                || event.getClick() == org.bukkit.event.inventory.ClickType.RIGHT)) {
            action.accept(event);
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
    }

    private void updateRegions() {
        for (Player player : getServer().getOnlinePlayers()) {
            Location location = player.getLocation();
            PSRegion region = PSRegion.fromLocationGroupUnsafe(location);
            UUID id = player.getUniqueId();
            if (region == null) {
                if (currentRegions.remove(id) != null) {
                    player.sendActionBar(Component.text("Вы вышли из региона", NamedTextColor.YELLOW));
                }
                continue;
            }
            RegionKey key = RegionKey.of(region);
            RegionKey previous = currentRegions.put(id, key);
            if (!key.equals(previous)) {
                if (previous != null) {
                    player.sendActionBar(Component.text("Вы вышли из региона → " + description(region), NamedTextColor.GREEN));
                } else {
                    player.sendActionBar(Component.text(description(region), NamedTextColor.GREEN));
                }
            }
            if (showBounds.contains(id) && region.isOwner(id)) {
                drawBounds(player, region, location);
            }
        }
    }

    private static String description(PSRegion region) {
        List<UUID> owners = region.getOwners();
        return title(region) + (owners.isEmpty() ? "" : " · " + name(owners.getFirst()));
    }

    private static String title(PSRegion region) {
        return region.getName() == null || region.getName().isBlank() ? "Приват" : region.getName();
    }

    private static String name(UUID id) {
        String name = UUIDCache.getNameFromUUID(id);
        if (name == null) {
            name = Bukkit.getOfflinePlayer(id).getName();
        }
        return name == null ? id.toString() : name;
    }

    private static void drawBounds(Player player, PSRegion region, Location location) {
        List<BlockVector2> points = region.getPoints();
        if (points.size() < 3) {
            return;
        }
        double xCenter = (region.getWGRegion().getMinimumPoint().x() + region.getWGRegion().getMaximumPoint().x()) / 2.0;
        double zCenter = (region.getWGRegion().getMinimumPoint().z() + region.getWGRegion().getMaximumPoint().z()) / 2.0;
        boolean cuboid = region.getWGRegion() instanceof com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
        double y = location.getBlockY() + 0.3;
        for (int i = 0; i < points.size(); i++) {
            BlockVector2 start = points.get(i);
            BlockVector2 end = points.get((i + 1) % points.size());
            double x1 = start.x() + (cuboid && start.x() > xCenter ? 1 : 0);
            double z1 = start.z() + (cuboid && start.z() > zCenter ? 1 : 0);
            double x2 = end.x() + (cuboid && end.x() > xCenter ? 1 : 0);
            double z2 = end.z() + (cuboid && end.z() > zCenter ? 1 : 0);
            int steps = Math.max(1, Math.min(60, (int) Math.ceil(Math.hypot(x2 - x1, z2 - z1))));
            for (int step = 0; step < steps; step++) {
                double ratio = (double) step / steps;
                double x = x1 + (x2 - x1) * ratio;
                double z = z1 + (z2 - z1) * ratio;
                if (Math.hypot(location.getX() - x, location.getZ() - z) < 56) {
                    player.spawnParticle(Particle.HAPPY_VILLAGER, x, y, z, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    private record RegionKey(UUID world, String id) {
        static RegionKey of(PSRegion region) {
            return new RegionKey(region.getWorld().getUID(), region.getId());
        }
    }

    private static final class ClaimMenu implements InventoryHolder {
        private final Inventory inventory;
        private final RegionKey region;
        private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

        ClaimMenu(PSRegion region, int size, String title) {
            this.region = RegionKey.of(region);
            this.inventory = Bukkit.createInventory(this, size, Component.text(title));
        }

        void button(int slot, Material material, String name, List<String> lore,
                    Consumer<InventoryClickEvent> action) {
            ItemStack item = new ItemStack(material);
            var meta = item.getItemMeta();
            meta.displayName(Component.text(name, NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore.stream().map(line -> Component.text(line, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)).toList());
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
            if (action != null) {
                actions.put(slot, action);
            }
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
