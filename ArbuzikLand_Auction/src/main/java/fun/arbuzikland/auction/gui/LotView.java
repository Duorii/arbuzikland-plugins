package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Как лот выглядит в сетке: сам предмет + арбузное описание под его родным. */
final class LotView {

    private LotView() {}

    static ItemStack display(boolean fancy, ItemStack sample, int amount, List<Component> extra) {
        ItemStack it = sample.asQuantity(Math.max(1, Math.min(amount, sample.getMaxStackSize())));
        it.editMeta(meta -> {
            List<Component> lore = new ArrayList<>();
            List<Component> old = meta.lore();
            if (old != null) {
                lore.addAll(old);
            }
            lore.add(Text.separator());
            lore.addAll(extra);
            meta.lore(lore);
            if (fancy) {
                meta.setTooltipStyle(Items.TOOLTIP);
            }
        });
        return it;
    }

    static List<Component> info(Lot lot, long now) {
        List<Component> l = new ArrayList<>();
        l.add(Text.kv("Продавец", lot.sellerName(), Text.LAMP));
        l.add(Text.kv(lot.amount() > 1 ? "Цена за всё" : "Цена", Text.coins(lot.totalPrice()), Text.COIN));
        l.add(Text.kv("В наличии", Text.pieces(lot.amount()), Text.CREAM));
        if (lot.amount() > 1) {
            if (lot.whole()) {
                l.add(Text.line("Продаётся только целиком", Text.LAMP));
            } else {
                l.add(Text.kv("За 1 шт.", Text.unitCoins(lot.unitPrice()), Text.COIN));
            }
        }
        l.add(Text.kv("Осталось", Text.left(lot.expiresAt() - now), Text.MUTED));
        return l;
    }
}
