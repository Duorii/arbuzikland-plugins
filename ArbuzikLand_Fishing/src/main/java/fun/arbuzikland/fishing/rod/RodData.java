package fun.arbuzikland.fishing.rod;

import fun.arbuzikland.fishing.util.Keys;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Что стоит на удочке: снасти, приманка (с запасом) и рыбацкие зачарования. Хранится в PDC самой удочки. */
public final class RodData {

    public static final int MAX_BAIT = 64;

    private final EnumMap<Slot, Gear> gear = new EnumMap<>(Slot.class);
    private int baitCount;
    private final EnumMap<FishEnchant, Integer> enchants = new EnumMap<>(FishEnchant.class);

    public static boolean isRod(ItemStack it) {
        return it != null && it.getType() == Material.FISHING_ROD;
    }

    public static RodData of(ItemStack rod) {
        RodData d = new RodData();
        if (!isRod(rod)) {
            return d;
        }
        PersistentDataContainerView pdc = rod.getPersistentDataContainer();
        put(d, Slot.FLOAT, pdc.get(Keys.ROD_FLOAT, PersistentDataType.STRING));
        put(d, Slot.LINE, pdc.get(Keys.ROD_LINE, PersistentDataType.STRING));
        put(d, Slot.HOOK, pdc.get(Keys.ROD_HOOK, PersistentDataType.STRING));
        put(d, Slot.BAIT, pdc.get(Keys.ROD_BAIT, PersistentDataType.STRING));
        d.baitCount = d.gear.containsKey(Slot.BAIT) ? pdc.getOrDefault(Keys.ROD_BAIT_COUNT, PersistentDataType.INTEGER, 0) : 0;
        if (d.baitCount <= 0) {
            d.gear.remove(Slot.BAIT);
            d.baitCount = 0;
        }
        String raw = pdc.get(Keys.ROD_ENCHANTS, PersistentDataType.STRING);
        if (raw != null) {
            for (String part : raw.split(",")) {
                String[] kv = part.split("=");
                if (kv.length != 2) {
                    continue;
                }
                FishEnchant e = FishEnchant.parse(kv[0]);
                try {
                    if (e != null) {
                        d.enchants.put(e, Math.max(1, Math.min(e.maxLevel(), Integer.parseInt(kv[1]))));
                    }
                } catch (NumberFormatException ignored) {
                    // пропускаем битое
                }
            }
        }
        return d;
    }

    private static void put(RodData d, Slot slot, String key) {
        Gear g = Gear.parse(key);
        if (g != null && g.slot() == slot) {
            d.gear.put(slot, g);
        }
    }

    public Gear get(Slot s) { return gear.get(s); }

    public void set(Slot s, Gear g) {
        if (g == null) {
            gear.remove(s);
            if (s == Slot.BAIT) {
                baitCount = 0;
            }
        } else {
            gear.put(s, g);
        }
    }

    public int baitCount() { return baitCount; }

    public void baitCount(int n) {
        baitCount = Math.max(0, Math.min(MAX_BAIT, n));
        if (baitCount == 0) {
            gear.remove(Slot.BAIT);
        }
    }

    public Map<FishEnchant, Integer> enchants() { return enchants; }

    public int level(FishEnchant e) {
        return enchants.getOrDefault(e, 0);
    }

    // ----------------------------------------------------------------- суммарные бонусы снастей и чар

    public double bite(boolean night) {
        double v = level(FishEnchant.KEEN_FLOAT) * 0.08;
        for (Gear g : gear.values()) {
            v += g.bite() * (g.night() && night ? 2 : 1);
        }
        return v;
    }

    public double luck(boolean night, boolean sea) {
        double v = level(FishEnchant.DEEP_CALL) * 0.06;
        for (Gear g : gear.values()) {
            double k = 1;
            if (g.night() && night) k *= 2;
            if (g.sea() != null && sea) k *= 3;
            v += g.luck() * k;
        }
        return v;
    }

    public double size() {
        double v = level(FishEnchant.HEAVY_CATCH) * 0.05;
        for (Gear g : gear.values()) {
            v += g.size();
        }
        return v;
    }

    public double zone() {
        double v = 0;
        for (Gear g : gear.values()) {
            v += g.zone();
        }
        return v;
    }

    public double hold() {
        double v = level(FishEnchant.STEEL_GRIP) * 0.10;
        for (Gear g : gear.values()) {
            v += g.hold();
        }
        return v;
    }

    // ----------------------------------------------------------------- запись

    public void write(ItemStack rod) {
        if (!isRod(rod)) {
            return;
        }
        rod.editMeta(meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            setOrRemove(pdc, Keys.ROD_FLOAT, gear.get(Slot.FLOAT));
            setOrRemove(pdc, Keys.ROD_LINE, gear.get(Slot.LINE));
            setOrRemove(pdc, Keys.ROD_HOOK, gear.get(Slot.HOOK));
            setOrRemove(pdc, Keys.ROD_BAIT, gear.get(Slot.BAIT));
            if (baitCount > 0) {
                pdc.set(Keys.ROD_BAIT_COUNT, PersistentDataType.INTEGER, baitCount);
            } else {
                pdc.remove(Keys.ROD_BAIT_COUNT);
            }
            if (enchants.isEmpty()) {
                pdc.remove(Keys.ROD_ENCHANTS);
            } else {
                StringBuilder b = new StringBuilder();
                enchants.forEach((e, l) -> {
                    if (b.length() > 0) b.append(',');
                    b.append(e.key()).append('=').append(l);
                });
                pdc.set(Keys.ROD_ENCHANTS, PersistentDataType.STRING, b.toString());
            }
            meta.lore(lore());
            if (!enchants.isEmpty()) {
                meta.setEnchantmentGlintOverride(true);
            } else if (meta.hasEnchantmentGlintOverride()) {
                meta.setEnchantmentGlintOverride(null);
            }
        });
    }

    private static void setOrRemove(PersistentDataContainer pdc, org.bukkit.NamespacedKey key, Gear g) {
        if (g == null) {
            pdc.remove(key);
        } else {
            pdc.set(key, PersistentDataType.STRING, g.key());
        }
    }

    public List<Component> lore() {
        List<Component> l = new ArrayList<>();
        for (Slot s : Slot.values()) {
            Gear g = gear.get(s);
            String v = g == null ? "—" : g.title() + (s == Slot.BAIT ? " ×" + baitCount : "");
            l.add(Text.kv(s.title(), v, g == null ? Text.DIM : Text.CREAM));
        }
        if (!enchants.isEmpty()) {
            l.add(Component.empty());
            enchants.forEach((e, lvl) -> l.add(Text.line(e.titled(lvl), GearItems.ENCHANT)));
        }
        l.add(Component.empty());
        l.add(Text.hint("Shift + ЛКМ", "меню удочки"));
        return l;
    }
}
