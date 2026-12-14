package fun.arbuzikland.ranks.gui;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.util.Settings;
import fun.arbuzikland.ranks.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Выбор цвета ника.
 * <pre>
 *  ряд 0:  .  .  .  .  [как будет выглядеть]  .  .  .  .
 *  ряд 2:  .  .  [цв] [цв] [цв] [цв] [цв]  .  .
 *  ряд 3:  .  .  [цв] [цв] [цв] [цв] [цв]  .  .
 *  ряд 4:  .  .  .  .  [обычный]  .  .  .  .
 *  ряд 5:  [назад] .  .  .  .  .  .  .  .
 * </pre>
 */
public final class ColorMenu extends Menu {

    static final int[] SLOTS = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};
    /** Цвета, для которых в моде нарисованы образцы (ranks/swatch_<id>); остальные — обычный образец. */
    private static final Set<String> DRAWN = Set.of("melon", "rind", "lamp", "sky", "plum", "cream", "sunset", "mint");

    public ColorMenu(ArbuzikRanks plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() {
        return Background.COLORS;
    }

    @Override
    protected String titleText() {
        return "Цвет ника";
    }

    @Override
    protected void draw() {
        Settings st = plugin.settings();
        String current = plugin.service().nameColor(viewer.getUniqueId());
        boolean allowed = viewer.hasPermission("arbuzik.ranks.namecolor");

        Settings.NameColor cur = current == null ? null : st.nameColors().get(current);
        Component preview = cur == null
                ? Text.line(viewer.getName(), Text.CREAM)
                : Text.line(Text.mm(cur.open() + viewer.getName() + cur.close()));
        set(4, Items.button(fancy, Icon.MY_RANK, preview,
                List.of(Text.gray("Так твой ник видят в чате и TAB."),
                        Text.kv("Цвет", cur == null ? "обычный" : cur.name(), Text.CREAM))));

        List<Settings.NameColor> colors = new ArrayList<>(st.nameColors().values());
        for (int i = 0; i < colors.size() && i < SLOTS.length; i++) {
            Settings.NameColor c = colors.get(i);
            boolean on = c.id().equals(current);
            List<Component> lore = new ArrayList<>();
            lore.add(Text.line(Text.mm(c.open() + viewer.getName() + c.close())));
            lore.add(Component.empty());
            lore.add(on ? Text.line("▸ Выбран сейчас", Text.RIND) : Text.hint("ЛКМ", "выбрать"));
            ItemStack it = Items.button(fancy, Icon.SWATCH, DRAWN.contains(c.id()) ? c.id() : "cream",
                    Text.line(Text.mm(c.open() + c.name() + c.close())), lore);
            set(SLOTS[i], on ? Items.glow(it) : it, t -> {
                if (!allowed) {
                    error();
                    plugin.send(viewer, "<#FFC46B>Цвет ника доступен с ранга Воин.");
                    return;
                }
                plugin.service().setNameColor(viewer, c.id());
                plugin.sound(viewer, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f);
                refresh();
            });
        }

        set(40, Items.button(fancy, Icon.RESET, Items.title("Обычный цвет"),
                List.of(Text.gray("Вернуть ник как у всех."), Component.empty(), Text.hint("ЛКМ", "сбросить"))), t -> {
            plugin.service().setNameColor(viewer, null);
            click();
            refresh();
        });

        set(45, Items.button(fancy, Icon.BACK, Items.title("К привилегиям"), List.of(Text.hint("ЛКМ", "вернуться"))), t -> {
            click();
            go(new RanksMenu(plugin, viewer));
        });
    }
}
