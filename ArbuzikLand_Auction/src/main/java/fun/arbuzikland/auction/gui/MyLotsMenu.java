package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/** «Мои товары»: свои лоты на прилавке; клик — снять с продажи. */
public final class MyLotsMenu extends GridMenu<Lot> {

    public MyLotsMenu(ArbuzikAuction plugin, Player viewer) {
        super(plugin, viewer, 0);
    }

    @Override
    protected String titleText() {
        return "Мои товары";
    }

    @Override
    protected List<Lot> entries() {
        return plugin.service().lotsOf(viewer.getUniqueId());
    }

    @Override
    protected void drawEntry(int slot, Lot lot) {
        List<Component> lore = LotView.info(lot, System.currentTimeMillis());
        lore.add(Component.empty());
        lore.add(Text.hint("ЛКМ", "снять с продажи"));
        long id = lot.id();
        set(slot, LotView.display(fancy, lot.sample(), lot.amount(), lore), t -> {
            if (!plugin.service().cancel(viewer, id, false)) {
                error();
                refresh();
            }
        });
    }

    @Override
    protected void drawEmpty() {
        set(22, Items.button(fancy, Icon.EMPTY, Items.title("Ты пока ничего не продаёшь", Text.LAMP),
                List.of(Text.gray("Нажми «Продать», чтобы выставить"),
                        Text.gray("первый товар."))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        long sum = 0;
        for (Lot l : entries()) {
            sum += l.totalPrice();
        }
        set(38, Items.button(fancy, Icon.INFO, Items.title("Сводка"),
                List.of(Text.kv("Лотов", total + " из " + plugin.settings().maxLotsPerPlayer(), Text.CREAM),
                        Text.kv("Если продастся всё", Text.coins(sum), Text.COIN),
                        Text.kv("Страница", (page + 1) + " из " + pages, Text.CREAM))));
        set(40, Items.button(fancy, Icon.BACK, Items.title("К аукциону"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        set(42, Items.button(fancy, Icon.SELL, Items.title("Продать предмет", Text.RIND),
                List.of(Text.hint("ЛКМ", "выставить товар"))), t -> {
            click();
            go(new SellMenu(plugin, viewer));
        });
    }
}
