package fun.arbuzikland.menu.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/** Сборка предметов-кнопок: рисованная модель мода (menu/*) или обычный предмет без мода. */
public final class Items {

    public static final String NS = "arbuzik";
    /** Стиль подсказок — общий с аукционом (assets/arbuzik/textures/gui/sprites/tooltip/auction_*.png). */
    public static final NamespacedKey TOOLTIP = new NamespacedKey(NS, "auction");

    private Items() {}

    /**
     * @param icon     имя рисунка: модель arbuzik:menu/&lt;icon&gt;
     * @param fallback предмет для игроков без мода
     */
    public static ItemStack button(boolean fancy, String icon, Material fallback, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(fancy ? Material.PAPER : fallback);
        it.editMeta(meta -> {
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(noItalic(lore));
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
            if (fancy) {
                meta.setItemModel(new NamespacedKey(NS, "menu/" + icon));
                meta.setTooltipStyle(TOOLTIP);
            }
        });
        return it;
    }

    /** Голова игрока (карточка профиля) — со скином, в стиле подсказок мода. */
    public static ItemStack head(boolean fancy, Player owner, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        it.editMeta(SkullMeta.class, meta -> {
            // свой профиль игрока (уже со скином, если он есть) — без запросов к серверам Mojang
            meta.setPlayerProfile(owner.getPlayerProfile());
            meta.displayName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(noItalic(lore));
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (fancy) {
                meta.setTooltipStyle(TOOLTIP);
            }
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
}
