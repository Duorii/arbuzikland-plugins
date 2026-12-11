package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.util.Text;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Меню-сетка: 4 ряда по 9 товаров (36 на страницу) и нижняя панель кнопок.
 *
 * <pre>
 *  0  1  2  3  4  5  6  7  8
 *  9 ..                    17     товары
 * 18 ..                    26
 * 27 ..                    35
 * 36 37 38 39 40 41 42 43 44     ◀  сорт  фильтр  мои  обновить  просроч.  продать  кошелёк  ▶
 * </pre>
 */
public abstract class GridMenu<T> extends Menu {

    public static final int PER_PAGE = 36;
    public static final int PREV = 36;
    public static final int NEXT = 44;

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

    private void turned() {
        pageChanged(page);
        plugin.sound(viewer, Sound.ITEM_BOOK_PAGE_TURN, 1.1f);
        refresh();
    }
}
