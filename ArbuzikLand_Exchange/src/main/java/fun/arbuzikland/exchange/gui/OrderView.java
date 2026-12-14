package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Как заявка выглядит в окнах: значок (ломтик или мешочек монет), число в углу и описание. */
public final class OrderView {

    private OrderView() {}

    public static List<Component> info(Order o, long now) {
        List<Component> l = new ArrayList<>();
        l.add(Text.separator());
        l.add(Text.kv(o.type() == OrderType.SELL ? "Продавец" : "Покупатель", o.ownerName(), Text.LAMP));
        l.add(Text.kv("Курс", Text.coins(o.rate()) + " за 1 ломтик", Text.COIN));
        l.add(Text.kv(o.type() == OrderType.SELL ? "В наличии" : "Нужно ещё", Text.slices(o.left()), Text.MELON));
        if (o.left() > 1) {
            l.add(Text.kv("За все", Text.coins(o.cost(o.left())), Text.COIN));
        }
        l.add(Text.kv("Осталось", Text.left(o.expiresAt() - now), Text.MUTED));
        return l;
    }

    public static Component name(Order o) {
        return o.type() == OrderType.SELL
                ? Items.title("Продаёт " + Text.slices(o.left()), Text.MELON)
                : Items.title("Покупает " + Text.slices(o.left()), Text.COIN);
    }

    public static ItemStack display(boolean fancy, Order o, List<Component> lore) {
        Icon icon = o.type() == OrderType.SELL ? Icon.ORDER_SELL : Icon.ORDER_BUY;
        return Items.button(fancy, icon, null, o.left(), name(o), lore);
    }
}
