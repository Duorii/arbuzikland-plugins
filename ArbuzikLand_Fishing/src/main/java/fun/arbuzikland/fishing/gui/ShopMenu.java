package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import fun.arbuzikland.fishing.rod.Slot;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Лавка рыбака: снасти за монеты. Ряд — тип снасти. Приманка продаётся пачками по 16. */
public final class ShopMenu extends Menu {

    public static final int BAIT_PACK = 16;

    public ShopMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.GRID; }

    @Override
    protected String titleText() { return "Лавка рыбака"; }

    @Override
    protected void draw() {
        int[] next = {0, 9, 18, 27};
        for (Gear g : Gear.values()) {
            int row = g.slot().ordinal();
            int slot = next[row]++;
            if (row == 3 && slot > 35) {
                break;
            }
            long price = plugin.settings().shop().getOrDefault(g, 0L);
            int amount = g.slot() == Slot.BAIT ? BAIT_PACK : 1;
            List<Component> lore = new ArrayList<>(GearItems.gearLore(g, false));
            lore.add(Component.empty());
            if (price <= 0) {
                lore.add(Text.line("Не продаётся: ищи в сундуках данжей", GearItems.ENCHANT));
                set(slot, Items.decorate(GearItems.gear(g, amount, plugin.models()), Items.title(g.title(), Text.MUTED), lore));
                continue;
            }
            lore.add(Text.kv(amount > 1 ? "Цена за " + amount + " шт." : "Цена", Text.coins(price), Text.COIN));
            lore.add(Text.hint("ЛКМ", "купить"));
            if (amount > 1) {
                lore.add(Text.hint("Shift + ЛКМ", "купить 4 пачки"));
            }
            set(slot, Items.decorate(GearItems.gear(g, amount, plugin.models()), Items.title(g.title()), lore),
                    t -> buy(g, price, amount, t.isShiftClick() && amount > 1 ? 4 : 1));
        }

        set(45, Items.button(fancy, Icon.BACK, Items.title("Назад"), List.of()), t -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
        set(49, Items.button(fancy, Icon.WALLET, Items.title("Кошелёк", Text.COIN), List.of(
                Text.kv("Монет", Text.num(Math.round(plugin.economy().balance(viewer))), Text.COIN))));
        set(53, Items.button(fancy, Icon.SELL, Items.title("Скупщик"), List.of(Text.hint("ЛКМ", "продать улов"))), t -> {
            click();
            go(new SellMenu(plugin, viewer));
        });
    }

    private void buy(Gear g, long price, int amount, int packs) {
        long total = price * packs;
        if (!plugin.economy().ready()) {
            error();
            viewer.sendActionBar(Text.line("Лавка закрыта: экономика сервера не отвечает", Text.BAD));
            return;
        }
        if (!plugin.economy().has(viewer, total)) {
            error();
            viewer.sendActionBar(Text.line("Не хватает монет: нужно " + Text.coins(total), Text.BAD));
            return;
        }
        if (!plugin.economy().withdraw(viewer, total)) {
            error();
            return;
        }
        FishingService.give(viewer, GearItems.gear(g, amount * packs, plugin.models()));
        plugin.sound(viewer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f);
        viewer.sendActionBar(Text.line("Куплено: " + g.title() + (amount * packs > 1 ? " ×" + amount * packs : "")
                + " за " + Text.coins(total), Text.RIND));
        refresh();
    }

    @Override
    public void clickBottom(int slot, org.bukkit.inventory.ItemStack item, ClickType type) {
        // в лавке свой инвентарь не трогаем
    }
}
