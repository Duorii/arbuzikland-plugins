package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.service.Inventories;
import fun.arbuzikland.auction.util.Settings;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/**
 * Выставить товар: клик по предмету в своём инвентаре внизу → цена и количество кнопками
 * (или вписать в чат) → «Выставить». Предметы забираются только в момент подтверждения.
 * <pre>
 *   .     .     .     .  [товар]   .     .     .      .       ряд 1 (ряд 2 — воздух)
 * −1000 −100  −10   −1  [цена]    +1   +10   +100  +1000      ряд 3
 *   .   −64   −10   −1  [кол-во]  +1   +10   +64   [макс]     ряд 4
 * [назад] .    .     .  [выставить] .   .     .   [правила]   ряд 5
 * </pre>
 */
public final class SellMenu extends Menu {

    private static final int[] PRICE_STEPS = {1, 10, 100, 1000};
    private static final int[] PRICE_MINUS = {30, 29, 28, 27};
    private static final int[] PRICE_PLUS = {32, 33, 34, 35};
    private static final int[] AMOUNT_STEPS = {1, 10, 64};
    private static final int[] AMOUNT_MINUS = {39, 38, 37};
    private static final int[] AMOUNT_PLUS = {41, 42, 43};

    private ItemStack sample;
    private int amount;
    private long price;

    public SellMenu(ArbuzikAuction plugin, Player viewer) {
        super(plugin, viewer);
        long last = plugin.session(viewer).lastPrice;
        this.price = last > 0 ? last : plugin.settings().defaultPrice();
    }

    @Override
    protected Background background() {
        return Background.SELL;
    }

    @Override
    protected String titleText() {
        return "Продажа";
    }

    private int have() {
        return sample == null ? 0 : Inventories.count(viewer, sample);
    }

    @Override
    protected void draw() {
        Settings s = plugin.settings();
        int have = have();
        if (sample != null && have == 0) {
            sample = null;
        }
        if (sample != null) {
            amount = Math.max(1, Math.min(amount, Math.min(have, s.maxAmountPerLot())));
        }
        price = Math.max(s.minPrice(), Math.min(s.maxPrice(), price));

        // 13 — выбранный предмет
        if (sample == null) {
            set(13, Items.button(fancy, Icon.PICK, Items.title("Выбери предмет", Text.LAMP),
                    List.of(Text.gray("Нажми на предмет в своём"),
                            Text.gray("инвентаре внизу — он появится здесь."))));
        } else {
            List<Component> lore = new ArrayList<>();
            lore.add(Text.kv("Выставляешь", Text.pieces(amount), Text.RIND));
            lore.add(Text.kv("Есть у тебя", Text.pieces(have), Text.CREAM));
            OptionalLong cheapest = plugin.service().cheapestSimilar(sample, viewer.getUniqueId());
            if (cheapest.isPresent()) {
                lore.add(Text.kv("Сейчас продают от", Text.coins(cheapest.getAsLong()), Text.COIN));
            } else {
                lore.add(Text.line("Таких на аукционе пока нет — назначай цену!", Text.MUTED));
            }
            lore.add(Component.empty());
            lore.add(Text.hint("ЛКМ", "убрать выбор"));
            set(13, LotView.display(fancy, sample, amount, lore), t -> {
                sample = null;
                click();
                refresh();
            });
        }

        // ряд цены
        for (int i = 0; i < PRICE_STEPS.length; i++) {
            int step = PRICE_STEPS[i];
            String label = Text.num(step);
            set(PRICE_MINUS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + label + " к цене", Text.BAD),
                    List.of(Text.hint("ЛКМ", "дешевле на " + label))), t -> price(-step));
            set(PRICE_PLUS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + label + " к цене", Text.RIND),
                    List.of(Text.hint("ЛКМ", "дороже на " + label))), t -> price(step));
        }
        List<Component> priceLore = new ArrayList<>();
        priceLore.add(Text.kv("Цена за 1 шт.", Text.coins(price), Text.COIN));
        if (sample != null) {
            priceLore.add(Text.kv("За всё", Text.coins(price * amount), Text.COIN));
        }
        priceLore.add(Component.empty());
        priceLore.add(Text.hint("ЛКМ", "вписать цену в чат"));
        set(31, Items.button(fancy, Icon.COIN, Items.title("Цена: " + Text.coins(price), Text.COIN), priceLore),
                t -> askPrice());

        // ряд количества
        for (int i = 0; i < AMOUNT_STEPS.length; i++) {
            int step = AMOUNT_STEPS[i];
            set(AMOUNT_MINUS[i], Items.button(fancy, Icon.MINUS, step, step, Items.title("−" + step + " шт.", Text.BAD),
                    List.of(Text.hint("ЛКМ", "меньше на " + step))), t -> amount(-step));
            set(AMOUNT_PLUS[i], Items.button(fancy, Icon.PLUS, step, step, Items.title("+" + step + " шт.", Text.RIND),
                    List.of(Text.hint("ЛКМ", "больше на " + step))), t -> amount(step));
        }
        set(40, Items.button(fancy, Icon.AMOUNT, null, Math.max(1, amount),
                Items.title("Количество: " + (sample == null ? "—" : Text.pieces(amount)), Text.CREAM),
                List.of(Text.gray("Сколько штук выставить одним лотом."),
                        Text.gray("Покупатели смогут брать частями."),
                        Component.empty(),
                        Text.hint("ЛКМ", "вписать количество в чат"))), t -> askAmount());
        set(44, Items.button(fancy, Icon.MAX, Items.title("Макс: всё, что есть", Text.LAMP),
                List.of(Text.gray("Выставить все такие предметы"),
                        Text.gray("из инвентаря (до " + Text.num(s.maxAmountPerLot()) + " шт.)."),
                        Component.empty(),
                        Text.hint("ЛКМ", "выбрать"))), t -> {
            if (sample == null) {
                error();
                return;
            }
            amount = Math.min(have(), s.maxAmountPerLot());
            click();
            refresh();
        });

        // нижний ряд
        set(45, Items.button(fancy, Icon.BACK, Items.title("К аукциону"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        boolean ready = sample != null;
        List<Component> confirmLore = new ArrayList<>();
        if (ready) {
            confirmLore.add(Text.kv("Товар", Text.pieces(amount), Text.CREAM));
            confirmLore.add(Text.kv("Цена за 1 шт.", Text.coins(price), Text.COIN));
            confirmLore.add(Text.kv("Получишь за всё", Text.coins(income(price * amount)), Text.COIN));
            confirmLore.add(Component.empty());
            confirmLore.add(Text.hint("ЛКМ", "выставить на аукцион"));
        } else {
            confirmLore.add(Text.gray("Сначала выбери предмет внизу."));
        }
        set(49, Items.button(fancy, ready ? Icon.CONFIRM : Icon.CONFIRM_OFF,
                Items.title(ready ? "Выставить" : "Выставить", ready ? Text.RIND : Text.DIM), confirmLore), t -> confirm());
        List<Component> rules = new ArrayList<>();
        rules.add(Text.kv("Лот висит", hours(s), Text.CREAM));
        rules.add(Text.kv("Лотов одновременно", "до " + s.maxLotsPerPlayer(), Text.CREAM));
        rules.add(Text.kv("Налог с продажи", s.saleTaxPercent() > 0 ? trim(s.saleTaxPercent()) + "%" : "нет", Text.CREAM));
        rules.add(Component.empty());
        rules.add(Text.gray("Не купили вовремя — предмет вернётся"));
        rules.add(Text.gray("в «Просроченные», ничего не пропадёт."));
        set(53, Items.button(fancy, Icon.INFO, Items.title("Правила"), rules));
    }

    private long income(long total) {
        return total - (long) Math.floor(total * plugin.settings().saleTaxPercent() / 100.0);
    }

    private static String hours(Settings s) {
        long h = s.durationMillis() / 3_600_000L;
        return h + " " + Text.plural(h, "час", "часа", "часов");
    }

    private static String trim(double d) {
        return d == Math.floor(d) ? Long.toString((long) d) : Double.toString(d);
    }

    @Override
    public void clickBottom(int slot, ItemStack item, ClickType type) {
        if (item == null || item.getType().isAir()) {
            return;
        }
        if (plugin.settings().blacklist().contains(item.getType())) {
            error();
            plugin.send(viewer, "<#FF6B6B>Этот предмет нельзя продавать на аукционе.");
            return;
        }
        sample = item.asOne();
        // клик берёт стопку, Shift+клик — все такие предметы
        amount = type.isShiftClick() ? have() : item.getAmount();
        OptionalLong cheapest = plugin.service().cheapestSimilar(sample, viewer.getUniqueId());
        if (cheapest.isPresent() && plugin.session(viewer).lastPrice <= 0) {
            price = cheapest.getAsLong();
        }
        plugin.sound(viewer, Sound.ITEM_BUNDLE_INSERT, 1.1f);
        refresh();
    }

    private void price(long delta) {
        Settings s = plugin.settings();
        long next = Math.max(s.minPrice(), Math.min(s.maxPrice(), price + delta));
        if (next == price) {
            error();
            return;
        }
        price = next;
        click();
        refresh();
    }

    private void amount(int delta) {
        if (sample == null) {
            error();
            return;
        }
        int next = Math.max(1, Math.min(Math.min(have(), plugin.settings().maxAmountPerLot()), amount + delta));
        if (next == amount) {
            error();
            return;
        }
        amount = next;
        click();
        refresh();
    }

    private void askPrice() {
        click();
        plugin.prompts().ask(viewer, "<#FFF1E2>Напиши в чат цену за 1 штуку <#7C6C90>(можно «1500», «2к»)",
                text -> {
                    Long v = ChatPrompt.parseNumber(text);
                    if (v == null || v < 1) {
                        plugin.send(viewer, "<#FF6B6B>Это не похоже на цену. Оставил как было.");
                    } else {
                        price = v;
                    }
                    reopen();
                }, this::reopen);
    }

    private void askAmount() {
        if (sample == null) {
            error();
            return;
        }
        click();
        plugin.prompts().ask(viewer, "<#FFF1E2>Сколько штук выставить? <#7C6C90>(у тебя " + Text.num(have()) + ")",
                text -> {
                    Long v = ChatPrompt.parseNumber(text);
                    if (v == null || v < 1) {
                        plugin.send(viewer, "<#FF6B6B>Это не похоже на число. Оставил как было.");
                    } else {
                        amount = (int) Math.min(Integer.MAX_VALUE, v);
                    }
                    reopen();
                }, this::reopen);
    }

    private void reopen() {
        open();
    }

    private void confirm() {
        if (sample == null) {
            error();
            plugin.send(viewer, "<#FFC46B>Сначала нажми на предмет в своём инвентаре.");
            return;
        }
        int have = have();
        if (have < amount) {
            error();
            plugin.send(viewer, "<#FF6B6B>У тебя уже нет столько этих предметов.");
            refresh();
            return;
        }
        plugin.session(viewer).lastPrice = price;
        if (plugin.service().sell(viewer, sample, amount, price)) {
            go(new MyLotsMenu(plugin, viewer));
        } else {
            error();
            refresh();
        }
    }
}
