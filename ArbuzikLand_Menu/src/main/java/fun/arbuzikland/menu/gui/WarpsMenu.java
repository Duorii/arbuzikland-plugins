package fun.arbuzikland.menu.gui;

import fun.arbuzikland.menu.ArbuzikMenu;
import org.bukkit.entity.Player;

/** Окно варпов: точки из раздела warps в config.yml. */
public final class WarpsMenu extends ButtonMenu {

    public WarpsMenu(ArbuzikMenu plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() {
        return Background.WARPS;
    }

    @Override
    protected String titleText() {
        return plugin.settings().titleWarps();
    }

    @Override
    protected void draw() {
        drawButtons(plugin.settings().warps(), placeholders());
        backButton();
    }
}
