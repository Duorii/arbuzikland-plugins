package fun.arbuzikland.fishing.model;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/** Все виды рыбы (fish.yml), с быстрым поиском по водоёму и редкости. */
public final class Catalog {

    private final Map<String, FishType> byId = new LinkedHashMap<>();
    private final Map<Water, Map<Rarity, List<FishType>>> byWater = new EnumMap<>(Water.class);

    public static Catalog load(YamlConfiguration yml, Map<Rarity, Long> defaultPrices, Logger log) {
        Catalog c = new Catalog();
        ConfigurationSection root = yml.getConfigurationSection("fish");
        if (root == null) {
            log.warning("fish.yml пустой: рыбы нет.");
            return c;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Rarity rarity = Rarity.parse(s.getString("rarity", "common"));
            if (rarity == null) {
                log.warning("fish.yml: у " + id + " непонятная редкость");
                continue;
            }
            Set<Water> waters = EnumSet.noneOf(Water.class);
            for (String w : s.getStringList("waters")) {
                Water water = Water.parse(w);
                if (water == null) {
                    log.warning("fish.yml: у " + id + " непонятный водоём " + w);
                } else {
                    waters.add(water);
                }
            }
            if (waters.isEmpty()) {
                log.warning("fish.yml: у " + id + " нет водоёмов — пропускаю");
                continue;
            }
            List<Double> len = s.getDoubleList("length");
            List<Double> wt = s.getDoubleList("weight");
            if (len.size() != 2 || wt.size() != 2) {
                log.warning("fish.yml: у " + id + " length и weight должны быть [от, до]");
                continue;
            }
            Material fallback = Material.matchMaterial(s.getString("vanilla", "COD"));
            if (fallback == null || !fallback.isItem()) {
                fallback = Material.COD;
            }
            FishType.When when;
            try {
                when = FishType.When.valueOf(s.getString("when", "any").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                when = FishType.When.ANY;
            }
            FishType f = new FishType(id.toLowerCase(Locale.ROOT), s.getString("name", id), rarity, waters,
                    len.get(0), len.get(1), wt.get(0), wt.get(1),
                    s.getLong("price", defaultPrices.getOrDefault(rarity, 10L)),
                    fallback, when, s.getString("description", ""));
            c.byId.put(f.id(), f);
            for (Water w : waters) {
                c.byWater.computeIfAbsent(w, k -> new EnumMap<>(Rarity.class))
                        .computeIfAbsent(rarity, k -> new ArrayList<>()).add(f);
            }
        }
        return c;
    }

    public FishType get(String id) {
        return id == null ? null : byId.get(id);
    }

    public List<FishType> all() {
        return List.copyOf(byId.values());
    }

    public int size() {
        return byId.size();
    }

    public List<FishType> in(Water water, Rarity rarity) {
        Map<Rarity, List<FishType>> m = byWater.get(water);
        if (m == null) {
            return Collections.emptyList();
        }
        return m.getOrDefault(rarity, Collections.emptyList());
    }

    /** Все рыбы водоёма по порядку редкости (для коллекции). */
    public List<FishType> in(Water water) {
        List<FishType> out = new ArrayList<>();
        for (Rarity r : Rarity.values()) {
            out.addAll(in(water, r));
        }
        return out;
    }
}
