package fun.arbuzikland.ranks.gui;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.hook.LuckHook;
import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Settings;
import fun.arbuzikland.ranks.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Главное окно /ранги.
 * <pre>
 *  ряд 1:  .  .  [Крестьянин] [Воин] [Рыцарь] [Колдун] [Чародей]  .  .
 *  ряд 3:  .  .  [мой ранг]  .  [купить на сайте]  .  [донат-кейс]  .  .
 *  ряд 4:  .  .  [цвет ника] .  [подарить Воина]   .  [как это работает] .  .
 *  ряд 5:  .  .  .  .  [закрыть]  .  .  .  .
 * </pre>
 */
public final class RanksMenu extends Menu {

    private static final int FIRST_CARD = 11;

    public RanksMenu(ArbuzikRanks plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() {
        return Background.RANKS;
    }

    @Override
    protected String titleText() {
        return "Привилегии";
    }

    @Override
    protected void draw() {
        Settings st = plugin.settings();
        LuckHook.Held held = plugin.service().held(viewer);
        Rank mine = held.rank();

        List<Rank> ranks = st.ranks();
        for (int i = 0; i < ranks.size() && i < 5; i++) {
            Rank r = ranks.get(i);
            set(FIRST_CARD + i, card(r, mine), t -> {
                click();
                if (!r.forSale()) {
                    plugin.send(viewer, "<" + r.hex() + ">" + r.name() + "</" + r.hex() + "> — это все игроки сервера. Он у тебя уже есть :)");
                    return;
                }
                shopLink(r);
            });
        }

        // 29 — мой ранг
        List<Component> myLore = new ArrayList<>();
        myLore.add(Text.kv("Ранг", mine == null ? "—" : mine.name(), mine == null ? Text.CREAM : mine.color()));
        if (mine != null && !mine.isDefault()) {
            myLore.add(Text.kv("Осталось", plugin.service().until(held.until()), Text.CREAM));
        }
        myLore.add(Component.empty());
        myLore.add(Text.gray("Ранг не сгорает при вайпе:"));
        myLore.add(Text.gray("он хранится отдельно от мира."));
        set(29, Items.button(fancy, Icon.MY_RANK, Items.title("Мой ранг", mine == null ? Text.CREAM : mine.color()), myLore));

        // 31 — купить на сайте
        set(31, Items.button(fancy, Icon.SHOP, Items.title("Купить или продлить", Text.RIND),
                List.of(Text.gray("Ранги продаются на сайте:"),
                        Text.line(st.shopUrl().replaceFirst("^https?://", ""), Text.LAMP),
                        Text.gray("Месяц, 3 месяца со скидкой 15%"),
                        Text.gray("или навсегда (цена за 3 месяца)."),
                        Text.gray("Повышение — доплата только разницы."),
                        Text.gray("Ранг придёт в игру сам за пару секунд."),
                        Component.empty(),
                        Text.hint("ЛКМ", "получить ссылку в чат"))), t -> {
            click();
            shopLink(null);
        });

        // 33 — донат-кейс (следующий этап)
        set(33, Items.button(fancy, Icon.CASE, Items.title("Донат-кейс", Text.LAMP),
                List.of(Text.gray("Внутри — ранги на разный срок"),
                        Text.gray("и арбузная косметика."),
                        Component.empty(),
                        Text.kv("Цена", "149 ломтиков", Text.MELON),
                        Text.gray("или очки мастерства рыбалки"),
                        Component.empty(),
                        Text.line("Скоро откроется!", Text.LAMP))));

        // 38 — цвет ника
        boolean canColor = viewer.hasPermission("arbuzik.ranks.namecolor");
        Rank colorFrom = firstWith(st, "arbuzik.ranks.namecolor");
        set(38, Items.button(fancy, canColor ? Icon.PALETTE : Icon.PALETTE_OFF,
                Items.title("Цвет ника", canColor ? Text.CREAM : Text.DIM),
                canColor
                        ? List.of(Text.gray("Ник в чате и TAB своим цветом."), Component.empty(), Text.hint("ЛКМ", "выбрать цвет"))
                        : List.of(Text.gray("Доступно с ранга " + (colorFrom == null ? "Воин" : colorFrom.name()) + "."))), t -> {
            if (!canColor) {
                error();
                return;
            }
            click();
            go(new ColorMenu(plugin, viewer));
        });

        // 40 — подарок
        Rank gift = st.rank(st.grantRank());
        boolean canGift = viewer.hasPermission("arbuzik.ranks.grant");
        Rank giftFrom = firstWith(st, "arbuzik.ranks.grant");
        String giftName = gift == null ? "ранг" : gift.name();
        List<Component> giftLore = new ArrayList<>();
        giftLore.add(Text.gray("Подари другу ранг " + giftName));
        giftLore.add(Text.gray("на " + st.grantDays() + " дней — " + st.grantPerMonth() + " раза в месяц."));
        giftLore.add(Component.empty());
        if (canGift) {
            giftLore.add(Text.hint("ЛКМ", "вписать ник друга"));
        } else {
            giftLore.add(Text.line("Только для ранга " + (giftFrom == null ? "Чародей" : giftFrom.name()) + ".", Text.DIM));
        }
        set(40, Items.button(fancy, canGift ? Icon.GIFT : Icon.GIFT_OFF,
                Items.title("Подарить " + giftName + "а", canGift ? Text.LAMP : Text.DIM), giftLore), t -> {
            if (!canGift) {
                error();
                return;
            }
            click();
            plugin.prompts().ask(viewer, "<#FFC46B>Напиши ник друга, которому даришь ранг " + giftName + ":",
                    nick -> plugin.service().grant(viewer, nick.split(" ")[0]),
                    () -> new RanksMenu(plugin, viewer).open());
        });

        // 42 — как это работает
        set(42, Items.button(fancy, Icon.INFO, Items.title("Как это работает"),
                List.of(Text.gray("• каждый ранг включает всё,"),
                        Text.gray("  что есть у рангов ниже"),
                        Text.gray("• только красота и удобство —"),
                        Text.gray("  на выживание донат не влияет"),
                        Text.gray("• срок — " + st.durationDays() + " дней, при вайпе"),
                        Text.gray("  ранг остаётся"),
                        Text.gray("• значок ранга виден в чате,"),
                        Text.gray("  TAB и над головой"))));

        // 49 — закрыть
        set(49, Items.button(fancy, Icon.CLOSE, Items.title("Закрыть", Text.BAD), List.of()), t -> {
            click();
            close();
        });
    }

    private ItemStack card(Rank r, Rank mine) {
        List<Component> lore = new ArrayList<>();
        lore.add(Text.separator());
        for (String perk : r.perks()) {
            lore.add(Text.line("✦ ", r.color()).append(Text.line(perk, Text.CREAM)));
        }
        if (r.index() > 1) {
            lore.add(Text.line("✦ ", r.color()).append(Text.line("и всё, что у рангов ниже", Text.MUTED)));
        }
        lore.add(Component.empty());
        if (r.forSale()) {
            lore.add(Text.kv("Цена", r.price() + " ₽ / " + plugin.settings().durationDays() + " дней", Text.COIN));
        }
        boolean have = mine != null && mine.index() >= r.index();
        if (mine != null && mine.index() == r.index()) {
            lore.add(Text.line("▸ Это твой ранг", Text.RIND));
        } else if (have) {
            lore.add(Text.line("▸ Уже входит в твой ранг", Text.RIND));
        }
        if (r.forSale()) {
            lore.add(Text.hint("ЛКМ", mine != null && mine.index() == r.index() ? "продлить на сайте" : "купить на сайте"));
        }
        ItemStack it = Items.button(fancy, Icon.emblem(r.glyph()), Items.title(r.name(), r.color()), lore);
        return mine != null && mine.index() == r.index() ? Items.glow(it) : it;
    }

    private static Rank firstWith(Settings st, String perm) {
        for (Rank r : st.ranks()) {
            if (r.perms().contains(perm)) {
                return r;
            }
        }
        return null;
    }

    private void shopLink(Rank r) {
        close();
        String url = plugin.settings().shopUrl();
        String what = r == null ? "привилегии" : "ранг <" + r.hex() + ">" + r.name() + "</" + r.hex() + "> за " + r.price() + " ₽";
        viewer.sendMessage(Text.mm(plugin.settings().prefix() + "<#B8A6CC>Купить " + what + " можно на сайте: ")
                .append(Text.line(url.replaceFirst("^https?://", ""), Text.LAMP)
                        .decorate(net.kyori.adventure.text.format.TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl(url))));
        plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f);
    }
}
