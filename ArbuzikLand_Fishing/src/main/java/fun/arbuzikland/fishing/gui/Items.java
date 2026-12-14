package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.util.Art;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Сборка кнопок меню: рисованная модель для мода или обычный предмет без него. */
public final class Items {

    private Items() {}

    public static ItemStack button(boolean fancy, Icon icon, Component name, List<Component> lore) {
        return button(fancy, icon, 1, name, lore);
    }

    public static ItemStack button(boolean fancy, Icon icon, int count, Component name, List<Component> lore) {
        return button(fancy, Art.ui(icon.model()), icon.fallback(), count, name, lore);
    }

    /** Кнопка с любой моделью мода (рыба в коллекции, водоём и т. п.). */
    public static ItemStack button(boolean fancy, org.bukkit.NamespacedKey model, Material fallback, int count,
                                  Component name, List<Component> lore) {
        Material base = fancy ? Material.PAPER : fallback;
        if (base == Material.AIR) {
            return null;
        }
        ItemStack it = new ItemStack(base, Math.max(1, Math.min(count, 99)));
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(noItalic(lore));
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            if (count > base.getMaxStackSize()) {
                meta.setMaxStackSize(99);
            }
            if (fancy) {
                meta.setItemModel(model);
                meta.setTooltipStyle(Art.tooltip());
            }
        });
        return it;
    }

    /** Взять готовый предмет (рыбу, снасть) и заменить ему описание для меню. */
    public static ItemStack decorate(ItemStack base, Component name, List<Component> lore) {
        ItemStack it = base.clone();
        it.editMeta(meta -> {
            if (name != null) {
                meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
            meta.lore(noItalic(lore));
        });
        return it;
    }

    public static ItemStack head(UUID uuid, String name, Component title, List<Component> lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        it.editMeta(SkullMeta.class, meta -> {
            meta.setPlayerProfile(Bukkit.createProfile(uuid, name));
            meta.displayName(title.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(noItalic(lore));
        });
        return it;
    }

    private static List<Component> noItalic(List<Component> lore) {
        List<Component> lines = new ArrayList<>(lore.size());
        for (Component c : lore) {
            lines.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return lines;
    }

    public static ItemStack glow(ItemStack it) {
        if (it != null) {
            it.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        }
        return it;
    }

    public static Component title(String text) {
        return Component.text(text, Text.CREAM).decoration(TextDecoration.ITALIC, false);
    }

    public static Component title(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
