package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Как заявка выглядит в ячейке: значок, название и описание. */
public final class OrderView {

    private OrderView() {}

    public static Icon icon(Order o, UUID viewer) {
        boolean mine = o.owner().equals(viewer);
        if (o.side() == Side.SELL) {
            return mine ? Icon.ORDER_SELL_MINE : Icon.ORDER_SELL;
        }
        return mine ? Icon.ORDER_BUY_MINE : Icon.ORDER_BUY;
    }

    public static Component name(Order o, UUID viewer) {
        boolean mine = o.owner().equals(viewer);
        String verb = mine ? o.side().mine() : o.side().title();
        return Items.title(verb + ": " + Text.num(o.remaining()) + " шт.", o.side() == Side.SELL ? Text.SLICE : Text.COIN);
    }

    /** Строки описания без подсказок мыши. */
    public static List<Component> info(ArbuzikExchange plugin, Order o, long now) {
        List<Component> l = new ArrayList<>();
        l.add(Text.separator());
        l.add(Text.kv(o.side() == Side.SELL ? "Продавец" : "Покупатель", o.ownerName(), Text.LAMP));
        l.add(Text.kv("Курс", Text.rate(o.rate()), Text.COIN));
        l.add(Text.kv(o.side() == Side.SELL ? "В наличии" : "Нужно ещё", Text.slices(o.remaining()), Text.SLICE));
        if (o.remaining() < o.amount()) {
            l.add(Text.kv("Уже прошло", Text.num(o.amount() - o.remaining()) + " из " + Text.num(o.amount()), Text.MUTED));
        }
        l.add(Text.kv("За всё", Text.coins(o.cost(o.remaining())), Text.COIN));
        l.add(Text.kv("Осталось", Text.left(o.expiresAt() - now), Text.MUTED));
        return l;
    }

    public static ItemStack display(ArbuzikExchange plugin, boolean fancy, Order o, UUID viewer, List<Component> lore) {
        ItemStack it = Items.button(fancy, icon(o, viewer), name(o, viewer), lore);
        return Items.counted(it, o.remaining());
    }
}
