package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Сборка предметов-кнопок: нарисованная модель из мода (assets/arbuzik/items/moderation/*.json)
 * или обычный предмет, если мода у игрока нет.
 */
public final class Items {

    public static final String NS = "arbuzik";
    /** Стиль подсказок (assets/arbuzik/textures/gui/sprites/tooltip/moderation_*.png). */
    public static final NamespacedKey TOOLTIP = new NamespacedKey(NS, "moderation");

    private Items() {}

    /**
     * @param model    имя модели: moderation/{model}
     * @param fallback предмет без мода
     */
    public static ItemStack button(boolean fancy, String model, Material fallback, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(fancy ? Material.PAPER : fallback);
        decorate(it, fancy ? model : null, name, lore);
        return it;
    }

    /** Голова игрока (без мода и с модом одинаковая — лицо игрока само по себе картинка). */
    public static ItemStack head(OfflinePlayer owner, boolean fancy, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        it.editMeta(SkullMeta.class, m -> m.setOwningPlayer(owner));
        decorate(it, null, name, lore);
        if (fancy) {
            it.editMeta(meta -> meta.setTooltipStyle(TOOLTIP));
        }
        return it;
    }

    private static void decorate(ItemStack it, String model, Component name, List<Component> lore) {
        List<Component> lines = new ArrayList<>(lore.size());
        for (Component c : lore) {
            lines.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            if (model != null) {
                meta.setItemModel(new NamespacedKey(NS, "moderation/" + model));
                meta.setTooltipStyle(TOOLTIP);
            }
        });
    }

    /** Показать число в углу ячейки (до 99). */
    public static ItemStack counted(ItemStack it, long count) {
        if (it != null) {
            int n = (int) Math.max(1, Math.min(99, count));
            it.editMeta(meta -> meta.setMaxStackSize(99));
            it.setAmount(n);
        }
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
