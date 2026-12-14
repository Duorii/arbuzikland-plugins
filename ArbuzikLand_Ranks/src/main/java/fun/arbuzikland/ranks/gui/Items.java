package fun.arbuzikland.ranks.gui;

import fun.arbuzikland.ranks.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Сборка предметов-кнопок: рисованная модель для мода или обычный предмет без него. */
public final class Items {

    public static final String NS = "arbuzik";
    /** Стиль подсказок — общий с аукционом (assets/arbuzik/textures/gui/sprites/tooltip/auction_*.png). */
    public static final NamespacedKey TOOLTIP = new NamespacedKey(NS, "auction");

    private Items() {}

    public static ItemStack button(boolean fancy, Icon icon, Component name, List<Component> lore) {
        return button(fancy, icon, null, name, lore);
    }

    /** @param variant суффикс модели (ranks/swatch_melon) или null */
    public static ItemStack button(boolean fancy, Icon icon, String variant, Component name, List<Component> lore) {
        Material base = fancy ? Material.PAPER : icon.fallback();
        ItemStack it = new ItemStack(base);
        List<Component> lines = new ArrayList<>(lore.size());
        for (Component c : lore) {
            lines.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        String model = icon.model() + (variant != null ? "_" + variant : "");
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            if (fancy) {
                meta.setItemModel(new NamespacedKey(NS, model));
                meta.setTooltipStyle(TOOLTIP);
            }
        });
        return it;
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
