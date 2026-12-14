package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Окно заявки: выбор количества и сделка.
 * <pre>
 *  ряд 1:  .   .   .   .  [заявка]  .   .   .   .
 *  ряд 3:  .  −64 −10  −1  [итого]  +1 +10 +64   .
 *  ряд 4:  .   .  [макс] . [сделка] . [отмена] .  .
 *  ряд 5:  .   .   .   .  [кошелёк] .   .   .   .
 * </pre>
 */
public final class DealMenu extends Menu {

    private static final int[] MINUS_SLOTS = {30, 29, 28};
    private static final int[] PLUS_SLOTS = {32, 33, 34};
    private static final int[] STEPS = {1, 10, 64};

    private final long orderId;
    private int qty = 1;
    /** Сделка уже закрыла заявку целиком: окно само уходит к бирже, без «Ой». */
    private boolean finished;
    /** Идёт сделка: сервис может перерисовать окно, пока заявка уже закрыта. */
    private boolean dealing;

    public DealMenu(ArbuzikExchange plugin, Player viewer, long orderId) {
        super(plugin, viewer);
        this.orderId = orderId;
    }

    @Override
    protected Background background() {
        return Background.DEAL;
    }

    @Override
    protected String titleText() {
        Order o = plugin.service().order(orderId);
        return o != null && o.type() == OrderType.BUY ? "Продажа ломтиков" : "Покупка ломтиков";
    }

    @Override
    protected void draw() {
        ExchangeService svc = plugin.service();
        Order o = svc.order(orderId);
        if (o == null) {
            if (!finished && !dealing) {
                finished = true;
                plugin.send(viewer, "<#FFC46B>Ой, эту заявку уже выполнили или сняли.");
                error();
                go(new BrowseMenu(plugin, viewer));
            }
            return;
        }
        boolean buying = o.type() == OrderType.SELL; // игрок покупает ломтики у продавца
        qty = Math.max(1, Math.min(qty, o.left()));
        long cost = o.cost(qty);
        long fee = plugin.settings().fee(cost);
        long coins = svc.coins(viewer);
        long slices = svc.slices(viewer);
        boolean can = buying ? coins >= cost : slices >= qty;

        List<Component> info = new ArrayList<>(OrderView.info(o, System.currentTimeMillis()));
        info.add(Component.empty());
        info.add(Text.kv(buying ? "Покупаешь" : "Продаёшь", Text.slices(qty), Text.RIND));
        info.add(Text.kv(buying ? "Заплатишь" : "Получишь", Text.coins(buying ? cost : cost - fee), Text.COIN));
        set(13, OrderView.display(fancy, o, info));

        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i];
            set(MINUS_SLOTS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step, Text.BAD),
                    List.of(Text.hint("ЛКМ", "убрать " + step))), t -> change(-step));
            set(PLUS_SLOTS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step, Text.RIND),
                    List.of(Text.hint("ЛКМ", "добавить " + step))), t -> change(step));
        }
        List<Component> totalLore = new ArrayList<>();
        totalLore.add(Text.kv("Ломтиков", Text.num(qty), Text.MELON));
        totalLore.add(Text.kv("Курс", Text.coins(o.rate()) + " за 1", Text.COIN));
        if (!buying && fee > 0) {
            totalLore.add(Text.kv("Комиссия " + plugin.settings().feeText(), Text.coins(fee), Text.MUTED));
        }
        totalLore.add(Component.empty());
        totalLore.add(Text.hint("ЛКМ", "вписать количество в чат"));
        set(31, Items.button(fancy, Icon.AMOUNT, null, qty,
                Items.title(Text.slices(qty) + " = " + Text.coins(buying ? cost : cost - fee), Text.COIN), totalLore), t -> {
            click();
            plugin.prompts().ask(viewer, "<#FFC46B>Сколько ломтиков? <#7C6C90>(до " + Text.num(o.left()) + ")", text -> {
                Long n = ChatPrompt.parseNumber(text);
                if (n == null || n < 1) {
                    plugin.send(viewer, "<#FF6B6B>Это не похоже на число.");
                } else {
                    qty = (int) Math.min(n, o.left());
                }
                open();
            }, this::open);
        });

        set(38, Items.button(fancy, Icon.MAX, Items.title("Макс", Text.LAMP),
                List.of(Text.gray(buying ? "Сколько хватит монет и есть в заявке." : "Сколько у тебя ломтиков и нужно автору."),
                        Component.empty(), Text.hint("ЛКМ", "выбрать"))), t -> {
            int m = svc.maxTake(viewer, o);
            if (m < 1) {
                error();
                plugin.send(viewer, buying ? "<#FFC46B>Не хватает монет даже на 1 ломтик." : "<#FFC46B>У тебя нет ломтиков.");
                return;
            }
            qty = m;
            click();
            refresh();
        });

        List<Component> dealLore = new ArrayList<>();
        dealLore.add(Text.kv(buying ? "Получишь" : "Отдашь", Text.slices(qty), Text.MELON));
        dealLore.add(Text.kv(buying ? "Заплатишь" : "Получишь", Text.coins(buying ? cost : cost - fee), Text.COIN));
        dealLore.add(buying
                ? Text.kv("Монет останется", Text.num(Math.max(0, coins - cost)), Text.MUTED)
                : Text.kv("Ломтиков останется", Text.num(Math.max(0, slices - qty)), Text.MUTED));
        dealLore.add(Component.empty());
        if (can) {
            dealLore.add(Text.hint("ЛКМ", buying ? "купить" : "продать"));
        } else {
            dealLore.add(Text.line(buying ? "Не хватает " + Text.coins(cost - coins) : "Не хватает " + Text.slices(qty - slices), Text.BAD));
        }
        set(40, Items.button(fancy, can ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(can ? (buying ? "Купить за " + Text.coins(cost) : "Продать за " + Text.coins(cost - fee))
                        : (buying ? "Не хватает монет" : "Не хватает ломтиков"), can ? Text.RIND : Text.BAD), dealLore), t -> deal());

        set(42, Items.button(fancy, Icon.CANCEL, Items.title("Отмена", Text.BAD),
                List.of(Text.hint("ЛКМ", "назад к бирже"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });

        set(49, Items.button(fancy, Icon.WALLET, Items.title("Твой кошелёк", Text.COIN),
                List.of(Text.kv("Монет", Text.num(coins), Text.COIN), Text.kv("Ломтиков", Text.num(slices), Text.MELON))));
    }

    private void change(int delta) {
        Order o = plugin.service().order(orderId);
        if (o == null) {
            refresh();
            return;
        }
        int next = Math.max(1, Math.min(o.left(), qty + delta));
        if (next == qty) {
            error();
            return;
        }
        qty = next;
        click();
        refresh();
    }

    private void deal() {
        ExchangeService.Result r;
        dealing = true;
        try {
            r = plugin.service().take(viewer, orderId, qty);
        } finally {
            dealing = false;
        }
        if (r == ExchangeService.Result.OK) {
            if (plugin.service().order(orderId) == null) {
                finished = true;
                go(new BrowseMenu(plugin, viewer));
            } else {
                qty = 1;
                refresh();
            }
            return;
        }
        plugin.explain(viewer, r);
        error();
        refresh();
    }
}
