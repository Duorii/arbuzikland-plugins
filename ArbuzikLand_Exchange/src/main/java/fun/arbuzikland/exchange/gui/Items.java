package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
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
    /** Стиль подсказок (assets/arbuzik/textures/gui/sprites/tooltip/exchange_*.png). */
    public static final NamespacedKey TOOLTIP = new NamespacedKey(NS, "exchange");

    private Items() {}

    public static ItemStack button(boolean fancy, Icon icon, Component name, List<Component> lore) {
        return button(fancy, icon, null, 1, name, lore);
    }

    /**
     * @param variant для «+N»/«−N»: число; модель тогда exchange/plus_10 и т. п.
     * @param count   сколько показать в углу ячейки (для обычных предметов без мода)
     */
    public static ItemStack button(boolean fancy, Icon icon, Integer variant, int count, Component name, List<Component> lore) {
        Material base = fancy ? Material.PAPER : icon.fallback();
        if (base == Material.AIR) {
            return null;
        }
        ItemStack it = new ItemStack(base);
        int shown = fancy && variant != null ? 1 : Math.max(1, Math.min(count, base.getMaxStackSize()));
        it.setAmount(shown);
        String model = icon.model() + (variant != null ? "_" + variant : "");
        List<Component> lines = new ArrayList<>(lore.size());
        for (Component c : lore) {
            lines.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (fancy) {
                meta.setItemModel(new NamespacedKey(NS, "exchange/" + model));
                meta.setTooltipStyle(TOOLTIP);
            }
        });
        return it;
    }

    /** Показать число в углу ячейки (до 99 — больше стопка не умеет). */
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

    /** Название кнопки: крупно и сливочным цветом. */
    public static Component title(String text) {
        return Component.text(text, Text.CREAM).decoration(TextDecoration.ITALIC, false);
    }

    public static Component title(String text, net.kyori.adventure.text.format.TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
