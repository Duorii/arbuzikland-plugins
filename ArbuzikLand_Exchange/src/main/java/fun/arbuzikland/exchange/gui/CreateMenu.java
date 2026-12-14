package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Settings;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Новая заявка: что делаю (продаю или покупаю ломтики), сколько и по какому курсу.
 * <pre>
 *  ряд 1:  .  . [продаю]  .  [итог]  .  [покупаю] .  .
 *  ряд 3: −1K −100 −10 −1  [курс]  +1 +10 +100 +1K      курс за 1 ломтик
 *  ряд 4:  .  −64 −10  −1 [кол-во] +1 +10 +64 [макс]     сколько ломтиков
 *  ряд 5: [назад] .  .  . [создать] .  .  .  [правила]
 * </pre>
 */
public final class CreateMenu extends Menu {

    private static final int[] RATE_STEPS = {1, 10, 100, 1000};
    private static final int[] RATE_MINUS = {30, 29, 28, 27};
    private static final int[] RATE_PLUS = {32, 33, 34, 35};
    private static final int[] QTY_STEPS = {1, 10, 64};
    private static final int[] QTY_MINUS = {39, 38, 37};
    private static final int[] QTY_PLUS = {41, 42, 43};

    private OrderType type = OrderType.SELL;
    private int amount = 1;
    private long rate;

    public CreateMenu(ArbuzikExchange plugin, Player viewer) {
        super(plugin, viewer);
        ExchangeService svc = plugin.service();
        long best = svc.best(OrderType.SELL);
        this.rate = Math.max(plugin.settings().minRate(), best > 0 ? best : 100);
    }

    @Override
    protected Background background() {
        return Background.CREATE;
    }

    @Override
    protected String titleText() {
        return "Новая заявка";
    }

    @Override
    protected void draw() {
        Settings st = plugin.settings();
        ExchangeService svc = plugin.service();
        long coins = svc.coins(viewer);
        long slices = svc.slices(viewer);
        boolean sell = type == OrderType.SELL;
        long cost = rate * (long) amount;
        long fee = st.fee(cost);

        // 11 / 15 — что делаю
        set(11, typeButton(OrderType.SELL), t -> setType(OrderType.SELL));
        set(15, typeButton(OrderType.BUY), t -> setType(OrderType.BUY));

        // 13 — итог
        List<Component> sum = new ArrayList<>();
        sum.add(Text.separator());
        sum.add(Text.kv(sell ? "Продаёшь" : "Покупаешь", Text.slices(amount), Text.MELON));
        sum.add(Text.kv("Курс", Text.coins(rate) + " за 1", Text.COIN));
        if (sell) {
            sum.add(Text.kv("Получишь, если купят всё", Text.coins(cost - fee), Text.COIN));
            if (fee > 0) {
                sum.add(Text.kv("Комиссия " + st.feeText(), Text.coins(fee), Text.MUTED));
            }
        } else {
            sum.add(Text.kv("Отложится в заявку", Text.coins(cost), Text.COIN));
        }
        long bestSell = svc.best(OrderType.SELL);
        long bestBuy = svc.best(OrderType.BUY);
        sum.add(Component.empty());
        sum.add(Text.kv("Сейчас продают от", bestSell == 0 ? "—" : Text.coins(bestSell), Text.MUTED));
        sum.add(Text.kv("Сейчас покупают до", bestBuy == 0 ? "—" : Text.coins(bestBuy), Text.MUTED));
        set(13, Items.button(fancy, sell ? Icon.ORDER_SELL : Icon.ORDER_BUY, null, amount,
                Items.title(sell ? "Продаю " + Text.slices(amount) : "Покупаю " + Text.slices(amount), sell ? Text.MELON : Text.COIN), sum));

        // ряд курса
        for (int i = 0; i < RATE_STEPS.length; i++) {
            int step = RATE_STEPS[i];
            set(RATE_MINUS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + Text.num(step) + " к курсу", Text.BAD),
                    List.of(Text.hint("ЛКМ", "дешевле на " + Text.num(step)))), t -> rate(-step));
            set(RATE_PLUS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + Text.num(step) + " к курсу", Text.RIND),
                    List.of(Text.hint("ЛКМ", "дороже на " + Text.num(step)))), t -> rate(step));
        }
        set(31, Items.button(fancy, Icon.PRICE, Items.title("Курс: " + Text.coins(rate) + " за 1 ломтик", Text.COIN),
                List.of(Text.gray("Сколько монет стоит один ломтик."),
                        Text.gray("Ставишь сам: от " + Text.num(st.minRate()) + " до " + Text.num(st.maxRate()) + "."),
                        Component.empty(),
                        Text.hint("ЛКМ", "вписать курс в чат"))), t -> {
            click();
            plugin.prompts().ask(viewer, "<#FFC46B>Сколько монет за 1 ломтик?", text -> {
                Long n = ChatPrompt.parseNumber(text);
                if (n == null || n < st.minRate() || n > st.maxRate()) {
                    plugin.send(viewer, "<#FF6B6B>Курс — число от " + Text.num(st.minRate()) + " до " + Text.num(st.maxRate()) + ".");
                } else {
                    rate = n;
                }
                open();
            }, this::open);
        });

        // ряд количества
        for (int i = 0; i < QTY_STEPS.length; i++) {
            int step = QTY_STEPS[i];
            set(QTY_MINUS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step + " ломт.", Text.BAD),
                    List.of(Text.hint("ЛКМ", "меньше на " + step))), t -> amount(-step));
            set(QTY_PLUS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step + " ломт.", Text.RIND),
                    List.of(Text.hint("ЛКМ", "больше на " + step))), t -> amount(step));
        }
        set(40, Items.button(fancy, Icon.AMOUNT, null, amount, Items.title("Количество: " + Text.slices(amount)),
                List.of(Text.gray(sell ? "Сколько ломтиков выставить." : "Сколько ломтиков хочешь купить."),
                        Text.gray("Их можно брать по частям."),
                        Component.empty(),
                        Text.hint("ЛКМ", "вписать количество в чат"))), t -> {
            click();
            plugin.prompts().ask(viewer, "<#FFC46B>Сколько ломтиков?", text -> {
                Long n = ChatPrompt.parseNumber(text);
                if (n == null || n < st.minAmount() || n > st.maxAmount()) {
                    plugin.send(viewer, "<#FF6B6B>Количество — число от " + st.minAmount() + " до " + Text.num(st.maxAmount()) + ".");
                } else {
                    amount = n.intValue();
                }
                open();
            }, this::open);
        });
        long maxAmount = sell ? slices : coins / Math.max(1, rate);
        set(44, Items.button(fancy, Icon.MAX, Items.title("Макс: " + Text.slices(Math.max(0, Math.min(maxAmount, st.maxAmount()))), Text.LAMP),
                List.of(Text.gray(sell ? "Все твои ломтики." : "Сколько хватит монет по этому курсу."),
                        Component.empty(), Text.hint("ЛКМ", "выбрать"))), t -> {
            long m = Math.min(sell ? svc.slices(viewer) : svc.coins(viewer) / Math.max(1, rate), st.maxAmount());
            if (m < st.minAmount()) {
                error();
                plugin.send(viewer, sell ? "<#FFC46B>У тебя нет ломтиков." : "<#FFC46B>Не хватает монет даже на 1 ломтик.");
                return;
            }
            amount = (int) m;
            click();
            refresh();
        });

        set(45, Items.button(fancy, Icon.BACK, Items.title("К бирже"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });

        boolean can = sell ? slices >= amount : coins >= cost;
        boolean slots = svc.activeCount(viewer.getUniqueId()) < st.maxOrdersPerPlayer();
        List<Component> okLore = new ArrayList<>();
        okLore.add(Text.kv(sell ? "Отложится" : "Отложится", sell ? Text.slices(amount) : Text.coins(cost), sell ? Text.MELON : Text.COIN));
        okLore.add(Text.kv("Заявка живёт", svc.hours(), Text.CREAM));
        okLore.add(Component.empty());
        if (!slots) {
            okLore.add(Text.line("У тебя уже " + st.maxOrdersPerPlayer() + " заявок — сними одну", Text.BAD));
        } else if (!can) {
            okLore.add(Text.line(sell ? "Не хватает " + Text.slices(amount - slices) : "Не хватает " + Text.coins(cost - coins), Text.BAD));
        } else {
            okLore.add(Text.hint("ЛКМ", "выставить заявку"));
        }
        boolean ready = can && slots;
        set(49, Items.button(fancy, ready ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(ready ? "Создать заявку" : "Пока нельзя", ready ? Text.RIND : Text.BAD), okLore), t -> create());

        set(53, Items.button(fancy, Icon.INFO, Items.title("Правила"),
                List.of(Text.kv("Заявка живёт", svc.hours(), Text.CREAM),
                        Text.kv("Заявок одновременно", "до " + st.maxOrdersPerPlayer(), Text.CREAM),
                        Text.kv("Комиссия", st.feeText() + " монетами с продавца ломтиков", Text.CREAM),
                        Component.empty(),
                        Text.gray("Пока заявка открыта, её ломтики или монеты"),
                        Text.gray("лежат в ней. Сняли или истёк срок —"),
                        Text.gray("всё вернётся, даже если ты не в сети."))));
    }

    private ItemStack typeButton(OrderType t) {
        boolean on = type == t;
        boolean sell = t == OrderType.SELL;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.gray(sell ? "Отдаёшь ломтики — получаешь монеты." : "Отдаёшь монеты — получаешь ломтики."));
        lore.add(Component.empty());
        lore.add(on ? Text.line("▸ Выбрано", Text.RIND) : Text.hint("ЛКМ", "выбрать"));
        ItemStack it = Items.button(fancy, sell ? Icon.TYPE_SELL : Icon.TYPE_BUY,
                Items.title(t.mine(), on ? (sell ? Text.MELON : Text.COIN) : Text.MUTED), lore);
        return on ? Items.glow(it) : it;
    }

    private void setType(OrderType t) {
        if (type == t) {
            return;
        }
        type = t;
        long best = plugin.service().best(t);
        if (best > 0) {
            rate = best;
        }
        click();
        refresh();
    }

    private void rate(long delta) {
        Settings st = plugin.settings();
        long next = Math.max(st.minRate(), Math.min(st.maxRate(), rate + delta));
        if (next == rate) {
            error();
            return;
        }
        rate = next;
        click();
        refresh();
    }

    private void amount(int delta) {
        Settings st = plugin.settings();
        int next = Math.max(st.minAmount(), Math.min(st.maxAmount(), amount + delta));
        if (next == amount) {
            error();
            return;
        }
        amount = next;
        click();
        refresh();
    }

    private void create() {
        ExchangeService.Result r = plugin.service().create(viewer, type, amount, rate);
        if (r == ExchangeService.Result.OK) {
            plugin.send(viewer, "<#5FD08A>Заявка выставлена: " + (type == OrderType.SELL ? "продаёшь " : "покупаешь ")
                    + Text.slices(amount) + " по " + Text.coins(rate) + ".");
            plugin.sound(viewer, Sound.ENTITY_VILLAGER_YES, 1.2f);
            go(new MyOrdersMenu(plugin, viewer));
            return;
        }
        plugin.explain(viewer, r);
        error();
        refresh();
    }
}
