package fun.arbuzikland.menu.gui;

import fun.arbuzikland.menu.ArbuzikMenu;
import fun.arbuzikland.menu.util.Settings.Button;
import fun.arbuzikland.menu.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Главное окно /menu: карточка игрока сверху, кнопки разделов, «Закрыть» внизу. */
public final class MainMenu extends ButtonMenu {

    public MainMenu(ArbuzikMenu plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() {
        return Background.MAIN;
    }

    @Override
    protected String titleText() {
        return plugin.settings().titleMain();
    }

    @Override
    protected void draw() {
        TagResolver tags = placeholders();
        Button pr = plugin.settings().profile();
        if (pr != null) {
            List<Component> lore = new ArrayList<>();
            for (String line : pr.lore()) {
                lore.add(Text.mm(line, tags));
            }
            if (pr.left() != null) {
                lore.add(Component.empty());
                lore.add(Text.hint("ЛКМ", pr.hint().isBlank() ? "открыть" : pr.hint()));
            }
            set(pr.slot(), Items.head(fancy, viewer, Text.mm(pr.name(), tags), lore),
                    pr.left() == null ? null : t -> plugin.run(viewer, pr.left()));
        }
        drawButtons(plugin.settings().buttons(), tags);
        set(49, Items.button(fancy, "close", Material.BARRIER, Text.line("Закрыть", Text.BAD),
                        List.of(Text.line("Меню всегда рядом: /menu", Text.MUTED))),
                t -> viewer.closeInventory());
    }
}
