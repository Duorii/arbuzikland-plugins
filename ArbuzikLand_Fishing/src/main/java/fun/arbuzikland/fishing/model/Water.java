package fun.arbuzikland.fishing.model;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;

import java.util.Locale;

/**
 * Водоём, в котором клюёт рыба. Определяется по биому под поплавком; глубоко под землёй без
 * неба — всегда «Пещерные озёра», что бы ни говорил биом.
 */
public enum Water {
    RIVER("Река", "в реке", TextColor.color(0x6FB7FF), Material.WATER_BUCKET),
    LAKE("Озеро", "в озере", TextColor.color(0x7FD6C8), Material.LILY_PAD),
    SWAMP("Болото", "на болоте", TextColor.color(0x8DA35A), Material.MANGROVE_ROOTS),
    OCEAN("Океан", "в океане", TextColor.color(0x4F8FE8), Material.KELP),
    WARM("Тёплое море", "в тёплом море", TextColor.color(0xFF9A6B), Material.BRAIN_CORAL),
    COLD("Холодные воды", "в холодных водах", TextColor.color(0xB8E4FF), Material.PACKED_ICE),
    DEEP("Глубины", "в глубинах", TextColor.color(0x5468C8), Material.PRISMARINE_SHARD),
    JUNGLE("Джунгли", "в джунглях", TextColor.color(0x5FD08A), Material.BAMBOO),
    CAVE("Пещерные озёра", "в пещере", TextColor.color(0x9C8CD8), Material.AMETHYST_SHARD),
    CHERRY("Вишнёвые пруды", "в вишнёвом пруду", TextColor.color(0xFF9EC8), Material.CHERRY_LEAVES),
    MUSHROOM("Грибные заводи", "в грибной заводи", TextColor.color(0xC88AA0), Material.RED_MUSHROOM);

    private final String title;
    private final String where;
    private final TextColor color;
    private final Material icon;

    Water(String title, String where, TextColor color, Material icon) {
        this.title = title;
        this.where = where;
        this.color = color;
        this.icon = icon;
    }

    public String title() { return title; }
    /** «в реке» — для фраз вроде «клюёт в реке». */
    public String where() { return where; }
    public TextColor color() { return color; }
    public Material icon() { return icon; }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Water parse(String s) {
        for (Water w : values()) {
            if (w.name().equalsIgnoreCase(s)) {
                return w;
            }
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    public static Water at(Block block, int caveDepthY) {
        Biome biome = block.getBiome();
        String id = biome.getKey().getKey();
        if (id.equals("lush_caves") || id.equals("dripstone_caves") || id.equals("deep_dark")) {
            return CAVE;
        }
        if (block.getY() < caveDepthY && block.getLightFromSky() < 4) {
            return CAVE;
        }
        return byBiome(id);
    }

    public static Water byBiome(String id) {
        if (id.contains("river")) return RIVER;
        if (id.equals("mushroom_fields")) return MUSHROOM;
        if (id.equals("cherry_grove") || id.equals("flower_forest") || id.equals("meadow")) return CHERRY;
        if (id.contains("swamp") || id.equals("pale_garden")) return SWAMP;
        if (id.contains("jungle") || id.equals("bamboo_jungle")) return JUNGLE;
        if (id.startsWith("deep_") && id.endsWith("ocean")) {
            if (id.contains("frozen") || id.contains("cold")) return COLD;
            return DEEP;
        }
        if (id.contains("ocean")) {
            if (id.contains("warm") || id.contains("lukewarm")) return WARM;
            if (id.contains("frozen") || id.contains("cold")) return COLD;
            return OCEAN;
        }
        if (id.contains("beach")) return id.contains("snowy") ? COLD : OCEAN;
        if (id.contains("snowy") || id.contains("frozen") || id.equals("ice_spikes") || id.equals("grove")) return COLD;
        return LAKE;
    }
}
