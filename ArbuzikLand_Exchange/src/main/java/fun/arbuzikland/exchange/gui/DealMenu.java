package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Окно сделки по чужой заявке: выбрать, сколько ломтиков купить (или продать), и подтвердить.
 * <pre>
 *  .   .   .   .  [заявка]  .   .   .   .     ряд 1
 *  .  −64 −10  −1  [итого]  +1 +10 +64   .     ряд 3
 *  .   .  [макс] . [сделка] . [отмена] .  .     ряд 4
 *  .   .   .   .  [кошелёк] .   .   .   .     ряд 5
 * </pre>
 */
public final class DealMenu extends Menu {

    private static final int[] MINUS_SLOTS = {30, 29, 28};
    private static final int[] PLUS_SLOTS = {32, 33, 34};
    private static final int[] STEPS = {1, 10, 64};

    private final long orderId;
    private int qty;
    /** Идёт наша сделка: если заявка закроется ею же, не пугаем «уже закрыли». */
    private boolean dealing;

    public DealMenu(ArbuzikExchange plugin, Player viewer, long orderId) {
        this(plugin, viewer, orderId, 1);
    }

    public DealMenu(ArbuzikExchange plugin, Player viewer, long orderId, int qty) {
        super(plugin, viewer);
        this.orderId = orderId;
        this.qty = Math.max(1, qty);
    }

    @Override
    protected Background background() {
        return Background.DEAL;
    }

    @Override
    protected String titleText() {
        Order o = plugin.service().order(orderId);
        return o != null && o.side() == Side.BUY ? "Продажа ломтиков" : "Покупка ломтиков";
    }

    @Override
    protected void draw() {
        Order o = plugin.service().order(orderId);
        if (o == null) {
            if (!dealing) {
                plugin.send(viewer, "<#FFC46B>Ой, эту заявку уже закрыли.");
                error();
            }
            go(new BrowseMenu(plugin, viewer));
            return;
        }
        boolean buying = o.side() == Side.SELL; // зритель покупает ломтики у продавца
        qty = Math.max(1, Math.min(qty, o.remaining()));
        long total = o.cost(qty);
        long fee = plugin.settings().fee(total);
        long coins = (long) Math.floor(plugin.economy().balance(viewer));
        long slices = plugin.slices().balance(viewer.getUniqueId());
        boolean can = buying ? coins >= total : slices >= qty;

        // 13 — заявка
        List<Component> info = OrderView.info(plugin, o, System.currentTimeMillis());
        info.add(Component.empty());
        info.add(Text.kv(buying ? "Покупаешь" : "Продаёшь", Text.slices(qty), Text.SLICE));
        info.add(buying ? Text.kv("К оплате", Text.coins(total), Text.COIN)
                : Text.kv("Получишь", Text.coins(total - fee), Text.COIN));
        set(13, Items.glow(OrderView.display(plugin, fancy, o, viewer.getUniqueId(), info)));

        // количество
        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i];
            set(MINUS_SLOTS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step + " шт.", Text.BAD),
                    List.of(Text.hint("ЛКМ", "убрать " + step))), t -> change(-step));
            set(PLUS_SLOTS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step + " шт.", Text.RIND),
                    List.of(Text.hint("ЛКМ", "добавить " + step))), t -> change(step));
        }
        List<Component> totalLore = new ArrayList<>();
        totalLore.add(Text.kv("Ломтиков", Text.num(qty), Text.SLICE));
        totalLore.add(Text.kv("Курс", Text.rate(o.rate()), Text.COIN));
        if (!buying && fee > 0) {
            totalLore.add(Text.kv("Комиссия " + plugin.settings().feeText(), "−" + Text.coins(fee), Text.BAD));
            totalLore.add(Text.kv("На руки", Text.coins(total - fee), Text.COIN));
        }
        totalLore.add(Component.empty());
        totalLore.add(Text.hint("ЛКМ", "вписать количество в чат"));
        set(31, Items.counted(Items.button(fancy, Icon.COIN,
                Items.title((buying ? "К оплате: " : "Сумма: ") + Text.coins(total), Text.COIN), totalLore), 1), t -> askQty(o));

        // 38 — макс
        int max = plugin.service().maxFill(viewer, o);
        set(38, Items.button(fancy, Icon.MAX, Items.title("Макс: " + Text.slices(Math.max(0, max)), Text.LAMP),
                List.of(buying ? Text.gray("Сколько хватит монет") : Text.gray("Сколько есть ломтиков"),
                        Text.gray("и сколько осталось в заявке."),
                        Component.empty(),
                        Text.hint("ЛКМ", "выбрать"))), t -> {
            int m = plugin.service().maxFill(viewer, o);
            if (m < 1) {
                error();
                plugin.send(viewer, buying ? "<#FFC46B>Монет не хватает даже на 1 ломтик."
                        : "<#FFC46B>У тебя нет ломтиков, чтобы продать.");
                return;
            }
            qty = m;
            click();
            refresh();
        });

        // 40 — сделка
        List<Component> lore = new ArrayList<>();
        if (buying) {
            lore.add(Text.kv("Получишь", Text.slices(qty), Text.SLICE));
            lore.add(Text.kv("Заплатишь", Text.coins(total), Text.COIN));
            lore.add(Text.kv("Останется монет", Text.num(Math.max(0, coins - total)), Text.MUTED));
        } else {
            lore.add(Text.kv("Отдашь", Text.slices(qty), Text.SLICE));
            lore.add(Text.kv("Получишь", Text.coins(total - fee), Text.COIN));
            if (fee > 0) {
                lore.add(Text.kv("Комиссия биржи", Text.coins(fee), Text.MUTED));
            }
        }
        lore.add(Component.empty());
        if (can) {
            lore.add(Text.hint("ЛКМ", buying ? "купить" : "продать"));
        } else {
            lore.add(buying ? Text.line("Не хватает " + Text.coins(total - coins), Text.BAD)
                    : Text.line("Не хватает " + Text.slices(qty - slices), Text.BAD));
        }
        String verb = buying ? "Купить " : "Продать ";
        set(40, Items.button(fancy, can ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(can ? verb + Text.slices(qty) : (buying ? "Не хватает монет" : "Не хватает ломтиков"),
                        can ? Text.RIND : Text.BAD), lore), t -> deal());

        // 42 — отмена
        set(42, Items.button(fancy, Icon.CANCEL, Items.title("Отмена", Text.BAD),
                List.of(Text.hint("ЛКМ", "назад к бирже"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });

        // 49 — кошелёк
        set(49, BrowseMenu.walletButton(plugin, fancy, viewer, false));
    }

    private void change(int delta) {
        Order o = plugin.service().order(orderId);
        if (o == null) {
            refresh();
            return;
        }
        int next = Math.max(1, Math.min(o.remaining(), qty + delta));
        if (next == qty) {
            error();
            return;
        }
        qty = next;
        click();
        refresh();
    }

    private void askQty(Order o) {
        click();
        boolean buying = o.side() == Side.SELL;
        plugin.prompts().ask(viewer, "<#B8A6CC>Сколько ломтиков " + (buying ? "купить" : "продать")
                        + "? <#7C6C90>(доступно до " + Text.num(o.remaining()) + ")",
                text -> {
                    Long n = ChatPrompt.parseNumber(text);
                    if (n == null || n < 1) {
                        plugin.send(viewer, "<#FF6B6B>Это не похоже на количество. Попробуй ещё раз.");
                        new DealMenu(plugin, viewer, orderId, qty).open();
                        return;
                    }
                    new DealMenu(plugin, viewer, orderId, (int) Math.min(Integer.MAX_VALUE, n)).open();
                },
                () -> new DealMenu(plugin, viewer, orderId, qty).open());
    }

    private void deal() {
        dealing = true;
        ExchangeService.Result r;
        try {
            r = plugin.service().fill(viewer, orderId, qty);
        } finally {
            dealing = false;
        }
        if (r == ExchangeService.Result.OK) {
            if (plugin.service().order(orderId) != null) {
                qty = 1;
                refresh();
            }
            // заявка закрылась целиком — окно само вернулось к бирже при перерисовке
            return;
        }
        explain(plugin, viewer, r);
        error();
        refresh();
    }

    /** Почему сделка или заявка не прошла. */
    public static void explain(ArbuzikExchange plugin, Player viewer, ExchangeService.Result r) {
        var s = plugin.settings();
        switch (r) {
            case OK -> { }
            case GONE -> plugin.send(viewer, "<#FFC46B>Ой, эту заявку уже закрыли.");
            case OWN -> plugin.send(viewer, "<#FFC46B>Со своей заявкой торговать нельзя :)");
            case NOT_ENOUGH_LEFT -> plugin.send(viewer, "<#FFC46B>Столько уже не осталось — кто-то успел раньше.");
            case NO_COINS -> plugin.send(viewer, "<#FF6B6B>Не хватает монет.");
            case NO_SLICES -> plugin.send(viewer, "<#FF6B6B>Не хватает ломтиков.");
            case NOT_READY -> plugin.send(viewer, "<#FF6B6B>Биржа сейчас закрыта на переучёт (нет экономики). Напиши админу.");
            case LIMIT -> plugin.send(viewer, "<#FFC46B>Больше " + s.maxOrdersPerPlayer() + " заявок держать нельзя — сними одну.");
            case BAD_RATE -> plugin.send(viewer, "<#FFC46B>Курс должен быть от " + Text.num(s.minRate()) + " до "
                    + Text.num(s.maxRate()) + " монет за ломтик.");
            case BAD_AMOUNT -> plugin.send(viewer, "<#FFC46B>Количество — от 1 до " + Text.num(s.maxAmount()) + " ломтиков.");
            case ERROR -> plugin.send(viewer, "<#FF6B6B>Что-то не прошло, ничего не списано. Попробуй ещё раз или напиши админу.");
        }
    }
}
