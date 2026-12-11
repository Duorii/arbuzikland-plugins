package fun.arbuzikland.auction.model;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Фильтр по типу товара. Переключается кнопкой по кругу. */
public enum Category {
    ALL("Все товары", m -> true),
    BLOCKS("Блоки", m -> m.isBlock() && !isTool(m) && !isArmor(m)),
    TOOLS("Инструменты и оружие", Category::isTool),
    ARMOR("Броня", Category::isArmor),
    FOOD("Еда и зелья", m -> m.isEdible() || isPotion(m)),
    RESOURCES("Ресурсы", Category::isResource),
    OTHER("Остальное", m -> !m.isBlock() && !isTool(m) && !isArmor(m) && !m.isEdible() && !isPotion(m) && !isResource(m));

    private static final Set<String> TOOL_SUFFIXES = Set.of("_SWORD", "_PICKAXE", "_AXE", "_SHOVEL", "_HOE", "_SPEAR");
    private static final Set<String> TOOLS_EXACT = Set.of("BOW", "CROSSBOW", "TRIDENT", "MACE", "FISHING_ROD",
            "SHEARS", "FLINT_AND_STEEL", "BRUSH", "SPYGLASS", "CARROT_ON_A_STICK", "WARPED_FUNGUS_ON_A_STICK");
    private static final Set<String> ARMOR_SUFFIXES = Set.of("_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS", "_HORSE_ARMOR");
    private static final Set<String> ARMOR_EXACT = Set.of("ELYTRA", "SHIELD", "TURTLE_HELMET", "WOLF_ARMOR");
    private static final Set<String> RESOURCE_SUFFIXES = Set.of("_INGOT", "_NUGGET", "_DYE");
    private static final Set<String> RESOURCES_EXACT = Set.of("DIAMOND", "EMERALD", "COAL", "CHARCOAL", "LAPIS_LAZULI",
            "REDSTONE", "QUARTZ", "AMETHYST_SHARD", "NETHERITE_SCRAP", "RAW_IRON", "RAW_GOLD", "RAW_COPPER",
            "STRING", "LEATHER", "FEATHER", "GUNPOWDER", "BONE", "SLIME_BALL", "ENDER_PEARL", "BLAZE_ROD",
            "GHAST_TEAR", "PAPER", "BOOK", "STICK", "FLINT", "CLAY_BALL", "BRICK", "GLOWSTONE_DUST",
            "PRISMARINE_SHARD", "PRISMARINE_CRYSTALS", "RABBIT_HIDE", "PHANTOM_MEMBRANE", "SHULKER_SHELL",
            "ECHO_SHARD", "BREEZE_ROD", "ARMADILLO_SCUTE", "TURTLE_SCUTE", "EXPERIENCE_BOTTLE", "NETHER_STAR");

    private final String title;
    private final Predicate<Material> test;

    Category(String title, Predicate<Material> test) {
        this.title = title;
        this.test = test;
    }

    public String title() { return title; }

    public boolean matches(ItemStack item) {
        return test.test(item.getType());
    }

    public Category next() {
        return values()[(ordinal() + 1) % values().length];
    }

    private static boolean isTool(Material m) {
        String n = m.name();
        return TOOLS_EXACT.contains(n) || TOOL_SUFFIXES.stream().anyMatch(n::endsWith);
    }

    private static boolean isArmor(Material m) {
        String n = m.name();
        return ARMOR_EXACT.contains(n) || ARMOR_SUFFIXES.stream().anyMatch(n::endsWith);
    }

    private static boolean isPotion(Material m) {
        String n = m.name().toUpperCase(Locale.ROOT);
        return n.endsWith("POTION") || n.equals("TIPPED_ARROW") || n.equals("OMINOUS_BOTTLE");
    }

    private static boolean isResource(Material m) {
        String n = m.name();
        return RESOURCES_EXACT.contains(n) || RESOURCE_SUFFIXES.stream().anyMatch(n::endsWith);
    }
}
