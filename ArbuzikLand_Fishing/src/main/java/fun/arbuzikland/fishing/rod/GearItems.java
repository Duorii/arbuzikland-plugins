package fun.arbuzikland.fishing.rod;

import fun.arbuzikland.fishing.util.Art;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Keys;
import fun.arbuzikland.fishing.util.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Предметы-снасти и книги рыбацких зачарований. */
public final class GearItems {

    public static final TextColor ENCHANT = TextColor.color(0xC08CFF);

    private GearItems() {}

    public static ItemStack gear(Gear g, int amount, boolean models) {
        ItemStack it = new ItemStack(g.fallback(), Math.max(1, amount));
        it.unsetData(DataComponentTypes.CONSUMABLE);
        it.editMeta(meta -> {
            meta.displayName(Text.line(g.title(), Text.CREAM));
            meta.lore(gearLore(g, true));
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (models) {
                meta.setItemModel(Art.gear(g.key()));
                meta.setTooltipStyle(Art.tooltip());
            }
            meta.setMaxStackSize(64);
            meta.getPersistentDataContainer().set(Keys.GEAR, PersistentDataType.STRING, g.key());
        });
        return it;
    }

    public static List<Component> gearLore(Gear g, boolean howTo) {
        List<Component> l = new ArrayList<>();
        l.add(Text.line(g.slot().title() + (g.slot() == Slot.BAIT ? " · расходуется по одной за рыбу" : ""), Text.MUTED));
        l.add(Component.text(g.description(), Text.DIM).decoration(TextDecoration.ITALIC, true));
        l.add(Component.empty());
        l.addAll(bonuses(g.bite(), g.luck(), g.size(), g.zone(), g.hold()));
        if (g.night()) {
            l.add(Text.line("☾ Ночью бонус вдвое больше", Text.LAMP));
        }
        if (g.sea() != null) {
            l.add(Text.line("≈ В морях удача втрое больше", Text.LAMP));
        }
        if (howTo) {
            l.add(Component.empty());
            l.add(Text.hint("Shift + ЛКМ удочкой", "открыть меню и поставить"));
        }
        return l;
    }

    public static List<Component> bonuses(double bite, double luck, double size, double zone, double hold) {
        List<Component> l = new ArrayList<>();
        if (bite != 0) l.add(Text.kv("Скорость клёва", Fmt.pct(bite), Text.RIND));
        if (luck != 0) l.add(Text.kv("Удача", Fmt.pct(luck), Text.RIND));
        if (size != 0) l.add(Text.kv("Размер рыбы", Fmt.pct(size), Text.RIND));
        if (zone != 0) l.add(Text.kv("Ширина зоны", Fmt.pct(zone), Text.RIND));
        if (hold != 0) l.add(Text.kv("Хватка", Fmt.pct(hold), Text.RIND));
        return l;
    }

    public static Gear gearOf(ItemStack it) {
        if (it == null || it.isEmpty()) {
            return null;
        }
        return Gear.parse(it.getPersistentDataContainer().get(Keys.GEAR, PersistentDataType.STRING));
    }

    public static ItemStack book(FishEnchant e, int level, boolean models) {
        ItemStack it = new ItemStack(Material.BOOK);
        it.editMeta(meta -> {
            meta.displayName(Text.line("Рыбацкая книга: " + e.titled(level), ENCHANT));
            List<Component> l = new ArrayList<>();
            l.add(Text.line(e.summary(), Text.CREAM));
            l.add(Text.line(e.perLevel(), Text.MUTED));
            l.add(Component.empty());
            l.add(Component.text("Нашлась в сундуке древнего данжа.", Text.DIM).decoration(TextDecoration.ITALIC, true));
            l.add(Component.empty());
            l.add(Text.hint("Shift + ЛКМ удочкой", "открыть меню и кликнуть книгой"));
            meta.lore(l);
            meta.setEnchantmentGlintOverride(true);
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (models) {
                meta.setItemModel(Art.gear("book"));
                meta.setTooltipStyle(Art.tooltip());
            }
            var pdc = meta.getPersistentDataContainer();
            pdc.set(Keys.BOOK, PersistentDataType.STRING, e.key());
            pdc.set(Keys.BOOK_LEVEL, PersistentDataType.INTEGER, level);
        });
        return it;
    }

    public record Book(FishEnchant enchant, int level) {}

    public static Book bookOf(ItemStack it) {
        if (it == null || it.isEmpty()) {
            return null;
        }
        var pdc = it.getPersistentDataContainer();
        FishEnchant e = FishEnchant.parse(pdc.get(Keys.BOOK, PersistentDataType.STRING));
        if (e == null) {
            return null;
        }
        int lvl = pdc.getOrDefault(Keys.BOOK_LEVEL, PersistentDataType.INTEGER, 1);
        return new Book(e, Math.max(1, Math.min(e.maxLevel(), lvl)));
    }

    /** Наш ли это предмет (снасть или книга) — такие нельзя ставить, есть и т. п. */
    public static boolean isOurs(ItemStack it) {
        if (it == null || it.isEmpty()) {
            return false;
        }
        var pdc = it.getPersistentDataContainer();
        return pdc.has(Keys.GEAR, PersistentDataType.STRING) || pdc.has(Keys.BOOK, PersistentDataType.STRING)
                || pdc.has(Keys.FISH, PersistentDataType.STRING);
    }
}
