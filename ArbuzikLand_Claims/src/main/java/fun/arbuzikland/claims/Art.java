package fun.arbuzikland.claims;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Рисованное меню привата. Рисунки живут в моде Arbuzik Land Client (assets/arbuzik):
 * фон окна — две «буквы» шрифта arbuzik:claims в заголовке сундука, кнопки — PAPER с моделью
 * arbuzik:claims/*. Без мода — обычные предметы и обычный заголовок.
 */
final class Art {
    static final TextColor MELON = TextColor.color(0xFF5A6E);
    static final TextColor LAMP = TextColor.color(0xFFC46B);
    static final TextColor RIND = TextColor.color(0x5FD08A);
    static final TextColor CREAM = TextColor.color(0xFFF1E2);
    static final TextColor MUTED = TextColor.color(0xB7A9C9);
    static final TextColor PLUM = TextColor.color(0xAA82FF);
    static final TextColor BAD = TextColor.color(0xFF6B6B);

    static final Key FONT = Key.key("arbuzik", "claims");
    /** Стиль подсказок общий с аукционом (assets/arbuzik/textures/gui/sprites/tooltip/auction_*.png). */
    static final NamespacedKey TOOLTIP = new NamespacedKey("arbuzik", "auction");

    // пробелы шрифта arbuzik:claims (provider "space")
    private static final String START = "";    // -8: к левому краю окна
    private static final String JOIN = "";     // -1: склейка половинок
    private static final String RETURN = "";   // -169: обратно к месту заголовка
    private static final String ICON_GAP = ""; // +13: после дольки арбуза
    static final String ENTER = "";
    static final String LEAVE = "";

    private Art() {}

    /** У игрока есть мод (он слушает каналы arbuzik:*) — значит, рисунки у него есть. */
    static boolean fancy(Player p) {
        for (String ch : p.getListeningPluginChannels()) {
            if (ch.startsWith("arbuzik:")) return true;
        }
        return false;
    }

    static Component title(boolean fancy, String text) {
        if (!fancy) return Component.text(text);
        return Component.text()
                .append(Component.text(START + '' + JOIN + '' + RETURN + ICON_GAP)
                        .font(FONT).color(NamedTextColor.WHITE))
                .append(Component.text(text, CREAM))
                .build()
                .decoration(TextDecoration.ITALIC, false);
    }

    static Component icon(String glyph) {
        return Component.text(glyph).font(FONT).color(NamedTextColor.WHITE);
    }

    static Component name(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    /** Подсказка «▸ ЛКМ — действие». */
    static Component hint(String key, String what) {
        return Component.text()
                .append(Component.text("▸ ", MELON))
                .append(Component.text(key, LAMP))
                .append(Component.text(" — " + what, MUTED))
                .build().decoration(TextDecoration.ITALIC, false);
    }

    static ItemStack button(boolean fancy, String model, Material fallback, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(fancy ? Material.PAPER : fallback);
        List<Component> lines = new ArrayList<>(lore.size());
        for (Component c : lore) lines.add(c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(lines);
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            if (fancy) {
                meta.setItemModel(new NamespacedKey("arbuzik", "claims/" + model));
                meta.setTooltipStyle(TOOLTIP);
            }
        });
        return it;
    }
}
