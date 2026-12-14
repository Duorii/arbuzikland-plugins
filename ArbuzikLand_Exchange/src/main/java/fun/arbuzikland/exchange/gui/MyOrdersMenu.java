package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/** Мои заявки: что открыто, сколько осталось, снять (всё вернётся). */
public final class MyOrdersMenu extends GridMenu<Order> {

    public MyOrdersMenu(ArbuzikExchange plugin, Player viewer) {
        super(plugin, viewer, 0);
    }

    @Override
    protected String titleText() {
        return "Мои заявки";
    }

    @Override
    protected List<Order> entries() {
        return plugin.service().mine(viewer.getUniqueId());
    }

    @Override
    protected void drawEntry(int slot, Order o) {
        List<Component> lore = OrderView.info(o, System.currentTimeMillis());
        int done = o.total() - o.left();
        if (done > 0) {
            lore.add(Text.kv(o.type() == OrderType.SELL ? "Уже продано" : "Уже куплено", Text.slices(done), Text.RIND));
        }
        lore.add(Component.empty());
        lore.add(Text.hint("ЛКМ", "снять и вернуть " + (o.type() == OrderType.SELL ? Text.slices(o.left()) : Text.coins(o.cost(o.left())))));
        long id = o.id();
        set(slot, OrderView.display(fancy, o, lore), t -> plugin.service().cancel(viewer, id, false));
    }

    @Override
    protected void drawEmpty() {
        set(22, Items.button(fancy, Icon.EMPTY, Items.title("У тебя нет заявок", Text.LAMP),
                List.of(Text.gray("Создай первую — кнопка внизу."))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        long locked = 0;
        long lockedSlices = 0;
        for (Order o : entries()) {
            if (o.type() == OrderType.SELL) {
                lockedSlices += o.left();
            } else {
                locked += o.cost(o.left());
            }
        }
        set(47, Items.button(fancy, Icon.INFO, Items.title("Сводка"),
                List.of(Text.kv("Заявок", total + " из " + plugin.settings().maxOrdersPerPlayer(), Text.CREAM),
                        Text.kv("Лежит ломтиков", Text.num(lockedSlices), Text.MELON),
                        Text.kv("Лежит монет", Text.num(locked), Text.COIN))));
        set(49, Items.button(fancy, Icon.BACK, Items.title("К бирже"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        set(51, Items.button(fancy, Icon.CREATE, Items.title("Создать заявку", Text.RIND),
                List.of(Text.hint("ЛКМ", "создать"))), t -> {
            click();
            go(new CreateMenu(plugin, viewer));
        });
    }
}
