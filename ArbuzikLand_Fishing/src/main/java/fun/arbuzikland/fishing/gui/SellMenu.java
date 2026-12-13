package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.fish.FishItems;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.skill.Skill;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Скупщик: показывает всю рыбу из инвентаря с ценами. Клик — продать одну, кнопка — весь улов. */
public final class SellMenu extends Menu {

    public SellMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.GRID; }

    @Override
    protected String titleText() { return "Скупщик"; }

    @Override
    protected void draw() {
        ItemStack[] inv = viewer.getInventory().getStorageContents();
        int shown = 0;
        long total = 0;
        int count = 0;
        for (int i = 0; i < inv.length; i++) {
            CaughtFish f = FishItems.read(inv[i], plugin.catalog());
            if (f == null) {
                continue;
            }
            long unit = plugin.service().unitPrice(viewer, f);
            int amount = inv[i].getAmount();
            total += unit * amount;
            count += amount;
            if (shown >= 45) {
                continue;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Text.line(f.type().rarity().stars() + " " + f.type().rarity().title(), f.type().rarity().color()));
            lore.add(Text.kv("Длина", Fmt.cm(f.length()), Text.CREAM));
            lore.add(Text.kv("Вес", Fmt.kg(f.weight()), Text.CREAM));
            if (f.trophy()) {
                lore.add(Text.line("✦ Трофей", Text.LAMP));
            }
            lore.add(Component.empty());
            lore.add(Text.kv("Скупщик даст", Text.coins(unit * amount), Text.COIN));
            lore.add(Text.hint("ЛКМ", "продать"));
            final int slot = i;
            set(shown++, Items.decorate(inv[i], null, lore), t -> sell(new int[]{slot}));
        }
        if (shown == 0) {
            set(22, Items.button(fancy, Icon.UNKNOWN, Items.title("Улова пока нет", Text.MUTED), List.of(
                    Text.line("Поймай рыбу — и приходи.", Text.MUTED),
                    Text.line("Скупщик любит тяжёлых и редких.", Text.MUTED))));
        }
        double trader = plugin.profile(viewer).bonus(Skill.TRADER);
        final long sum = total;
        final int n = count;
        set(45, Items.button(fancy, Icon.BACK, Items.title("Назад"), List.of()), t -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
        List<Component> allLore = new ArrayList<>();
        allLore.add(Text.kv("Рыбы", n + " шт.", Text.CREAM));
        allLore.add(Text.kv("Всего", Text.coins(sum), Text.COIN));
        if (trader > 0) {
            allLore.add(Text.kv("Навык «Торговец»", Fmt.pct(trader), Text.RIND));
        }
        allLore.add(Component.empty());
        allLore.add(n > 0 ? Text.hint("ЛКМ", "продать весь улов") : Text.line("Продавать нечего", Text.DIM));
        set(49, Items.button(fancy, Icon.SELL_ALL, Items.title("Продать всё", Text.COIN), allLore), t -> {
            if (n > 0) {
                sell(null);
            } else {
                error();
            }
        });
        set(52, Items.button(fancy, Icon.WALLET, Items.title("Кошелёк", Text.COIN), List.of(
                Text.kv("Монет", Text.num(Math.round(plugin.economy().balance(viewer))), Text.COIN))));
        set(53, Items.button(fancy, Icon.SHOP, Items.title("Лавка рыбака"), List.of(Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new ShopMenu(plugin, viewer));
        });
    }

    private void sell(int[] slots) {
        FishingService.Sale s = plugin.service().sell(viewer, slots);
        if (s.fish() == 0) {
            error();
            refresh();
            return;
        }
        plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.4f);
        viewer.sendActionBar(Component.text()
                .append(Component.text("Продано: " + s.fish() + " " + Text.plural(s.fish(), "рыба", "рыбы", "рыб") + " за ", Text.CREAM))
                .append(Component.text(Text.coins(s.coins()), Text.COIN))
                .build());
        refresh();
    }

    @Override
    public void clickBottom(int slot, ItemStack item, ClickType type) {
        if (FishItems.isFish(item)) {
            sell(new int[]{slot});
        }
    }
}
