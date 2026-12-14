package fun.arbuzikland.claims;

import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.espi.protectionstones.PSRegion;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Окно настроек привата (54 ячейки, рисованный фон):
 * <pre>
 *  верх:   [2 добавить] [3 PvP] [4 визитка привата] [5 границы] [6 переименовать]
 *  18–44:  участники (27 на страницу): ЛКМ — совладелец/участник, ПКМ — убрать
 *  низ:    [45 закрыть] … [48 ◀] [49 справка] [50 ▶]
 * </pre>
 */
final class ClaimMenu implements InventoryHolder {
    static final int SIZE = 54;
    private static final int FIRST_MEMBER = 18, PER_PAGE = 27;

    private final ArbuzikClaims plugin;
    private final Player viewer;
    private final RegionRef ref;
    private final boolean fancy;
    private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
    private Inventory inventory;
    private int page;

    ClaimMenu(ArbuzikClaims plugin, Player viewer, PSRegion region, int page) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.ref = RegionRef.of(region);
        this.fancy = Art.fancy(viewer);
        this.page = page;
    }

    RegionRef ref() {
        return ref;
    }

    void open() {
        PSRegion r = plugin.ownedRegion(viewer, ref);
        if (r == null) return;
        inventory = Bukkit.createInventory(this, SIZE, Art.title(fancy, "Приват · " + ArbuzikClaims.title(r)));
        draw(r);
        viewer.openInventory(inventory);
    }

    /** Перерисовать на месте, не закрывая окно. */
    void refresh() {
        PSRegion r = plugin.ownedRegion(viewer, ref);
        if (r == null || inventory == null) {
            Bukkit.getScheduler().runTask(plugin, () -> viewer.closeInventory());
            return;
        }
        draw(r);
    }

    void click(int slot, ClickType type) {
        Consumer<ClickType> a = actions.get(slot);
        if (a != null) a.accept(type);
    }

    private void set(int slot, ItemStack item, Consumer<ClickType> action) {
        inventory.setItem(slot, item);
        if (action != null) actions.put(slot, action);
    }

    // ================================================================= рисование

    private void draw(PSRegion r) {
        actions.clear();
        inventory.clear();
        ProtectedRegion wg = r.getWGRegion();
        UUID creator = plugin.creator(r);
        boolean isCreator = creator == null || creator.equals(viewer.getUniqueId());

        // визитка
        List<Component> info = new ArrayList<>();
        info.add(Art.line("Хозяин: " + ArbuzikClaims.name(creator != null ? creator : firstOwner(r)), Art.CREAM));
        int sx = wg.getMaximumPoint().x() - wg.getMinimumPoint().x() + 1;
        int sz = wg.getMaximumPoint().z() - wg.getMinimumPoint().z() + 1;
        info.add(Art.line("Размер: " + sx + " × " + sz + " блоков, на всю высоту", Art.MUTED));
        var b = r.getProtectBlock();
        if (b != null) info.add(Art.line("Блок привата: " + b.getX() + " " + b.getY() + " " + b.getZ(), Art.MUTED));
        int people = r.getOwners().size() + (int) r.getMembers().stream().filter(id -> !r.isOwner(id)).count();
        info.add(Art.line("Жителей: " + people, Art.MUTED));
        info.add(Component.empty());
        info.add(Art.line(pvpAllowed(wg) ? "PvP здесь разрешён" : "Мирная зона: PvP запрещён", pvpAllowed(wg) ? Art.MELON : Art.RIND));
        set(4, Art.button(fancy, "info", Material.EMERALD_ORE, Art.name("«" + ArbuzikClaims.title(r) + "»", Art.RIND), info), null);

        // настройки
        set(2, Art.button(fancy, "add", Material.PLAYER_HEAD, Art.name("Добавить участника", Art.RIND), List.of(
                Art.line("Участник может строить, ломать", Art.MUTED),
                Art.line("и открывать сундуки в привате.", Art.MUTED),
                Component.empty(),
                Art.hint("ЛКМ", "ввести ник"))), t -> {
            sound(Sound.UI_BUTTON_CLICK, 1.2f);
            later(() -> plugin.dialogs().addMember(viewer, ref));
        });

        boolean pvp = pvpAllowed(wg);
        set(3, Art.button(fancy, pvp ? "pvp_on" : "pvp_off", pvp ? Material.IRON_SWORD : Material.SHIELD,
                Art.name(pvp ? "PvP разрешён" : "PvP запрещён", pvp ? Art.MELON : Art.RIND), List.of(
                        Art.line(pvp ? "Здесь можно сражаться — по правилам /pvp." : "Мирная зона: здесь никого не ранить.", Art.MUTED),
                        Art.line(pvp ? "" : "Игроков в режиме боя сюда не пустит.", Art.MUTED),
                        Component.empty(),
                        Art.hint("ЛКМ", pvp ? "запретить PvP" : "разрешить PvP"))), t -> {
            PSRegion cur = plugin.ownedRegion(viewer, ref);
            if (cur == null) return;
            boolean now = !pvpAllowed(cur.getWGRegion());
            cur.getWGRegion().setFlag(Flags.PVP, now ? StateFlag.State.ALLOW : StateFlag.State.DENY);
            cur.getWGRegion().setFlag(Flags.PVP.getRegionGroupFlag(), null);
            plugin.db().action(ref.world(), ref.id(), viewer.getUniqueId(), now ? "pvp_allow" : "pvp_deny", null);
            sound(now ? Sound.ITEM_ARMOR_EQUIP_IRON : Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f);
            refresh();
        });

        boolean bounds = plugin.showsBounds(viewer);
        set(5, Art.button(fancy, bounds ? "bounds_on" : "bounds_off", bounds ? Material.ENDER_EYE : Material.ENDER_PEARL,
                Art.name(bounds ? "Границы видны" : "Границы скрыты", Art.PLUM), List.of(
                        Art.line("Зелёная линия по краю привата.", Art.MUTED),
                        Art.line("Видна только тебе.", Art.MUTED),
                        Component.empty(),
                        Art.hint("ЛКМ", bounds ? "скрыть" : "показать"))), t -> {
            plugin.toggleBounds(viewer);
            sound(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f);
            refresh();
        });

        set(6, Art.button(fancy, "rename", Material.NAME_TAG, Art.name("Переименовать", Art.LAMP), List.of(
                Art.line("Название видят все, кто заходит", Art.MUTED),
                Art.line("к тебе в гости.", Art.MUTED),
                Component.empty(),
                Art.hint("ЛКМ", "ввести название"))), t -> {
            sound(Sound.UI_BUTTON_CLICK, 1.2f);
            later(() -> plugin.dialogs().rename(viewer, ref));
        });

        // участники
        List<UUID> list = people(r, creator);
        int pages = Math.max(1, (list.size() + 1 + PER_PAGE - 1) / PER_PAGE); // +1 — ячейка «добавить»
        page = Math.max(0, Math.min(page, pages - 1));
        int from = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = from + i;
            int slot = FIRST_MEMBER + i;
            if (idx < list.size()) {
                UUID id = list.get(idx);
                memberButton(r, slot, id, creator, isCreator);
            } else if (idx == list.size()) {
                set(slot, Art.button(fancy, "add_slot", Material.LIME_STAINED_GLASS_PANE, Art.name("Свободное место", Art.MUTED),
                        List.of(Art.hint("ЛКМ", "добавить участника"))), t -> later(() -> plugin.dialogs().addMember(viewer, ref)));
                break;
            }
        }

        // низ
        set(45, Art.button(fancy, "close", Material.BARRIER, Art.name("Закрыть", Art.BAD), List.of()), t -> later(viewer::closeInventory));
        boolean hasPrev = page > 0, hasNext = page < pages - 1;
        set(48, Art.button(fancy, hasPrev ? "prev" : "prev_off", hasPrev ? Material.ARROW : Material.GRAY_DYE,
                Art.name("Назад", hasPrev ? Art.RIND : Art.MUTED), List.of(Art.line("Страница " + (page + 1) + " из " + pages, Art.MUTED))),
                hasPrev ? t -> { page--; sound(Sound.ITEM_BOOK_PAGE_TURN, 1f); refresh(); } : null);
        set(50, Art.button(fancy, hasNext ? "next" : "next_off", hasNext ? Material.ARROW : Material.GRAY_DYE,
                Art.name("Вперёд", hasNext ? Art.RIND : Art.MUTED), List.of(Art.line("Страница " + (page + 1) + " из " + pages, Art.MUTED))),
                hasNext ? t -> { page++; sound(Sound.ITEM_BOOK_PAGE_TURN, 1f); refresh(); } : null);
        set(49, Art.button(fancy, "help", Material.BOOK, Art.name("Как это работает", Art.PLUM), List.of(
                Art.line("Участник — строит и открывает сундуки.", Art.MUTED),
                Art.line("Совладелец — может всё то же, что и ты:", Art.MUTED),
                Art.line("добавлять людей и менять настройки.", Art.MUTED),
                Art.line("Хозяина привата убрать нельзя.", Art.MUTED),
                Component.empty(),
                Art.line("Меню: /приват, стоя в своём привате.", Art.LAMP))), null);
    }

    private void memberButton(PSRegion r, int slot, UUID id, UUID creator, boolean viewerIsCreator) {
        boolean owner = r.isOwner(id);
        boolean isCreator = id.equals(creator);
        boolean self = id.equals(viewer.getUniqueId());
        String nick = ArbuzikClaims.name(id);
        List<Component> lore = new ArrayList<>();
        Consumer<ClickType> action = null;
        if (isCreator) {
            lore.add(Art.line("Хозяин привата", Art.LAMP));
            if (self) lore.add(Art.line("Это ты", Art.MUTED));
        } else if (owner) {
            lore.add(Art.line("Совладелец", Art.LAMP));
            lore.add(Art.line("Может всё то же, что и хозяин.", Art.MUTED));
            if (self) {
                lore.add(Art.line("Это ты", Art.MUTED));
            } else if (viewerIsCreator) {
                lore.add(Component.empty());
                lore.add(Art.hint("ЛКМ", "сделать участником"));
                lore.add(Art.hint("ПКМ", "убрать из привата"));
                action = t -> later(() -> {
                    if (t == ClickType.RIGHT) plugin.dialogs().confirmRemove(viewer, ref, id);
                    else if (t == ClickType.LEFT) plugin.demote(viewer, ref, id);
                });
            } else {
                lore.add(Art.line("Совладельцев меняет только хозяин.", Art.MUTED));
            }
        } else {
            lore.add(Art.line("Участник", Art.RIND));
            lore.add(Art.line("Строит, ломает, открывает сундуки.", Art.MUTED));
            lore.add(Component.empty());
            lore.add(Art.hint("ЛКМ", "сделать совладельцем"));
            lore.add(Art.hint("ПКМ", "убрать из привата"));
            action = t -> later(() -> {
                if (t == ClickType.RIGHT) plugin.dialogs().confirmRemove(viewer, ref, id);
                else if (t == ClickType.LEFT) plugin.dialogs().confirmPromote(viewer, ref, id);
            });
        }
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(id));
            meta.displayName(Art.name(nick, isCreator || owner ? Art.LAMP : Art.CREAM));
            meta.lore(lore);
            if (fancy) meta.setTooltipStyle(Art.TOOLTIP);
        });
        set(slot, head, action);
    }

    // ================================================================= помощники

    static boolean pvpAllowed(ProtectedRegion wg) {
        return wg.getFlag(Flags.PVP) == StateFlag.State.ALLOW;
    }

    private static UUID firstOwner(PSRegion r) {
        List<UUID> o = r.getOwners();
        return o.isEmpty() ? null : o.getFirst();
    }

    /** Хозяин, затем совладельцы, затем участники — по алфавиту. */
    private static List<UUID> people(PSRegion r, UUID creator) {
        Comparator<UUID> byName = Comparator.comparing(id -> ArbuzikClaims.name(id).toLowerCase(java.util.Locale.ROOT));
        List<UUID> owners = new ArrayList<>(r.getOwners());
        owners.sort(byName);
        if (creator != null && owners.remove(creator)) owners.addFirst(creator);
        List<UUID> members = new ArrayList<>(r.getMembers().stream().filter(id -> !r.isOwner(id)).toList());
        members.sort(byName);
        owners.addAll(members);
        return owners;
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    private void sound(Sound s, float pitch) {
        viewer.playSound(viewer, s, 0.8f, pitch);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
