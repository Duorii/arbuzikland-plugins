package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.service.ExchangeService;
import fun.arbuzikland.exchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Главное окно биржи: все заявки, страницы, сортировка по дате и цене, фильтр «продают/покупают». */
public final class BrowseMenu extends GridMenu<Order> {

    private final ArbuzikExchange.Session session;

    public BrowseMenu(ArbuzikExchange plugin, Player viewer) {
        super(plugin, viewer, plugin.session(viewer).page);
        this.session = plugin.session(viewer);
    }

    @Override
    protected String titleText() {
        return "Биржа ломтиков";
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
        boolean own = o.owner().equals(viewer.getUniqueId());
        boolean admin = viewer.hasPermission("arbuzik.exchange.admin");
        List<Component> lore = OrderView.info(o, System.currentTimeMillis());
        lore.add(Component.empty());
        if (own) {
            lore.add(Text.line("Это твоя заявка", Text.RIND));
            lore.add(Text.hint("ПКМ", "снять и вернуть всё"));
        } else if (o.type() == OrderType.SELL) {
            lore.add(Text.hint("ЛКМ", "купить ломтики (выберешь сколько)"));
        } else {
            lore.add(Text.hint("ЛКМ", "продать ему ломтики"));
        }
        if (admin && !own) {
            lore.add(Text.hint("Q", "снять заявку (админ)"));
        }
        long id = o.id();
        set(slot, OrderView.display(fancy, o, lore), t -> {
            if (admin && !own && (t == ClickType.DROP || t == ClickType.CONTROL_DROP)) {
                plugin.service().cancel(viewer, id, true);
                return;
            }
            if (own) {
                if (t.isRightClick()) {
                    plugin.service().cancel(viewer, id, false);
                } else {
                    error();
                    plugin.send(viewer, "<#FFC46B>Это твоя заявка :) Снять её — правой кнопкой.");
                }
                return;
            }
            if (plugin.service().order(id) == null) {
                error();
                plugin.send(viewer, "<#FFC46B>Ой, эту заявку уже выполнили или сняли.");
                refresh();
                return;
            }
            click();
            go(new DealMenu(plugin, viewer, id));
        });
    }

    @Override
    protected void drawEmpty() {
        boolean filtered = session.filter != Filter.ALL;
        set(22, Items.button(fancy, Icon.EMPTY,
                Items.title(filtered ? "Тут пока пусто" : "Заявок пока нет", Text.LAMP),
                filtered
                        ? List.of(Text.gray("В разделе «" + session.filter.title() + "» ничего нет."),
                                Text.gray("Попробуй другой фильтр."))
                        : List.of(Text.gray("Стань первым на бирже сезона!"),
                                Text.hint("Кнопка «Создать заявку»", "продать или купить"))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        ExchangeService svc = plugin.service();

        // 46 — сортировка
        List<Component> sortLore = new ArrayList<>();
        for (SortMode m : SortMode.values()) {
            sortLore.add(m == session.sort ? Text.line("▸ " + m.title(), Text.RIND) : Text.line("   " + m.title(), Text.DIM));
        }
        sortLore.add(Component.empty());
        sortLore.add(Text.hint("ЛКМ", "дальше"));
        sortLore.add(Text.hint("ПКМ", "назад"));
        set(46, Items.button(fancy, Icon.SORT, Items.title("Сортировка"), sortLore), t -> {
            SortMode[] all = SortMode.values();
            session.sort = t.isRightClick() ? all[(session.sort.ordinal() + all.length - 1) % all.length] : session.sort.next();
            this.page = 0;
            session.page = 0;
            click();
            refresh();
        });

        // 47 — фильтр
        List<Component> fLore = new ArrayList<>();
        for (Filter f : Filter.values()) {
            int n = svc.browse(f, SortMode.NEWEST).size();
            String line = f.title() + " (" + n + ")";
            fLore.add(f == session.filter ? Text.line("▸ " + line, Text.RIND) : Text.line("   " + line, n > 0 ? Text.MUTED : Text.DIM));
        }
        fLore.add(Component.empty());
        fLore.add(Text.hint("ЛКМ", "дальше"));
        fLore.add(Text.hint("ПКМ", "назад"));
        set(47, Items.button(fancy, Icon.FILTER, Items.title("Показать: " + session.filter.title()), fLore), t -> {
            Filter[] all = Filter.values();
            session.filter = t.isRightClick() ? all[(session.filter.ordinal() + all.length - 1) % all.length] : session.filter.next();
            this.page = 0;
            session.page = 0;
            click();
            refresh();
        });

        // 48 — мои заявки
        int mine = svc.activeCount(viewer.getUniqueId());
        set(48, Items.button(fancy, Icon.MY, Items.title("Мои заявки"),
                List.of(Text.kv("Открыто", mine + " из " + plugin.settings().maxOrdersPerPlayer(), Text.CREAM),
                        Component.empty(), Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new MyOrdersMenu(plugin, viewer));
        });

        // 49 — обновить
        set(49, Items.button(fancy, Icon.REFRESH, Items.title("Обновить биржу", Text.RIND),
                List.of(Text.kv("Страница", (page + 1) + " из " + pages, Text.CREAM),
                        Text.kv("Заявок", Text.num(total), Text.CREAM),
                        Component.empty(), Text.hint("ЛКМ", "обновить"))), t -> {
            plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f);
            refresh();
        });

        // 50 — создать заявку
        set(50, Items.button(fancy, Icon.CREATE, Items.title("Создать заявку", Text.RIND),
                List.of(Text.gray("Продай ломтики за монеты"),
                        Text.gray("или купи ломтики у игроков."),
                        Text.gray("Курс за 1 ломтик ставишь сам."),
                        Component.empty(),
                        Text.hint("ЛКМ", "создать"))), t -> {
            click();
            go(new CreateMenu(plugin, viewer));
        });

        // 51 — курс
        long sell = svc.best(OrderType.SELL);
        long buy = svc.best(OrderType.BUY);
        set(51, Items.button(fancy, Icon.RATE, Items.title("Курс ломтика", Text.LAMP),
                List.of(Text.kv("Продают от", sell == 0 ? "—" : Text.coins(sell), Text.MELON),
                        Text.kv("Покупают до", buy == 0 ? "—" : Text.coins(buy), Text.COIN),
                        Component.empty(),
                        Text.gray("Лучшие цены среди открытых заявок."))));

        // 52 — кошелёк и правила
        set(52, Items.button(fancy, Icon.WALLET, Items.title("Твой кошелёк", Text.COIN),
                List.of(Text.kv("Монет", Text.num(svc.coins(viewer)), Text.COIN),
                        Text.kv("Ломтиков", Text.num(svc.slices(viewer)), Text.MELON),
                        Component.empty(),
                        Text.line("Как это работает:", Text.LAMP),
                        Text.gray("• в заявке лежат твои ломтики или монеты,"),
                        Text.gray("  их никто не потеряет"),
                        Text.gray("• комиссия " + plugin.settings().feeText() + " монетами — с того,"),
                        Text.gray("  кто продаёт ломтики"),
                        Text.gray("• заявка живёт " + svc.hours() + ", потом всё"),
                        Text.gray("  возвращается автору"))));
    }
}
