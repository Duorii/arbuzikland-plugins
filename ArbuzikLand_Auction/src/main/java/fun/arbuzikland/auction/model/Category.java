package fun.arbuzikland.auction.model;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Категории товаров. Переключаются кнопкой на панели аукциона (как сортировка).
 * Порядок проверки важен: предмет попадает в первую подходящую категорию (кроме «Все»).
 */
public enum Category {
    ALL("Все товары", "Весь прилавок сразу", Material.CHEST),
    ENCHANTED("Зачарованное", "Книги и вещи с чарами", Material.ENCHANTED_BOOK),
    WEAPONS("Оружие", "Мечи, луки, арбалеты, стрелы", Material.DIAMOND_SWORD),
    TOOLS("Инструменты", "Кирки, топоры, удочки…", Material.IRON_PICKAXE),
    ARMOR("Броня", "Шлемы, нагрудники, элитры, щиты", Material.DIAMOND_CHESTPLATE),
    POTIONS("Зелья", "Зелья и бутылочки опыта", Material.POTION),
    FOOD("Еда", "Всё, что можно съесть", Material.GOLDEN_CARROT),
    RESOURCES("Ресурсы и руды", "Слитки, алмазы, руды, мобьё", Material.DIAMOND),
    REDSTONE("Редстоун", "Механизмы и схемы", Material.REDSTONE),
    NATURE("Растения и ферма", "Саженцы, семена, цветы", Material.OAK_SAPLING),
    BLOCKS("Блоки", "Для стройки и декора", Material.BRICKS),
    OTHER("Остальное", "Всё, что не влезло выше", Material.BUNDLE);

    private static final Set<String> WEAPON_SUFFIXES = Set.of("_SWORD", "_SPEAR", "ARROW");
    private static final Set<String> WEAPONS_EXACT = Set.of("BOW", "CROSSBOW", "TRIDENT", "MACE", "WIND_CHARGE");
    private static final Set<String> TOOL_SUFFIXES = Set.of("_PICKAXE", "_AXE", "_SHOVEL", "_HOE");
    private static final Set<String> TOOLS_EXACT = Set.of("FISHING_ROD", "SHEARS", "FLINT_AND_STEEL", "BRUSH",
            "SPYGLASS", "CARROT_ON_A_STICK", "WARPED_FUNGUS_ON_A_STICK", "COMPASS", "RECOVERY_COMPASS", "CLOCK",
            "LEAD", "NAME_TAG", "BUCKET", "WATER_BUCKET", "LAVA_BUCKET", "SADDLE");
    private static final Set<String> ARMOR_SUFFIXES = Set.of("_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS", "_HORSE_ARMOR");
    private static final Set<String> ARMOR_EXACT = Set.of("ELYTRA", "SHIELD", "WOLF_ARMOR", "TOTEM_OF_UNDYING");
    private static final Set<String> RESOURCE_SUFFIXES = Set.of("_INGOT", "_NUGGET", "_DYE", "_ORE", "RAW_");
    private static final Set<String> RESOURCES_EXACT = Set.of("DIAMOND", "EMERALD", "COAL", "CHARCOAL", "LAPIS_LAZULI",
            "QUARTZ", "AMETHYST_SHARD", "NETHERITE_SCRAP", "ANCIENT_DEBRIS", "RAW_IRON", "RAW_GOLD", "RAW_COPPER",
            "STRING", "LEATHER", "FEATHER", "GUNPOWDER", "BONE", "SLIME_BALL", "ENDER_PEARL", "BLAZE_ROD", "BLAZE_POWDER",
            "GHAST_TEAR", "PAPER", "BOOK", "STICK", "FLINT", "CLAY_BALL", "BRICK", "GLOWSTONE_DUST", "ENDER_EYE",
            "PRISMARINE_SHARD", "PRISMARINE_CRYSTALS", "RABBIT_HIDE", "PHANTOM_MEMBRANE", "SHULKER_SHELL",
            "ECHO_SHARD", "BREEZE_ROD", "ARMADILLO_SCUTE", "TURTLE_SCUTE", "NETHER_STAR", "DRAGON_BREATH",
            "DIAMOND_BLOCK", "EMERALD_BLOCK", "IRON_BLOCK", "GOLD_BLOCK", "NETHERITE_BLOCK", "COAL_BLOCK", "LAPIS_BLOCK");
    private static final Set<String> REDSTONE_PARTS = Set.of("REDSTONE", "REPEATER", "COMPARATOR", "PISTON", "OBSERVER",
            "HOPPER", "DISPENSER", "DROPPER", "LEVER", "_BUTTON", "PRESSURE_PLATE", "DAYLIGHT", "TARGET", "TRIPWIRE",
            "RAIL", "TNT", "NOTE_BLOCK", "SCULK_SENSOR", "CRAFTER", "LIGHTNING_ROD", "_TRAPDOOR", "_DOOR", "_FENCE_GATE");
    private static final Set<String> NATURE_PARTS = Set.of("SAPLING", "SEEDS", "PROPAGULE", "_FLOWER", "TULIP", "DAISY",
            "POPPY", "DANDELION", "ORCHID", "ALLIUM", "BLUET", "CORNFLOWER", "LILY", "ROSE", "PEONY", "LILAC",
            "SUNFLOWER", "_LEAVES", "BONE_MEAL", "SUGAR_CANE", "CACTUS", "BAMBOO", "VINE", "MUSHROOM", "FUNGUS",
            "MOSS", "AZALEA", "FERN", "_GRASS", "KELP", "SEA_PICKLE", "CORAL", "NETHER_WART", "COCOA_BEANS",
            "PUMPKIN", "MELON", "WHEAT", "HAY_BLOCK", "EGG", "DRIPLEAF", "SPORE_BLOSSOM", "PITCHER", "TORCHFLOWER");

    private final String title;
    private final String description;
    private final Material icon;

    Category(String title, String description, Material icon) {
        this.title = title;
        this.description = description;
        this.icon = icon;
    }

    public String title() { return title; }
    public String description() { return description; }
    public Material icon() { return icon; }

    public Category next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** Категория, в которую попадает предмет (первая подходящая сверху вниз). */
    public static Category of(ItemStack item) {
        for (Category c : values()) {
            if (c != ALL && c != OTHER && c.test(item)) {
                return c;
            }
        }
        return OTHER;
    }

    public boolean matches(ItemStack item) {
        return this == ALL || of(item) == this;
    }

    private boolean test(ItemStack item) {
        Material m = item.getType();
        String n = m.name();
        return switch (this) {
            case ENCHANTED -> m == Material.ENCHANTED_BOOK || !item.getEnchantments().isEmpty();
            case WEAPONS -> WEAPONS_EXACT.contains(n) || any(n, WEAPON_SUFFIXES);
            case TOOLS -> TOOLS_EXACT.contains(n) || any(n, TOOL_SUFFIXES);
            case ARMOR -> ARMOR_EXACT.contains(n) || any(n, ARMOR_SUFFIXES);
            case POTIONS -> n.endsWith("POTION") || m == Material.EXPERIENCE_BOTTLE || m == Material.OMINOUS_BOTTLE;
            case FOOD -> m.isEdible();
            case RESOURCES -> RESOURCES_EXACT.contains(n) || any(n, RESOURCE_SUFFIXES);
            case REDSTONE -> any(n, REDSTONE_PARTS);
            case NATURE -> any(n, NATURE_PARTS);
            case BLOCKS -> m.isBlock();
            default -> false;
        };
    }

    private static boolean any(String name, Set<String> parts) {
        for (String p : parts) {
            if (name.contains(p)) {
                return true;
            }
        }
        return false;
    }
}
