package fun.arbuzikland.auction.gui;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.model.StoredItem;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** «Просроченные»: не купленные вовремя и снятые лоты. Клик — забрать. */
public final class StorageMenu extends GridMenu<StoredItem> {

    public StorageMenu(ArbuzikAuction plugin, Player viewer) {
        super(plugin, viewer, 0);
    }

    @Override
    protected String titleText() {
        return "Просроченные";
    }

    @Override
    protected List<StoredItem> entries() {
        return plugin.service().storedOf(viewer.getUniqueId());
    }

    private static String reason(StoredItem.Reason r) {
        return switch (r) {
            case EXPIRED -> "Не купили вовремя";
            case CANCELLED -> "Ты снял с продажи";
            case REMOVED_BY_ADMIN -> "Снято администратором";
            case UNDELIVERED -> "Не влезло при покупке";
        };
    }

    @Override
    protected void drawEntry(int slot, StoredItem s) {
        List<Component> lore = new ArrayList<>();
        lore.add(Text.kv("Почему здесь", reason(s.reason()), Text.LAMP));
        lore.add(Text.kv("Количество", Text.pieces(s.amount()), Text.CREAM));
        lore.add(Component.empty());
        lore.add(Text.hint("ЛКМ", "забрать в инвентарь"));
        long id = s.id();
        set(slot, LotView.display(fancy, s.sample(), s.amount(), lore), t -> take(id));
    }

    private void take(long id) {
        int got = plugin.service().claim(viewer, id);
        if (got <= 0) {
            error();
            plugin.send(viewer, "<#FFC46B>В инвентаре нет места — освободи пару ячеек.");
        } else {
            plugin.sound(viewer, Sound.ENTITY_ITEM_PICKUP, 1f);
        }
        refresh();
    }

    @Override
    protected void drawEmpty() {
        set(22, Items.button(fancy, Icon.EMPTY, Items.title("Здесь пусто", Text.RIND),
                List.of(Text.gray("Все твои предметы на месте."))));
    }

    @Override
    protected void drawBar(int page, int pages, int total) {
        set(49, Items.button(fancy, Icon.BACK, Items.title("К аукциону"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new BrowseMenu(plugin, viewer));
        });
        if (total > 0) {
            set(51, Items.button(fancy, Icon.CLAIM_ALL, Items.title("Забрать всё", Text.RIND),
                    List.of(Text.gray("Сколько влезет в инвентарь."),
                            Component.empty(),
                            Text.hint("ЛКМ", "забрать"))), t -> {
                int got = 0;
                for (StoredItem s : entries()) {
                    got += plugin.service().claim(viewer, s.id());
                }
                if (got > 0) {
                    plugin.sound(viewer, Sound.ENTITY_ITEM_PICKUP, 0.8f);
                    if (!entries().isEmpty()) {
                        plugin.send(viewer, "<#FFC46B>Забрал " + Text.pieces(got) + ", остальное не влезло.");
                    }
                } else {
                    error();
                    plugin.send(viewer, "<#FFC46B>В инвентаре нет места — освободи пару ячеек.");
                }
                refresh();
            });
        }
        set(47, Items.button(fancy, Icon.INFO, Items.title("Что это за место?"),
                List.of(Text.gray("Сюда попадают лоты, которые не купили"),
                        Text.gray("за отведённое время, и снятые с продажи."),
                        Text.gray("Они лежат здесь до вайпа сезона."))));
    }
}
