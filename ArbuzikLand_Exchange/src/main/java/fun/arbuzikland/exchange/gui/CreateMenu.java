package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Settings;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Новая заявка: что делаем (продаю ломтики / покупаю ломтики), курс за 1 ломтик и количество.
 * <pre>
 *  .     .    .    .     .     .    .    .     .       ряд 0
 *  .     .  [прод] .  [заявка] .  [пок]  .     .       ряд 1
 * −1K  −100  −10  −1   [курс]  +1  +10  +100  +1K      ряд 2
 * [рын] −64  −10  −1  [кол-во] +1  +10  +64  [макс]    ряд 3
 *  .     .    .    .  [готово] .    .    .     .       ряд 4
 * [наз]  .    .    .  [кошел.] .    .    .  [правила]  ряд 5
 * </pre>
 * Черновик живёт в сессии игрока: ввод числа в чат закрывает окно, а потом всё возвращается как было.
 */
public final class CreateMenu extends Menu {

    /** Черновик заявки. */
    public static final class Draft {
        public Side side = Side.SELL;
        public long rate = -1;
        public int amount = 10;
    }

    private static final int[] RATE_STEPS = {1, 10, 100, 1000};
    private static final int[] RATE_MINUS = {21, 20, 19, 18};
    private static final int[] RATE_PLUS = {23, 24, 25, 26};
    private static final int[] QTY_STEPS = {1, 10, 64};
    private static final int[] QTY_MINUS = {30, 29, 28};
    private static final int[] QTY_PLUS = {32, 33, 34};

    private final Draft d;

    public CreateMenu(ArbuzikExchange plugin, Player viewer) {
        super(plugin, viewer);
        this.d = plugin.session(viewer).draft;
        if (d.rate < 1) {
            d.rate = marketRate(d.side);
        }
    }

    @Override
    protected Background background() {
        return Background.CREATE;
    }

    @Override
    protected String titleText() {
        return "Новая заявка";
    }

    /** Курс «по рынку»: лучший чужой курс той же стороны, иначе последняя сделка, иначе 100. */
    private long marketRate(Side side) {
        Long best = plugin.service().bestRate(side, viewer.getUniqueId());
        if (best == null) {
            best = plugin.service().bestRate(side.other(), viewer.getUniqueId());
        }
        if (best == null) {
            best = plugin.service().stats(viewer.getUniqueId()).lastRate();
        }
        Settings s = plugin.settings();
        return Math.max(s.minRate(), Math.min(s.maxRate(), best == null ? 100 : best));
    }

    @Override
    protected void draw() {
        Settings s = plugin.settings();
        d.rate = Math.max(s.minRate(), Math.min(s.maxRate(), d.rate));
        d.amount = Math.max(1, Math.min(s.maxAmount(), d.amount));
        boolean selling = d.side == Side.SELL;
        long total = d.rate * d.amount;
        long fee = s.fee(total);
        long coins = (long) Math.floor(plugin.economy().balance(viewer));
        long slices = plugin.slices().balance(viewer.getUniqueId());
        int mine = plugin.service().activeCount(viewer.getUniqueId());
        boolean enough = selling ? slices >= d.amount : coins >= total;
        boolean slot = mine < s.maxOrdersPerPlayer();

        // 11 / 15 — что делаем
        sideButton(11, Side.SELL, List.of(
                Text.gray("Отдаёшь свои ломтики,"),
                Text.gray("получаешь монеты от покупателей."),
                Text.kv("У тебя ломтиков", Text.num(slices), Text.SLICE)));
        sideButton(15, Side.BUY, List.of(
                Text.gray("Откладываешь монеты,"),
                Text.gray("получаешь ломтики от продавцов."),
                Text.kv("У тебя монет", Text.num(coins), Text.COIN)));

        // 13 — как будет выглядеть заявка
        List<Component> preview = new ArrayList<>();
        preview.add(Text.separator());
        preview.add(Text.kv("Курс", Text.rate(d.rate), Text.COIN));
        preview.add(Text.kv("Количество", Text.slices(d.amount), Text.SLICE));
        preview.add(Text.kv("Сумма", Text.coins(total), Text.COIN));
        if (selling) {
            preview.add(Text.kv("Получишь, если всё купят", Text.coins(total - fee), Text.COIN));
            if (fee > 0) {
                preview.add(Text.kv("Комиссия " + s.feeText(), Text.coins(fee), Text.MUTED));
            }
            preview.add(Text.kv("Ломтики уйдут на биржу", Text.slices(d.amount), Text.SLICE));
        } else {
            preview.add(Text.kv("Монеты уйдут на биржу", Text.coins(total), Text.COIN));
            preview.add(Text.kv("Получишь", Text.slices(d.amount), Text.SLICE));
        }
        preview.add(Text.kv("Висит", "до " + s.durationHours() + " ч", Text.MUTED));
        Long rival = plugin.service().bestRate(d.side, viewer.getUniqueId());
        if (rival != null) {
            preview.add(Component.empty());
            preview.add(selling
                    ? Text.kv("Дешевле всех продают по", Text.num(rival), Text.LAMP)
                    : Text.kv("Дороже всех покупают по", Text.num(rival), Text.LAMP));
        }
        set(13, Items.glow(Items.counted(Items.button(fancy, selling ? Icon.ORDER_SELL_MINE : Icon.ORDER_BUY_MINE,
                Items.title(d.side.mine() + ": " + Text.num(d.amount) + " шт.", selling ? Text.SLICE : Text.COIN),
                preview), d.amount)));

        // ряд 2 — курс
        for (int i = 0; i < RATE_STEPS.length; i++) {
            int step = RATE_STEPS[i];
            String label = Text.num(step);
            set(RATE_MINUS[i], Items.button(fancy, Icon.MINUS, step, 1, Items.title("−" + label + " к курсу", Text.BAD),
                    List.of(Text.hint("ЛКМ", "дешевле на " + label), Text.hint("Shift+ЛКМ", "дешевле на " + Text.num(step * 10L)))),
                    t -> rate(-(long) step * (t.isShiftClick() ? 10 : 1)));
            set(RATE_PLUS[i], Items.button(fancy, Icon.PLUS, step, 1, Items.title("+" + label + " к курсу", Text.RIND),
                    List.of(Text.hint("ЛКМ", "дороже на " + label), Text.hint("Shift+ЛКМ", "дороже на " + Text.num(step * 10L)))),
                    t -> rate((long) step * (t.isShiftClick() ? 10 : 1)));
        }
        set(22, Items.button(fancy, Icon.COIN, Items.title("Курс: " + Text.coins(d.rate), Text.COIN),
                List.of(Text.gray("Сколько монет за 1 ломтик."),
                        Text.kv("Можно", Text.num(s.minRate()) + " – " + Text.num(s.maxRate()), Text.MUTED),
                        Component.empty(),
                        Text.hint("ЛКМ", "вписать курс в чат"))), t -> ask(true));

        // ряд 3 — количество
        for (int i = 0; i < QTY_STEPS.length; i++) {
            int step = QTY_STEPS[i];
            set(QTY_MINUS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step + " шт.", Text.BAD),
                    List.of(Text.hint("ЛКМ", "меньше на " + step))), t -> amount(-step));
            set(QTY_PLUS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step + " шт.", Text.RIND),
                    List.of(Text.hint("ЛКМ", "больше на " + step))), t -> amount(step));
        }
        set(31, Items.counted(Items.button(fancy, Icon.SLICES, Items.title("Количество: " + Text.slices(d.amount), Text.SLICE),
                List.of(Text.gray(selling ? "Сколько ломтиков продаёшь." : "Сколько ломтиков хочешь купить."),
                        Text.gray("Брать можно частями."),
                        Component.empty(),
                        Text.hint("ЛКМ", "вписать количество в чат"))), d.amount), t -> ask(false));

        // 27 — курс по рынку
        set(27, Items.button(fancy, Icon.RATE, Items.title("Курс по рынку", Text.LAMP),
                List.of(Text.gray("Поставить курс как у лучшей"),
                        Text.gray("заявки на бирже сейчас."),
                        Text.kv("Это", Text.coins(marketRate(d.side)), Text.COIN),
                        Component.empty(),
                        Text.hint("ЛКМ", "поставить"))), t -> {
            d.rate = marketRate(d.side);
            click();
            refresh();
        });

        // 35 — макс
        long maxAmount = selling ? slices : (d.rate > 0 ? coins / d.rate : 0);
        int max = (int) Math.max(0, Math.min(s.maxAmount(), maxAmount));
        set(35, Items.button(fancy, Icon.MAX, Items.title("Макс: " + Text.slices(max), Text.LAMP),
                List.of(selling ? Text.gray("Все твои ломтики") : Text.gray("Сколько хватит монет по этому курсу"),
                        Text.gray("(до " + Text.num(s.maxAmount()) + " за заявку)."),
                        Component.empty(),
                        Text.hint("ЛКМ", "выбрать"))), t -> {
            if (max < 1) {
                error();
                plugin.send(viewer, selling ? "<#FFC46B>У тебя нет ломтиков на продажу."
                        : "<#FFC46B>Монет не хватает даже на 1 ломтик по такому курсу.");
                return;
            }
            d.amount = max;
            click();
            refresh();
        });

        // 40 — выставить
        List<Component> lore = new ArrayList<>();
        lore.add(Text.kv("Заявка", d.side.mine().toLowerCase(), Text.CREAM));
        lore.add(Text.kv("Курс", Text.rate(d.rate), Text.COIN));
        lore.add(Text.kv("Количество", Text.slices(d.amount), Text.SLICE));
        lore.add(selling ? Text.kv("Уйдёт на биржу", Text.slices(d.amount), Text.SLICE)
                : Text.kv("Уйдёт на биржу", Text.coins(total), Text.COIN));
        lore.add(Component.empty());
        boolean ok = enough && slot;
        if (!slot) {
            lore.add(Text.line("Уже " + mine + " заявок — сними одну", Text.BAD));
        } else if (!enough) {
            lore.add(selling ? Text.line("Не хватает " + Text.slices(d.amount - slices), Text.BAD)
                    : Text.line("Не хватает " + Text.coins(total - coins), Text.BAD));
        } else {
            lore.add(Text.hint("ЛКМ", "выставить заявку"));
        }
        set(40, Items.button(fancy, ok ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(ok ? "Выставить заявку" : "Пока нельзя выставить", ok ? Text.RIND : Text.BAD), lore), t -> {
            ExchangeService.Result r = plugin.service().create(viewer, d.side, d.rate, d.amount);
            if (r == ExchangeService.Result.OK) {
                plugin.session(viewer).draft = new Draft();
                plugin.session(viewer).draft.side = d.side;
                plugin.session(viewer).filter = d.side == Side.SELL
                        ? fun.arbuzikland.exchange.model.Filter.SLICES : fun.arbuzikland.exchange.model.Filter.COINS;
                go(new MyOrdersMenu(plugin, viewer));
                return;
            }
            DealMenu.explain(plugin, viewer, r);
            error();
            refresh();
        });

        // низ
        set(45, Items.button(fancy, Icon.BACK, Items.title("К бирже"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        set(49, BrowseMenu.walletButton(plugin, fancy, viewer, false));
        set(53, Items.button(fancy, Icon.INFO, Items.title("Правила биржи"),
                List.of(Text.kv("Заявка висит", "до " + s.durationHours() + " ч", Text.CREAM),
                        Text.kv("Заявок одновременно", "до " + s.maxOrdersPerPlayer(), Text.CREAM),
                        Text.kv("Комиссия", s.feeText() + " с монет продавца ломтиков", Text.CREAM),
                        Component.empty(),
                        Text.gray("Ломтики или монеты заявки сразу"),
                        Text.gray("лежат у биржи — так сделка честная."),
                        Text.gray("Сняли заявку или вышел срок —"),
                        Text.gray("остаток вернётся, даже если ты не в сети."))));
    }

    private void sideButton(int slot, Side side, List<Component> about) {
        boolean on = d.side == side;
        List<Component> lore = new ArrayList<>(about);
        lore.add(Component.empty());
        lore.add(on ? Text.line("▸ Выбрано", Text.RIND) : Text.hint("ЛКМ", "выбрать"));
        var it = Items.button(fancy, side == Side.SELL ? Icon.SIDE_SELL : Icon.SIDE_BUY,
                Items.title(side.mine(), on ? (side == Side.SELL ? Text.SLICE : Text.COIN) : Text.DIM), lore);
        set(slot, on ? Items.glow(it) : it, t -> {
            if (d.side == side) {
                return;
            }
            d.side = side;
            d.rate = marketRate(side);
            click();
            refresh();
        });
    }

    private void rate(long delta) {
        Settings s = plugin.settings();
        long next = Math.max(s.minRate(), Math.min(s.maxRate(), d.rate + delta));
        if (next == d.rate) {
            error();
            return;
        }
        d.rate = next;
        click();
        refresh();
    }

    private void amount(int delta) {
        int next = Math.max(1, Math.min(plugin.settings().maxAmount(), d.amount + delta));
        if (next == d.amount) {
            error();
            return;
        }
        d.amount = next;
        click();
        refresh();
    }

    private void ask(boolean isRate) {
        click();
        plugin.prompts().ask(viewer, isRate
                        ? "<#B8A6CC>Впиши курс — сколько монет за 1 ломтик:"
                        : "<#B8A6CC>Впиши, сколько ломтиков " + (d.side == Side.SELL ? "продаёшь:" : "хочешь купить:"),
                text -> {
                    Long n = ChatPrompt.parseNumber(text);
                    if (n == null || n < 1) {
                        plugin.send(viewer, "<#FF6B6B>Это не похоже на число. Попробуй ещё раз.");
                    } else if (isRate) {
                        d.rate = n;
                    } else {
                        d.amount = (int) Math.min(Integer.MAX_VALUE, n);
                    }
                    new CreateMenu(plugin, viewer).open();
                },
                () -> new CreateMenu(plugin, viewer).open());
    }
}
