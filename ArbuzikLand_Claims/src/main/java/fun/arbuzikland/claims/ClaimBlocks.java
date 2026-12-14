package fun.arbuzikland.claims;

import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import dev.espi.protectionstones.ProtectionStones;
import dev.espi.protectionstones.PSProtectBlock;
import org.bukkit.Material;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class ClaimBlocks implements Listener {
    private static final String CRAFT_PERMISSION = "arbuzik.claims.craft";
    private static final String LARGE_ALIAS = "arbuzik-large";

    private final JavaPlugin plugin;
    private final NamespacedKey recipeKey;

    ClaimBlocks(JavaPlugin plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, "large_claim");
    }

    void register() throws IOException {
        var protectionStones = ProtectionStones.getInstance();
        Path blocks = protectionStones.getDataFolder().toPath().resolve("blocks");
        boolean wroteOre = installIfMissing(blocks, Material.EMERALD_ORE, "arbuzik-emerald-ore.toml");
        boolean wroteLarge = installIfMissing(blocks, Material.EMERALD_BLOCK, "arbuzik-emerald-block.toml");
        if (wroteOre || wroteLarge) {
            ProtectionStones.loadConfig(true);
        }
        applyClaimDefaults();
        PSProtectBlock ore = options(Material.EMERALD_ORE);
        PSProtectBlock large = options(Material.EMERALD_BLOCK);
        if (ore == null || !isManagedLarge(large)) {
            plugin.getLogger().warning("Крафт отключён. Проверьте конфиги изумрудной руды и тип EMERALD_BLOCK с alias arbuzik-large.");
            return;
        }
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, large.createItem());
        recipe.shape("NGN", "GOG", "NGN");
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        recipe.setIngredient('G', Material.GOLD_INGOT);
        if (ore.restrictObtaining) {
            recipe.setIngredient('O', new RecipeChoice.ExactChoice(ore.createItem()));
        } else {
            recipe.setIngredient('O', Material.EMERALD_ORE);
        }
        if (!plugin.getServer().addRecipe(recipe)) {
            plugin.getLogger().warning("Не удалось зарегистрировать рецепт большого привата.");
        }
    }

    void unregister() {
        plugin.getServer().removeRecipe(recipeKey);
    }

    private boolean installIfMissing(Path blocks, Material material, String filename) throws IOException {
        Path path = blocks.resolve(filename);
        if (options(material) != null || Files.exists(path)) {
            return false;
        }
        Files.createDirectories(blocks);
        try (InputStream resource = plugin.getResource(filename)) {
            if (resource == null) {
                throw new IOException("Отсутствует " + filename + " в JAR");
            }
            Files.copy(resource, path);
        }
        return true;
    }

    private static PSProtectBlock options(Material type) {
        return ProtectionStones.getBlockOptions(type.name());
    }

    private static boolean isManagedLarge(PSProtectBlock block) {
        return block != null && LARGE_ALIAS.equals(block.alias) && block.restrictObtaining
                && !block.allowCraftWithCustomRecipe;
    }

    private static void applyClaimDefaults() {
        PSProtectBlock ore = options(Material.EMERALD_ORE);
        if (ore != null) {
            setRadius(ore, 12);
            ore.allowUseInCrafting = true;
        }
        PSProtectBlock large = options(Material.EMERALD_BLOCK);
        if (isManagedLarge(large)) {
            setRadius(large, 24);
        }
    }

    private static void setRadius(PSProtectBlock block, int radius) {
        block.xRadius = radius;
        block.zRadius = radius;
        block.yRadius = -1;
        block.chunkRadius = -1;
        block.regionFlags.put(Flags.PVP, StateFlag.State.DENY);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void beforePlace(BlockPlaceEvent event) {
        Material material = event.getBlockPlaced().getType();
        if (material == Material.EMERALD_ORE || material == Material.EMERALD_BLOCK) {
            applyClaimDefaults();
        }
    }

    private boolean isLargeRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && recipeKey.equals(keyed.getKey());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepareCraft(PrepareItemCraftEvent event) {
        if (isLargeRecipe(event.getRecipe()) && !event.getView().getPlayer().hasPermission(CRAFT_PERMISSION)) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void craft(CraftItemEvent event) {
        if (isLargeRecipe(event.getRecipe()) && !event.getWhoClicked().hasPermission(CRAFT_PERMISSION)) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                player.sendMessage("Для крафта большого привата нужен ранг Воин.");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void autoCraft(CrafterCraftEvent event) {
        if (isLargeRecipe(event.getRecipe())) {
            event.setCancelled(true);
        }
    }
}
