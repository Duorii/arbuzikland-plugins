package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.model.Trade;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Главное окно биржи: все заявки, страницы, сортировка, фильтр, кнопки в другие окна. */
public final class BrowseMenu extends GridMenu<Order> {

    private final ArbuzikExchange.Session session;

    public BrowseMenu(ArbuzikExchange plugin, Player viewer) {
        super(plugin, viewer, plugin.session(viewer).page);
        this.session = plugin.session(viewer);
    }

    @Override
    protected String titleText() {
        return "Биржа · " + session.filter.title();
    }

    @Override
    protected List<Order> entries() {
        return plugin.service().browse(session.filter, session.sort);
    }

    @Override
    protected void pageChanged(int page) {
        session.page = page;
    }

    @Override
    protected void drawEntry(int slot, Order o) {
        long now = System.currentTimeMillis();
        boolean own = o.owner().equals(viewer.getUniqueId());
        boolean admin = viewer.hasPermission("arbuzik.exchange.admin");
        List<Component> lore = OrderView.info(plugin, o, now);
        lore.add(Component.empty());
        if (own) {
            lore.add(Text.line("Это твоя заявка", Text.RIND));
            lore.add(Text.hint("ПКМ", "снять и вернуть остаток"));
        } else {
            lore.add(Text.hint("ЛКМ", o.side() == Side.SELL ? "купить ломтики" : "продать ломтики"));
        }
        if (admin && !own) {
            lore.add(Text.hint("Q", "снять заявку (админ)"));
        }
        long id = o.id();
        set(slot, OrderView.display(plugin, fancy, o, viewer.getUniqueId(), lore), t -> {
            if (admin && !own && (t == ClickType.DROP || t == ClickType.CONTROL_DROP)) {
                plugin.service().cancel(viewer, id, true);
                return;
            }
            if (own) {
                if (t.isRightClick()) {
                    plugin.service().cancel(viewer, id, false);
                } else {
                    error();
                    plugin.send(viewer, "<#FFC46B>Со своей заявкой торговать нельзя :) Снять её — правой кнопкой.");
                }
                return;
            }
            if (plugin.service().order(id) == null) {
                error();
                plugin.send(viewer, "<#FFC46B>Ой, эту заявку уже закрыли.");
                refresh();
                return;
            }
            click();
            go(new DealMenu(plugin, viewer, id));
        });
    }

    @Override
    protected void drawEmpty() {
        boolean slices = session.filter == Filter.SLICES;
        set(22, Items.button(fancy, Icon.EMPTY,
                Items.title(slices ? "Ломтики сейчас никто не продаёт" : "Монеты сейчас никто не продаёт", Text.LAMP),
                List.of(Text.gray(slices ? "Загляни в «Монеты» — там можно продать свои ломтики."
                                : "Загляни в «Ломтики» — там можно купить ломтики."),
                        Text.hint("Кнопка «Создать заявку»", "стань первым"))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        // 46 — сортировка
        List<Component> sortLore = new ArrayList<>();
        for (SortMode m : SortMode.values()) {
            sortLore.add(m == session.sort
                    ? Text.line("▸ " + m.title(), Text.RIND)
                    : Text.line("   " + m.title(), Text.DIM));
        }
        sortLore.add(Component.empty());
        sortLore.add(Text.hint("ЛКМ", "дальше"));
        sortLore.add(Text.hint("ПКМ", "назад"));
        set(46, Items.button(fancy, Icon.SORT, Items.title("Сортировка"), sortLore), t -> {
            session.sort = t.isRightClick() ? session.sort.prev() : session.sort.next();
            resetPage();
        });

        // 47 — категория: ломтики и монеты не смешиваются
        List<Component> fLore = new ArrayList<>();
        for (Filter f : Filter.values()) {
            int n = plugin.service().count(f.side());
            String line = f.title() + " (" + n + ")";
            fLore.add(f == session.filter
                    ? Text.line("▸ " + line, f == Filter.SLICES ? Text.SLICE : Text.COIN)
                    : Text.line("   " + line, n > 0 ? Text.MUTED : Text.DIM));
            fLore.add(Text.line("     " + f.about(), Text.DIM));
        }
        fLore.add(Component.empty());
        fLore.add(Text.gray("Ломтики — тут покупаешь ломтики за монеты."));
        fLore.add(Text.gray("Монеты — тут продаёшь ломтики за монеты."));
        fLore.add(Component.empty());
        fLore.add(Text.hint("ЛКМ", "переключить"));
        Filter other = session.filter.next();
        set(47, Items.button(fancy, session.filter == Filter.SLICES ? Icon.CAT_SLICES : Icon.CAT_COINS,
                Items.title("Категория: " + session.filter.title(), session.filter == Filter.SLICES ? Text.SLICE : Text.COIN), fLore), t -> {
            session.filter = t.isRightClick() ? session.filter.prev() : other;
            this.page = 0;
            session.page = 0;
            click();
            go(new BrowseMenu(plugin, viewer)); // заголовок окна меняется — открываем заново
        });

        // 48 — мои заявки
        int mine = plugin.service().activeCount(viewer.getUniqueId());
        set(48, Items.button(fancy, Icon.MY, Items.title("Мои заявки"),
                List.of(Text.kv("Активных", mine + " из " + plugin.settings().maxOrdersPerPlayer(), Text.CREAM),
                        Component.empty(),
                        Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new MyOrdersMenu(plugin, viewer));
        });

        // 49 — обновить
        set(49, Items.button(fancy, Icon.REFRESH, Items.title("Обновить биржу", Text.RIND),
                List.of(Text.kv("Страница", (page + 1) + " из " + pages, Text.CREAM),
                        Text.kv("Заявок", Text.num(total), Text.CREAM),
                        Component.empty(),
                        Text.hint("ЛКМ", "обновить"))), t -> {
            plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f);
            refresh();
        });

        // 50 — курс ломтика
        set(50, rateButton(plugin, fancy, viewer), null);

        // 51 — создать заявку
        int left = plugin.settings().maxOrdersPerPlayer() - mine;
        set(51, Items.button(fancy, Icon.CREATE, Items.title("Создать заявку", Text.RIND),
                List.of(Text.gray("Продай свои ломтики за монеты"),
                        Text.gray("или купи ломтики у других игроков."),
                        Text.gray("Курс за 1 ломтик ставишь сам."),
                        Component.empty(),
                        left > 0 ? Text.kv("Можно создать ещё", Integer.toString(left), Text.CREAM)
                                : Text.line("Все " + plugin.settings().maxOrdersPerPlayer() + " заявок уже заняты", Text.BAD),
                        Text.hint("ЛКМ", "открыть"))), t -> {
            if (left <= 0) {
                error();
                plugin.send(viewer, "<#FFC46B>У тебя уже " + mine + " заявок — сними одну в «Моих заявках».");
                return;
            }
            click();
            CreateMenu.Draft d = plugin.session(viewer).draft;
            if (d.side != session.filter.side()) {
                d.side = session.filter.side();
                d.rate = -1; // курс подберётся по рынку этой категории
            }
            go(new CreateMenu(plugin, viewer));
        });

        // 52 — кошелёк
        set(52, walletButton(plugin, fancy, viewer, true));
    }

    private void resetPage() {
        this.page = 0;
        session.page = 0;
        click();
        refresh();
    }

    // ---------- общие кнопки ----------

    static org.bukkit.inventory.ItemStack walletButton(ArbuzikExchange plugin, boolean fancy, Player viewer, boolean howTo) {
        long coins = (long) Math.floor(plugin.economy().balance(viewer));
        long slices = plugin.slices().balance(viewer.getUniqueId());
        List<Component> lore = new ArrayList<>();
        lore.add(Text.kv("Монет", Text.num(coins), Text.COIN));
        lore.add(Text.kv("Ломтиков", Text.num(slices), Text.SLICE));
        if (howTo) {
            String fee = plugin.settings().feeText();
            lore.add(Component.empty());
            lore.add(Text.line("Как это работает:", Text.LAMP));
            lore.add(Text.gray("• игроки сами ставят курс за 1 ломтик"));
            lore.add(Text.gray("• ломтики или монеты заявки лежат у биржи,"));
            lore.add(Text.gray("  обмануть никто не сможет"));
            lore.add(Text.gray("• комиссия " + fee + " — с монет продавца ломтиков"));
            lore.add(Text.gray("• заявка висит до " + plugin.settings().durationHours() + " ч, потом остаток вернётся"));
            lore.add(Text.gray("• выплата придёт, даже если ты не в сети"));
        }
        return Items.button(fancy, Icon.WALLET, Items.title("Твой кошелёк", Text.COIN), lore);
    }

    static org.bukkit.inventory.ItemStack rateButton(ArbuzikExchange plugin, boolean fancy, Player viewer) {
        ExchangeService.Stats st = plugin.service().stats(viewer.getUniqueId());
        List<Component> lore = new ArrayList<>();
        lore.add(Text.kv("Дешевле всего продают", st.bestSell() == null ? "—" : Text.coins(st.bestSell()), Text.COIN));
        lore.add(Text.kv("Дороже всего покупают", st.bestBuy() == null ? "—" : Text.coins(st.bestBuy()), Text.COIN));
        lore.add(Text.kv("Последняя сделка", st.lastRate() == null ? "ещё не было" : Text.coins(st.lastRate()), Text.CREAM));
        lore.add(Text.kv("Средний курс за сутки", st.avg24h() == null ? "—" : Text.coins(st.avg24h()), Text.CREAM));
        lore.add(Text.kv("Ломтиков за сутки", Text.num(st.volume24h()) + " (" + st.trades24h() + " "
                + Text.plural(st.trades24h(), "сделка", "сделки", "сделок") + ")", Text.SLICE));
        if (!st.recent().isEmpty()) {
            lore.add(Component.empty());
            lore.add(Text.line("Последние сделки:", Text.LAMP));
            long now = System.currentTimeMillis();
            for (Trade t : st.recent()) {
                lore.add(Text.line(Component.text()
                        .append(Component.text(" " + Text.num(t.amount()) + " шт. ", Text.SLICE))
                        .append(Component.text("по " + Text.num(t.rate()), Text.COIN))
                        .append(Component.text("  " + ago(now - t.at()), Text.DIM))
                        .build()));
            }
        }
        lore.add(Component.empty());
        lore.add(Text.gray("Курс — монет за 1 ломтик."));
        return Items.button(fancy, Icon.RATE, Items.title("Курс ломтика", Text.LAMP), lore);
    }

    private static String ago(long ms) {
        long min = ms / 60_000L;
        if (min < 1) {
            return "только что";
        }
        if (min < 60) {
            return min + " мин назад";
        }
        long h = min / 60;
        if (h < 24) {
            return h + " ч назад";
        }
        return (h / 24) + " д назад";
    }
}
