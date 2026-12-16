package fun.arbuzikland.fishing.listener;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.gui.RodMenu;
import fun.arbuzikland.fishing.model.Water;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.rod.Slot;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Рыбалка целиком: заброс (снасти ускоряют клёв), поклёвка, подсечка вместо ванильного улова,
 * меню удочки на Shift + ЛКМ, червяки из травы, защита наших предметов.
 */
public final class FishingListener implements Listener {

    /** Номер ячейки второй руки в PlayerInventory. */
    private static final int OFFHAND_SLOT = 40;

    private final ArbuzikFishing plugin;
    /** Где клюнуло: запоминаем водоём при поклёвке, чтобы он не «переехал» вместе с поплавком. */
    private final Map<UUID, Water> biteWater = new HashMap<>();
    /**
     * Тик последнего ПКМ удочкой. Клиент после заброса/подтяжки машет рукой, а Paper превращает этот взмах
     * в LEFT_CLICK_AIR — без этой отметки Shift + ПКМ тоже открывал бы меню удочки.
     */
    private final Map<UUID, Integer> lastUse = new HashMap<>();
    private static final int SWING_AFTER_USE_TICKS = 4;

    public FishingListener(ArbuzikFishing plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ меню удочки

    @EventHandler(priority = EventPriority.LOW)
    public void onLeftClick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action a = e.getAction();
        if (a != Action.LEFT_CLICK_AIR && a != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Player p = e.getPlayer();
        if (!p.isSneaking() || !RodData.isRod(p.getInventory().getItemInMainHand())) {
            return;
        }
        Integer used = lastUse.get(p.getUniqueId());
        if (used != null && p.getServer().getCurrentTick() - used <= SWING_AFTER_USE_TICKS) {
            return; // это взмах после ПКМ, а не ЛКМ
        }
        if (plugin.fights().fighting(p)) {
            return;
        }
        e.setCancelled(true);
        new RodMenu(plugin, p).open();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRightClick(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            markUse(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRodUse(PlayerFishEvent e) {
        markUse(e.getPlayer());
    }

    private void markUse(Player p) {
        lastUse.put(p.getUniqueId(), p.getServer().getCurrentTick());
    }

    // ------------------------------------------------------------------ рыбалка

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();
        FishHook hook = e.getHook();

        if (plugin.fights().fighting(p)) {
            // во время подсечки любое действие удочкой — это рывок, поплавок остаётся в воде
            e.setCancelled(true);
            if (e.getState() != PlayerFishEvent.State.BITE) {
                plugin.fights().click(p);
            }
            return;
        }

        switch (e.getState()) {
            case FISHING -> cast(p, hook);
            case BITE -> bite(p, hook);
            case CAUGHT_FISH -> caught(e, p, hook);
            default -> biteWater.remove(p.getUniqueId());
        }
    }

    private void cast(Player p, FishHook hook) {
        biteWater.remove(p.getUniqueId());
        ItemStack rod = rodInHand(p);
        RodData data = RodData.of(rod);
        Profile prof = plugin.profile(p);
        boolean night = FishingService.isNight(p.getWorld());
        double bonus = plugin.service().biteBonus(data, prof, night);
        double k = 1 / (1 + Math.max(0, bonus));
        int min = (int) Math.max(20, Math.round(plugin.settings().biteMin() * k));
        int max = (int) Math.max(min + 1, Math.round(plugin.settings().biteMax() * k));
        hook.setWaitTime(min, max);
        hook.setApplyLure(true);
    }

    private void bite(Player p, FishHook hook) {
        Water w = Water.at(hook.getLocation().getBlock(), plugin.settings().caveDepthY());
        biteWater.put(p.getUniqueId(), w);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.9f);
        p.sendActionBar(Component.text()
                .append(Component.text("Клюёт! ", Text.MELON))
                .append(Component.text("Жми ПКМ", Text.LAMP))
                .build());
    }

    private void caught(PlayerFishEvent e, Player p, FishHook hook) {
        e.setCancelled(true);
        Water w = biteWater.remove(p.getUniqueId());
        ItemStack rod = rodInHand(p);
        if (rod == null) {
            hook.remove();
            return;
        }
        if (w == null) {
            w = Water.at(hook.getLocation().getBlock(), plugin.settings().caveDepthY());
        }
        RodData data = RodData.of(rod);
        Profile prof = plugin.profile(p);
        boolean night = FishingService.isNight(p.getWorld());
        double luck = plugin.service().luck(p, rod, data, prof, w, night);
        CaughtFish fish = plugin.service().roll(p, hook.getLocation(), w, luck, plugin.service().sizeBonus(data, prof));
        if (fish == null) {
            p.sendActionBar(Text.line("Тут пусто... попробуй другое место.", Text.MUTED));
            hook.remove();
            return;
        }
        boolean main = RodData.isRod(p.getInventory().getItemInMainHand());
        int slot = main ? p.getInventory().getHeldItemSlot() : OFFHAND_SLOT;
        if (plugin.settings().fight().enabled() && main) {
            plugin.fights().begin(p, hook, fish, data, slot, data.zone(), plugin.service().hold(data, prof));
        } else {
            hook.remove();
            finish(p, fish, slot);
        }
    }

    /** Рыба вытащена (после подсечки или сразу): выдать, потратить приманку, двойной клёв, клад, прочность. */
    public void finish(Player p, CaughtFish fish, int rodSlot) {
        ItemStack rod = p.getInventory().getItem(rodSlot);
        RodData data = RodData.of(rod);
        plugin.service().award(p, fish, false);

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int dbl = data.level(FishEnchant.DOUBLE_BITE);
        if (dbl > 0 && rnd.nextDouble() < dbl * 0.05) {
            Profile prof = plugin.profile(p);
            boolean night = FishingService.isNight(p.getWorld());
            CaughtFish extra = plugin.service().roll(p, p.getLocation(), fish.water(),
                    plugin.service().luck(p, rod, data, prof, fish.water(), night), plugin.service().sizeBonus(data, prof));
            if (extra != null) {
                plugin.service().award(p, extra, true);
            }
        }
        plugin.service().maybeTreasure(p, data);

        if (RodData.isRod(rod)) {
            if (data.get(Slot.BAIT) != null) {
                Gear bait = data.get(Slot.BAIT);
                data.baitCount(data.baitCount() - 1);
                data.write(rod);
                if (data.baitCount() == 0) {
                    p.sendMessage(Text.line("Приманка «" + bait.title() + "» закончилась.", Text.LAMP));
                }
            }
            if (rodSlot == OFFHAND_SLOT) {
                p.damageItemStack(EquipmentSlot.OFF_HAND, 1);
            } else if (rodSlot == p.getInventory().getHeldItemSlot()) {
                p.damageItemStack(EquipmentSlot.HAND, 1);
            }
        }
        p.giveExp(rnd.nextInt(1, 7));
    }

    private static ItemStack rodInHand(Player p) {
        ItemStack it = p.getInventory().getItemInMainHand();
        if (RodData.isRod(it)) {
            return it;
        }
        it = p.getInventory().getItemInOffHand();
        return RodData.isRod(it) ? it : null;
    }

    // ------------------------------------------------------------------ червяки

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDig(BlockBreakEvent e) {
        Block b = e.getBlock();
        Material m = b.getType();
        if (m != Material.GRASS_BLOCK && m != Material.DIRT && m != Material.ROOTED_DIRT && m != Material.MUD
                && m != Material.PODZOL && m != Material.COARSE_DIRT) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble() >= plugin.settings().wormChance()) {
            return;
        }
        int n = ThreadLocalRandom.current().nextInt(1, 4);
        b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), GearItems.gear(Gear.BAIT_WORM, n, plugin.models()));
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.8, 0.5), 8, 0.2, 0.1, 0.2, b.getBlockData());
        e.getPlayer().sendActionBar(Text.line("Ого, червяк! Пригодится для рыбалки.", Text.RIND));
    }

    // ------------------------------------------------------------------ защита предметов

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (GearItems.isOurs(e.getItemInHand())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        if (GearItems.isOurs(e.getItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction().isRightClick() && e.getItem() != null && GearItems.isOurs(e.getItem())
                && e.getItem().getType() != Material.FISHING_ROD) {
            e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                e.setUseInteractedBlock(org.bukkit.event.Event.Result.ALLOW);
            }
        }
    }

    // ------------------------------------------------------------------ вход/выход

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Profile prof = plugin.profile(e.getPlayer());
        if (!prof.name().equals(e.getPlayer().getName())) {
            prof.name(e.getPlayer().getName());
            plugin.storage().saveProfile(prof);
        }
        plugin.tournament().onJoin(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.fights().quit(e.getPlayer());
        biteWater.remove(e.getPlayer().getUniqueId());
        lastUse.remove(e.getPlayer().getUniqueId());
        plugin.tournament().onQuit(e.getPlayer());
    }
}
