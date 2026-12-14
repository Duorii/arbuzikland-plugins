package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/** «Мои заявки»: что выставлено, сколько уже прошло; клик — снять и вернуть остаток. */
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
        List<Component> lore = OrderView.info(plugin, o, System.currentTimeMillis());
        lore.add(Component.empty());
        lore.add(Text.kv("Вернётся при снятии", o.side() == Side.SELL ? Text.slices(o.remaining())
                : Text.coins(o.cost(o.remaining())), o.side() == Side.SELL ? Text.SLICE : Text.COIN));
        lore.add(Text.hint("ЛКМ", "снять заявку"));
        long id = o.id();
        set(slot, OrderView.display(plugin, fancy, o, viewer.getUniqueId(), lore), t -> plugin.service().cancel(viewer, id, false));
    }

    @Override
    protected void drawEmpty() {
        set(22, Items.button(fancy, Icon.EMPTY, Items.title("У тебя нет заявок", Text.LAMP),
                List.of(Text.gray("Создай первую — кнопка внизу."))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        long coinsHeld = 0;
        long slicesHeld = 0;
        long coinsIfAll = 0;
        long slicesIfAll = 0;
        for (Order o : entries()) {
            if (o.side() == Side.SELL) {
                slicesHeld += o.remaining();
                coinsIfAll += o.cost(o.remaining()) - plugin.settings().fee(o.cost(o.remaining()));
            } else {
                coinsHeld += o.cost(o.remaining());
                slicesIfAll += o.remaining();
            }
        }
        set(47, Items.button(fancy, Icon.INFO, Items.title("Сводка"),
                List.of(Text.kv("Заявок", total + " из " + plugin.settings().maxOrdersPerPlayer(), Text.CREAM),
                        Text.kv("Ломтиков у биржи", Text.num(slicesHeld), Text.SLICE),
                        Text.kv("Монет у биржи", Text.num(coinsHeld), Text.COIN),
                        Component.empty(),
                        Text.line("Если всё пройдёт, получишь:", Text.LAMP),
                        Text.kv("Монет", Text.num(coinsIfAll) + " (после комиссии)", Text.COIN),
                        Text.kv("Ломтиков", Text.num(slicesIfAll), Text.SLICE))));
        set(49, Items.button(fancy, Icon.BACK, Items.title("К бирже"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        boolean canCreate = total < plugin.settings().maxOrdersPerPlayer();
        set(51, Items.button(fancy, Icon.CREATE, Items.title("Создать заявку", Text.RIND),
                List.of(canCreate ? Text.hint("ЛКМ", "открыть") : Text.line("Сначала сними одну из заявок", Text.BAD))), t -> {
            if (!canCreate) {
                error();
                return;
            }
            click();
            go(new CreateMenu(plugin, viewer));
        });
        set(52, BrowseMenu.walletButton(plugin, fancy, viewer, false));
    }
}
