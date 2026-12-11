package fun.arbuzikland.fishing.fish;

import fun.arbuzikland.fishing.model.Catalog;
import fun.arbuzikland.fishing.model.FishType;
import fun.arbuzikland.fishing.model.Water;
import fun.arbuzikland.fishing.util.Art;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Keys;
import fun.arbuzikland.fishing.util.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.persistence.PersistentDataType;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Рыба как предмет: всё о ней хранится в PDC, описание собирается из этих данных. */
public final class FishItems {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private FishItems() {}

    public static ItemStack create(CaughtFish f, boolean models, ZoneId zone) {
        FishType t = f.type();
        ItemStack it = new ItemStack(t.fallback());
        // рыбу нельзя съесть по ошибке: она для продажи и коллекции
        it.unsetData(DataComponentTypes.CONSUMABLE);
        it.editMeta(meta -> {
            meta.displayName(Component.text(t.name(), t.rarity().color()).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore(f, zone));
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (models) {
                meta.setItemModel(Art.fish(t.id()));
                meta.setTooltipStyle(Art.tooltip(t.rarity()));
            }
            if (f.trophy() || t.rarity().ordinal() >= 4) {
                meta.setEnchantmentGlintOverride(true);
            }
            var pdc = meta.getPersistentDataContainer();
            pdc.set(Keys.FISH, PersistentDataType.STRING, t.id());
            pdc.set(Keys.LENGTH, PersistentDataType.DOUBLE, f.length());
            pdc.set(Keys.WEIGHT, PersistentDataType.DOUBLE, f.weight());
            pdc.set(Keys.PRICE, PersistentDataType.LONG, f.price());
            pdc.set(Keys.CATCHER, PersistentDataType.STRING, f.catcher());
            pdc.set(Keys.CAUGHT_AT, PersistentDataType.LONG, f.at());
            pdc.set(Keys.WATER, PersistentDataType.STRING, f.water().key());
            if (f.trophy()) {
                pdc.set(Keys.TROPHY, PersistentDataType.BOOLEAN, true);
            }
        });
        return it;
    }

    public static List<Component> lore(CaughtFish f, ZoneId zone) {
        FishType t = f.type();
        List<Component> l = new ArrayList<>();
        l.add(Text.line(t.rarity().stars() + " " + t.rarity().title() + " рыба", t.rarity().color()));
        if (!t.description().isEmpty()) {
            l.add(Component.text(t.description(), Text.DIM).decoration(TextDecoration.ITALIC, true));
        }
        l.add(Component.empty());
        l.add(Text.kv("Длина", Fmt.cm(f.length()), Text.CREAM));
        l.add(Text.kv("Вес", Fmt.kg(f.weight()), Text.CREAM));
        l.add(Text.kv("Где", f.water().title(), f.water().color()));
        l.add(Text.kv("Поймал", f.catcher() + ", " + DATE.format(Instant.ofEpochMilli(f.at()).atZone(zone)), Text.MUTED));
        if (f.trophy()) {
            l.add(Text.line("✦ Трофей — крупнее почти всех сородичей", Text.LAMP));
        }
        l.add(Component.empty());
        l.add(Text.kv("Скупщик даст", Text.coins(f.price()), Text.COIN));
        return l;
    }

    public static boolean isFish(ItemStack it) {
        return it != null && !it.isEmpty() && it.getPersistentDataContainer().has(Keys.FISH, PersistentDataType.STRING);
    }

    public static CaughtFish read(ItemStack it, Catalog catalog) {
        if (it == null || it.isEmpty()) {
            return null;
        }
        PersistentDataContainerView pdc = it.getPersistentDataContainer();
        FishType t = catalog.get(pdc.get(Keys.FISH, PersistentDataType.STRING));
        if (t == null) {
            return null;
        }
        Water w = Water.parse(pdc.getOrDefault(Keys.WATER, PersistentDataType.STRING, t.waters().iterator().next().key()));
        if (w == null) {
            w = t.waters().iterator().next();
        }
        return new CaughtFish(t,
                pdc.getOrDefault(Keys.LENGTH, PersistentDataType.DOUBLE, t.minLength()),
                pdc.getOrDefault(Keys.WEIGHT, PersistentDataType.DOUBLE, t.minWeight()),
                pdc.getOrDefault(Keys.PRICE, PersistentDataType.LONG, 1L),
                pdc.getOrDefault(Keys.CATCHER, PersistentDataType.STRING, "?"),
                pdc.getOrDefault(Keys.CAUGHT_AT, PersistentDataType.LONG, 0L),
                w,
                pdc.has(Keys.TROPHY, PersistentDataType.BOOLEAN));
    }
}
