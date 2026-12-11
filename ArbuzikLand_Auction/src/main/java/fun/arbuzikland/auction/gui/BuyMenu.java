package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.service.AuctionService;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Покупка с выбором количества.
 * <pre>
 *  .   .   .   .  [товар]   .   .   .   .     ряд 1
 *  .   .   .   .     .      .   .   .   .     ряд 2 — воздух
 *  .  −64 −10  −1  [итого]  +1 +10 +64   .     ряд 3
 *  .   .  [макс] . [купить] . [отмена] .  .     ряд 4
 *  .   .   .   .  [кошелёк] .   .   .   .     ряд 5
 * </pre>
 */
public final class BuyMenu extends Menu {

    private static final int[] MINUS_SLOTS = {30, 29, 28};
    private static final int[] PLUS_SLOTS = {32, 33, 34};
    private static final int[] STEPS = {1, 10, 64};

    private final long lotId;
    private int qty = 1;

    public BuyMenu(ArbuzikAuction plugin, Player viewer, long lotId) {
        super(plugin, viewer);
        this.lotId = lotId;
    }

    @Override
    protected Background background() {
        return Background.BUY;
    }

    @Override
    protected String titleText() {
        return "Покупка";
    }

    @Override
    protected void draw() {
        Lot lot = plugin.service().lot(lotId);
        if (lot == null) {
            plugin.send(viewer, "<#FFC46B>Ой, этот лот уже купили или сняли.");
            error();
            go(new BrowseMenu(plugin, viewer));
            return;
        }
        boolean whole = lot.whole();
        qty = whole ? lot.amount() : Math.max(1, Math.min(qty, lot.amount()));
        long total = lot.costOf(qty);
        long balance = (long) Math.floor(plugin.economy().balance(viewer));
        boolean canPay = balance >= total;

        // 13 — сам товар
        List<Component> info = new ArrayList<>(LotView.info(lot, System.currentTimeMillis()));
        info.add(Component.empty());
        info.add(Text.kv("Берёшь", Text.pieces(qty), Text.RIND));
        info.add(Text.kv("К оплате", Text.coins(total), Text.COIN));
        set(13, LotView.display(fancy, lot.sample(), qty, info));

        // ряд количества (у лота «только целиком» количество не выбирается)
        for (int i = 0; i < STEPS.length && !whole; i++) {
            int step = STEPS[i];
            set(MINUS_SLOTS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step + " шт.", Text.BAD),
                    List.of(Text.hint("ЛКМ", "убрать " + step))), t -> change(-step));
            set(PLUS_SLOTS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step + " шт.", Text.RIND),
                    List.of(Text.hint("ЛКМ", "добавить " + step))), t -> change(step));
        }
        set(31, Items.button(fancy, Icon.COIN, Items.title("Итого: " + Text.coins(total), Text.COIN),
                whole
                        ? List.of(Text.kv("Количество", Text.pieces(qty), Text.CREAM),
                                Text.line("Лот продаётся только целиком", Text.LAMP))
                        : List.of(Text.kv("Количество", Text.pieces(qty), Text.CREAM),
                                Text.kv("За 1 шт.", Text.unitCoins(lot.unitPrice()), Text.COIN))));

        // 38 — макс
        if (!whole) {
            int max = plugin.service().maxBuyable(viewer, lot);
            set(38, Items.button(fancy, Icon.MAX, Items.title("Макс: " + Text.pieces(Math.max(1, max)), Text.LAMP),
                    List.of(Text.gray("Сколько хватит денег, места"),
                            Text.gray("в инвентаре и товара у продавца."),
                            Component.empty(),
                            Text.hint("ЛКМ", "выбрать"))), t -> {
                int m = plugin.service().maxBuyable(viewer, lot);
                if (m < 1) {
                    error();
                    plugin.send(viewer, "<#FFC46B>Не хватает монет или места в инвентаре даже на 1 шт.");
                    return;
                }
                qty = m;
                click();
                refresh();
            });
        }

        // 40 — купить
        List<Component> buyLore = new ArrayList<>();
        buyLore.add(Text.kv("Товар", Text.pieces(qty), Text.CREAM));
        buyLore.add(Text.kv("Цена", Text.coins(total), Text.COIN));
        buyLore.add(Text.kv("Останется", Text.coins(Math.max(0, balance - total)), Text.MUTED));
        buyLore.add(Component.empty());
        if (canPay) {
            buyLore.add(Text.hint("ЛКМ", "купить"));
        } else {
            buyLore.add(Text.line("Не хватает " + Text.coins(total - balance), Text.BAD));
        }
        set(40, Items.button(fancy, canPay ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(canPay ? "Купить за " + Text.coins(total) : "Не хватает монет", canPay ? Text.RIND : Text.BAD),
                buyLore), t -> buy());

        // 42 — отмена
        set(42, Items.button(fancy, Icon.CANCEL, Items.title("Отмена", Text.BAD),
                List.of(Text.hint("ЛКМ", "назад к аукциону"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });

        // 49 — кошелёк
        set(49, Items.button(fancy, Icon.WALLET, Items.title("Твой кошелёк", Text.COIN),
                List.of(Text.kv("Монет", Text.num(balance), Text.COIN))));
    }

    private void change(int delta) {
        Lot lot = plugin.service().lot(lotId);
        if (lot == null) {
            refresh();
            return;
        }
        if (lot.whole()) {
            error();
            return;
        }
        int next = Math.max(1, Math.min(lot.amount(), qty + delta));
        if (next == qty) {
            error();
            return;
        }
        qty = next;
        click();
        refresh();
    }

    private void buy() {
        AuctionService.BuyResult r = plugin.service().buy(viewer, lotId, qty);
        switch (r) {
            case OK -> {
                Lot rest = plugin.service().lot(lotId);
                if (rest == null) {
                    go(new BrowseMenu(plugin, viewer));
                } else {
                    qty = 1;
                    refresh();
                }
                return;
            }
            default -> explain(plugin, viewer, r);
        }
        error();
        refresh();
    }

    /** Сообщение игроку, почему покупка не прошла. */
    static void explain(ArbuzikAuction plugin, Player viewer, AuctionService.BuyResult r) {
        switch (r) {
            case OK -> { }
            case GONE -> plugin.send(viewer, "<#FFC46B>Ой, этот лот уже купили или сняли.");
            case OWN -> plugin.send(viewer, "<#FFC46B>Свой лот купить нельзя :)");
            case NOT_ENOUGH_LEFT -> plugin.send(viewer, "<#FFC46B>Столько уже не осталось — кто-то успел раньше.");
            case NO_MONEY -> plugin.send(viewer, "<#FF6B6B>Не хватает монет на весь лот.");
            case NO_SPACE -> plugin.send(viewer, "<#FF6B6B>В инвентаре не хватит места — освободи ячейки или возьми меньше.");
            case ECONOMY_ERROR -> plugin.send(viewer, "<#FF6B6B>Монеты сейчас не проходят. Попробуй позже или напиши админу.");
        }
    }
}
