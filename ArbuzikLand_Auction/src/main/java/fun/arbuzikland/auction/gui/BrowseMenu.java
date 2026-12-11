package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.model.Category;
import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.model.SortMode;
import fun.arbuzikland.auction.util.Text;
import fun.arbuzikland.auction.service.AuctionService;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Главное окно: все лоты, страницы, сортировка, фильтр и кнопки в другие окна. */
public final class BrowseMenu extends GridMenu<Lot> {

    private final ArbuzikAuction.Session session;

    public BrowseMenu(ArbuzikAuction plugin, Player viewer) {
        super(plugin, viewer, plugin.session(viewer).page);
        this.session = plugin.session(viewer);
    }

    @Override
    protected String titleText() {
        return "Аукцион";
    }

    @Override
    protected List<Lot> entries() {
        return plugin.service().browse(session.category, session.sort);
    }

    @Override
    protected void pageChanged(int page) {
        session.page = page;
    }

    @Override
    protected void drawEntry(int slot, Lot lot) {
        long now = System.currentTimeMillis();
        boolean own = lot.seller().equals(viewer.getUniqueId());
        boolean admin = viewer.hasPermission("arbuzik.auction.admin");
        List<Component> lore = LotView.info(lot, now);
        lore.add(Component.empty());
        if (own) {
            lore.add(Text.line("Это твой лот", Text.RIND));
            lore.add(Text.hint("ПКМ", "снять с продажи"));
        } else {
            lore.add(Text.hint("ЛКМ", "купить (выберешь сколько)"));
            lore.add(Text.hint("Shift+ПКМ", "купить весь лот сразу"));
        }
        if (admin && !own) {
            lore.add(Text.hint("Q", "снять лот (админ)"));
        }
        long id = lot.id();
        set(slot, LotView.display(fancy, lot.sample(), lot.amount(), lore), t -> {
            if (admin && !own && (t == ClickType.DROP || t == ClickType.CONTROL_DROP)) {
                plugin.service().cancel(viewer, id, true);
                return;
            }
            if (own) {
                if (t.isRightClick()) {
                    plugin.service().cancel(viewer, id, false);
                } else {
                    error();
                    plugin.send(viewer, "<#FFC46B>Свой лот купить нельзя :) Снять его — правой кнопкой.");
                }
                return;
            }
            Lot fresh = plugin.service().lot(id);
            if (fresh == null) {
                error();
                plugin.send(viewer, "<#FFC46B>Ой, этот лот уже купили или сняли.");
                refresh();
                return;
            }
            if (t == ClickType.SHIFT_RIGHT) {
                // мгновенная покупка всего, что осталось в лоте, без окна подтверждения
                AuctionService.BuyResult r = plugin.service().buy(viewer, id, fresh.amount());
                if (r != AuctionService.BuyResult.OK) {
                    BuyMenu.explain(plugin, viewer, r);
                    error();
                }
                refresh();
                return;
            }
            click();
            go(new BuyMenu(plugin, viewer, id));
        });
    }

    @Override
    protected void drawEmpty() {
        boolean filtered = session.category != Category.ALL;
        set(22, Items.button(fancy, Icon.EMPTY,
                Items.title(filtered ? "Тут пока пусто" : "Прилавок пока пуст", Text.LAMP),
                filtered
                        ? List.of(Text.gray("В разделе «" + session.category.title() + "» ничего нет."),
                                Text.gray("Попробуй другой фильтр."))
                        : List.of(Text.gray("Стань первым продавцом сезона!"),
                                Text.hint("Кнопка «Продать»", "выставить товар"))));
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
            SortMode[] all = SortMode.values();
            session.sort = t.isRightClick()
                    ? all[(session.sort.ordinal() + all.length - 1) % all.length]
                    : session.sort.next();
            this.page = 0;
            session.page = 0;
            click();
            refresh();
        });

        // 47 — категория
        int[] counts = new int[Category.values().length];
        for (Lot l : plugin.service().browse(Category.ALL, SortMode.NEWEST)) {
            counts[Category.of(l.sample()).ordinal()]++;
            counts[Category.ALL.ordinal()]++;
        }
        List<Component> catLore = new ArrayList<>();
        for (Category c : Category.values()) {
            String line = c.title() + " (" + counts[c.ordinal()] + ")";
            catLore.add(c == session.category
                    ? Text.line("▸ " + line, Text.RIND)
                    : Text.line("   " + line, counts[c.ordinal()] > 0 ? Text.MUTED : Text.DIM));
        }
        catLore.add(Component.empty());
        catLore.add(Text.hint("ЛКМ", "дальше"));
        catLore.add(Text.hint("ПКМ", "назад"));
        set(47, Items.button(fancy, Icon.FILTER, Items.title("Категория: " + session.category.title()), catLore), t -> {
            Category[] all = Category.values();
            session.category = t.isRightClick()
                    ? all[(session.category.ordinal() + all.length - 1) % all.length]
                    : session.category.next();
            this.page = 0;
            session.page = 0;
            click();
            refresh();
        });

        // 48 — мои товары
        int mine = plugin.service().activeCount(viewer.getUniqueId());
        set(48, Items.button(fancy, Icon.MY, Items.title("Мои товары"),
                List.of(Text.kv("На продаже", mine + " из " + plugin.settings().maxLotsPerPlayer(), Text.CREAM),
                        Component.empty(),
                        Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new MyLotsMenu(plugin, viewer));
        });

        // 49 — обновить (и номер страницы)
        set(49, Items.button(fancy, Icon.REFRESH, Items.title("Обновить аукцион", Text.RIND),
                List.of(Text.kv("Страница", (page + 1) + " из " + pages, Text.CREAM),
                        Text.kv("Лотов", Text.num(total), Text.CREAM),
                        Component.empty(),
                        Text.hint("ЛКМ", "обновить"))), t -> {
            plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f);
            refresh();
        });

        // 50 — просроченные
        int waiting = plugin.service().storedOf(viewer.getUniqueId()).size();
        var expired = Items.button(fancy, waiting > 0 ? Icon.EXPIRED_FULL : Icon.EXPIRED, Items.title("Просроченные"),
                List.of(waiting > 0
                                ? Text.line("Тебя ждут предметы: " + waiting, Text.LAMP)
                                : Text.gray("Тут лежат лоты, которые не купили"),
                        waiting > 0 ? Text.gray("Не купили вовремя или ты их снял") : Text.gray("вовремя. Сейчас пусто."),
                        Component.empty(),
                        Text.hint("ЛКМ", "открыть")));
        set(50, waiting > 0 ? Items.glow(expired) : expired, t -> {
            click();
            go(new StorageMenu(plugin, viewer));
        });

        // 51 — продать
        sellButton(51);

        // 52 — кошелёк и справка
        set(52, Items.button(fancy, Icon.WALLET, Items.title("Твой кошелёк", Text.COIN),
                List.of(Text.kv("Монет", Text.num((long) Math.floor(plugin.economy().balance(viewer))), Text.COIN),
                        Component.empty(),
                        Text.line("Как это работает:", Text.LAMP),
                        Text.gray("• продавец ставит цену за весь лот,"),
                        Text.gray("  покупатель берёт сколько нужно"),
                        Text.gray("• лот «целиком» — только всё сразу"),
                        Text.gray("• не продалось — заберёшь в «Просроченных»"),
                        Text.gray("• монеты приходят, даже если ты не в сети"))));
    }
}
