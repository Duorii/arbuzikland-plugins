package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Меню-сетка: 5 рядов по 9 товаров (45 на страницу) и нижняя панель кнопок.
 *
 * <pre>
 *  0 .. 44                        товары
 * 45 46 47 48 49 50 51 52 53     ◀  сорт  категория  мои  обновить  просроч.  продать  кошелёк  ▶
 * </pre>
 */
public abstract class GridMenu<T> extends Menu {

    public static final int PER_PAGE = 45;
    public static final int PREV = 45;
    public static final int NEXT = 53;

    protected int page;

    protected GridMenu(ArbuzikAuction plugin, Player viewer, int page) {
        super(plugin, viewer);
        this.page = page;
    }

    @Override
    protected Background background() {
        return Background.GRID;
    }

    protected abstract List<T> entries();

    protected abstract void drawEntry(int slot, T entry);

    protected abstract void drawEmpty();

    protected abstract void drawBar(int page, int pages, int total);

    protected void pageChanged(int page) {}

    @Override
    protected final void draw() {
        List<T> all = entries();
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        if (page >= pages) {
            page = pages - 1;
        }
        if (page < 0) {
            page = 0;
        }
        int from = page * PER_PAGE;
        int to = Math.min(all.size(), from + PER_PAGE);
        for (int i = from; i < to; i++) {
            drawEntry(i - from, all.get(i));
        }
        if (all.isEmpty()) {
            drawEmpty();
        }

        final int pageCount = pages;
        if (page > 0) {
            set(PREV, Items.button(fancy, Icon.PREV, Items.title("Назад"),
                    List.of(Text.kv("Страница", (page) + " из " + pageCount, Text.CREAM),
                            Text.hint("ЛКМ", "листать"), Text.hint("Shift+ЛКМ", "в начало"))),
                    t -> {
                        page = t.isShiftClick() ? 0 : page - 1;
                        turned();
                    });
        } else {
            set(PREV, Items.button(fancy, Icon.PREV_OFF, Items.title("Это первая страница", Text.DIM), List.of()));
        }
        if (page < pages - 1) {
            set(NEXT, Items.button(fancy, Icon.NEXT, Items.title("Дальше"),
                    List.of(Text.kv("Страница", (page + 2) + " из " + pageCount, Text.CREAM),
                            Text.hint("ЛКМ", "листать"), Text.hint("Shift+ЛКМ", "в конец"))),
                    t -> {
                        page = t.isShiftClick() ? pageCount - 1 : page + 1;
                        turned();
                    });
        } else {
            set(NEXT, Items.button(fancy, Icon.NEXT_OFF, Items.title("Это последняя страница", Text.DIM), List.of()));
        }
        drawBar(page, pages, all.size());
    }

    /** Кнопка-подсказка «Как продать»: продажа идёт командой /ah sell, клик подставляет её в чат. */
    protected void sellButton(int slot) {
        long h = plugin.settings().durationMillis() / 3_600_000L;
        set(slot, Items.button(fancy, Icon.SELL, Items.title("Как продать", Text.RIND),
                List.of(Text.gray("Возьми предмет в руку и напиши:"),
                        Text.line("/ah sell <цена>", Text.LAMP),
                        Text.gray("  — цена за всё, что в руке;"),
                        Text.gray("    покупают и по частям"),
                        Text.line("/ah sell <цена> full", Text.LAMP),
                        Text.gray("  — купить можно только всё сразу"),
                        Component.empty(),
                        Text.gray("Лот висит " + h + " " + Text.plural(h, "час", "часа", "часов") + "."),
                        Text.hint("ЛКМ", "подставить команду в чат"))), t -> {
            click();
            close();
            viewer.sendMessage(Text.mm("<#5FD08A>◆</#5FD08A> <#FFF1E2>Аукцион</#FFF1E2> <#B7A9C9>·</#B7A9C9> <click:suggest_command:'/ah sell '>"
                    + "<hover:show_text:'Нажми, чтобы вписать'><#FFC46B><u>/ah sell \\<цена></u></hover></click>"
                    + " <#B8A6CC>— возьми предмет в руку и укажи цену за всё."));
        });
    }

    private void turned() {
        pageChanged(page);
        plugin.sound(viewer, Sound.ITEM_BOOK_PAGE_TURN, 1.1f);
        refresh();
    }
}
