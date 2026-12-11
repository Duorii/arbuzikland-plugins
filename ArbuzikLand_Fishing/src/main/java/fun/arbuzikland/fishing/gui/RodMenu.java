package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.model.Water;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.rod.Slot;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.skill.Skill;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Меню удочки (Shift + ЛКМ): гнёзда поплавка, лески, крючка и приманки, рыбацкие зачарования
 * и итоговые характеристики. Снасть ставится кликом по ней в своём инвентаре.
 */
public final class RodMenu extends Menu {

    static final int ROD = 19;
    static final int[] SOCKETS = {21, 22, 23, 24};
    static final int STATS = 25;
    static final int[] ENCHANTS = {37, 38, 39, 40, 41, 42, 43};

    private final int rodSlot;

    public RodMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
        this.rodSlot = viewer.getInventory().getHeldItemSlot();
    }

    @Override
    protected Background background() { return Background.ROD; }

    @Override
    protected String titleText() { return "Удочка"; }

    private ItemStack rod() {
        ItemStack it = viewer.getInventory().getItem(rodSlot);
        return RodData.isRod(it) ? it : null;
    }

    @Override
    protected boolean alive() {
        return rod() != null && viewer.getInventory().getHeldItemSlot() == rodSlot;
    }

    @Override
    protected void draw() {
        ItemStack rod = rod();
        if (rod == null) {
            return;
        }
        RodData data = RodData.of(rod);

        ItemStack show = rod.clone();
        set(ROD, show);

        Icon[] empty = {Icon.EMPTY_FLOAT, Icon.EMPTY_LINE, Icon.EMPTY_HOOK, Icon.EMPTY_BAIT};
        String[] what = {
                "Ускоряет поклёвку.",
                "Рыба медленнее срывается.",
                "Шире зелёная зона, больше удачи.",
                "Расходуется: одна штука за рыбу."};
        Slot[] slots = Slot.values();
        for (int i = 0; i < slots.length; i++) {
            Slot s = slots[i];
            Gear g = data.get(s);
            if (g == null) {
                set(SOCKETS[i], Items.button(fancy, empty[i], Items.title(s.title() + ": пусто", Text.MUTED), List.of(
                        Text.line(what[i], Text.MUTED),
                        Component.empty(),
                        Text.hint("ЛКМ по снасти в инвентаре", "поставить"),
                        Text.line("Купить можно в лавке рыбака.", Text.DIM))));
            } else {
                int count = s == Slot.BAIT ? data.baitCount() : 1;
                List<Component> lore = new ArrayList<>(GearItems.gearLore(g, false));
                lore.add(Component.empty());
                if (s == Slot.BAIT) {
                    lore.add(Text.kv("Осталось", count + " шт.", Text.CREAM));
                }
                lore.add(Text.hint("ЛКМ", "снять в инвентарь"));
                ItemStack it = Items.decorate(GearItems.gear(g, count, plugin.models()),
                        Items.title(s.title() + ": " + g.title()), lore);
                final Slot fs = s;
                set(SOCKETS[i], it, t -> takeOff(fs));
            }
        }

        set(STATS, Items.button(fancy, Icon.STATS, Items.title("Характеристики"), stats(data, rod)));

        int i = 0;
        for (Map.Entry<FishEnchant, Integer> e : data.enchants().entrySet()) {
            if (i >= ENCHANTS.length) {
                break;
            }
            FishEnchant en = e.getKey();
            set(ENCHANTS[i++], Items.button(fancy, Icon.ENCHANT, Items.title(en.titled(e.getValue()), GearItems.ENCHANT),
                    List.of(Text.line(en.summary(), Text.CREAM), Text.line(en.perLevel(), Text.MUTED))));
        }
        while (i < ENCHANTS.length) {
            set(ENCHANTS[i++], Items.button(fancy, Icon.EMPTY_ENCHANT, Items.title("Место для зачарования", Text.MUTED),
                    List.of(Text.line("Рыбацкие книги лежат в сундуках данжей:", Text.MUTED),
                            Text.line("подземелья, шахты, затонувшие корабли,", Text.MUTED),
                            Text.line("древний город, испытания и другие.", Text.MUTED),
                            Component.empty(),
                            Text.hint("ЛКМ по книге в инвентаре", "наложить"))));
        }

        set(45, Items.button(fancy, Icon.BACK, Items.title("Назад"), List.of()), t -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
        set(49, Items.button(fancy, Icon.HELP, Items.title("Как ставить снасти"), List.of(
                Text.line("Кликни снастью или приманкой", Text.CREAM),
                Text.line("в своём инвентаре — она встанет", Text.CREAM),
                Text.line("в нужное гнездо. Старая вернётся.", Text.CREAM),
                Component.empty(),
                Text.line("Приманки можно доложить до " + RodData.MAX_BAIT + " шт.", Text.MUTED),
                Text.line("Книгу — так же кликом, и чара ляжет на удочку.", Text.MUTED))));
        set(53, Items.button(fancy, Icon.SHOP, Items.title("Лавка рыбака"), List.of(Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new ShopMenu(plugin, viewer));
        });
    }

    private List<Component> stats(RodData data, ItemStack rod) {
        Profile prof = plugin.profile(viewer);
        boolean night = FishingService.isNight(viewer.getWorld());
        Water here = Water.at(viewer.getLocation().getBlock(), plugin.settings().caveDepthY());
        List<Component> l = new ArrayList<>();
        l.add(Text.line("Вместе со снастями, чарами и навыками:", Text.MUTED));
        l.add(Text.kv("Скорость клёва", Fmt.pct(plugin.service().biteBonus(data, prof, night)), Text.RIND));
        l.add(Text.kv("Удача", Fmt.pct(plugin.service().luck(viewer, rod, data, prof, here, night)), Text.RIND));
        l.add(Text.kv("Размер рыбы", Fmt.pct(plugin.service().sizeBonus(data, prof)), Text.RIND));
        l.add(Text.kv("Ширина зоны", Fmt.pct(data.zone()), Text.RIND));
        l.add(Text.kv("Хватка", Fmt.pct(plugin.service().hold(data, prof)), Text.RIND));
        l.add(Text.kv("Цена у скупщика", Fmt.pct(prof.bonus(Skill.TRADER)), Text.COIN));
        l.add(Component.empty());
        l.add(Text.kv("Ты сейчас у воды", here.title(), here.color()));
        l.add(Text.line(night ? "Ночь: светлячки и светящиеся поплавки сильнее" : "День", Text.DIM));
        return l;
    }

    private void takeOff(Slot s) {
        ItemStack rod = rod();
        if (rod == null) {
            return;
        }
        RodData data = RodData.of(rod);
        Gear g = data.get(s);
        if (g == null) {
            return;
        }
        int count = s == Slot.BAIT ? data.baitCount() : 1;
        data.set(s, null);
        data.write(rod);
        FishingService.give(viewer, GearItems.gear(g, count, plugin.models()));
        plugin.sound(viewer, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.2f);
        refresh();
    }

    @Override
    public void clickBottom(int slot, ItemStack item, ClickType type) {
        if (item == null || item.isEmpty()) {
            return;
        }
        ItemStack rod = rod();
        if (rod == null) {
            close();
            return;
        }
        if (slot == rodSlot) {
            return;
        }
        Gear g = GearItems.gearOf(item);
        if (g != null) {
            install(rod, slot, item, g);
            return;
        }
        GearItems.Book book = GearItems.bookOf(item);
        if (book != null) {
            enchant(rod, slot, item, book);
        }
    }

    private void install(ItemStack rod, int slot, ItemStack item, Gear g) {
        RodData data = RodData.of(rod);
        Gear old = data.get(g.slot());
        if (g.slot() == Slot.BAIT) {
            int have = old == g ? data.baitCount() : 0;
            int room = RodData.MAX_BAIT - have;
            if (room <= 0) {
                error();
                viewer.sendActionBar(Text.line("Больше " + RodData.MAX_BAIT + " приманок не влезет", Text.BAD));
                return;
            }
            int take = Math.min(room, item.getAmount());
            if (old != null && old != g) {
                FishingService.give(viewer, GearItems.gear(old, data.baitCount(), plugin.models()));
            }
            data.set(Slot.BAIT, g);
            data.baitCount(have + take);
            data.write(rod);
            item.setAmount(item.getAmount() - take);
            viewer.getInventory().setItem(slot, item.getAmount() > 0 ? item : null);
        } else {
            if (old == g) {
                error();
                viewer.sendActionBar(Text.line("Такая снасть уже стоит", Text.MUTED));
                return;
            }
            data.set(g.slot(), g);
            data.write(rod);
            item.setAmount(item.getAmount() - 1);
            viewer.getInventory().setItem(slot, item.getAmount() > 0 ? item : null);
            if (old != null) {
                FishingService.give(viewer, GearItems.gear(old, 1, plugin.models()));
            }
        }
        plugin.sound(viewer, Sound.ITEM_ARMOR_EQUIP_CHAIN, 1.3f);
        viewer.sendActionBar(Text.line(g.slot().title() + ": " + g.title(), Text.RIND));
        refresh();
    }

    private void enchant(ItemStack rod, int slot, ItemStack item, GearItems.Book book) {
        RodData data = RodData.of(rod);
        int have = data.level(book.enchant());
        if (have >= book.level()) {
            error();
            viewer.sendActionBar(Text.line("На удочке уже есть «" + book.enchant().titled(have) + "»", Text.MUTED));
            return;
        }
        data.enchants().put(book.enchant(), book.level());
        data.write(rod);
        item.setAmount(item.getAmount() - 1);
        viewer.getInventory().setItem(slot, item.getAmount() > 0 ? item : null);
        plugin.sound(viewer, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.1f);
        viewer.sendActionBar(Text.line("Удочка зачарована: " + book.enchant().titled(book.level()), GearItems.ENCHANT));
        refresh();
    }
}
