package fun.arbuzikland.menu.gui;

import fun.arbuzikland.menu.ArbuzikMenu;
import fun.arbuzikland.menu.util.Settings;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Окно на 54 ячейки. Наследник рисует содержимое в {@link #draw()} через {@link #set}, клики приходят
 * в привязанные к ячейкам действия. Любой клик в окне отменяется — забрать кнопку нельзя.
 */
public abstract class Menu implements InventoryHolder {

    public static final int SIZE = 54;

    @FunctionalInterface
    public interface Click {
        void click(ClickType type);
    }

    protected final ArbuzikMenu plugin;
    protected final Player viewer;
    protected final boolean fancy;
    private final Map<Integer, Click> actions = new HashMap<>();
    private Inventory inventory;

    protected Menu(ArbuzikMenu plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.fancy = isFancy(plugin, viewer);
    }

    public static boolean isFancy(ArbuzikMenu plugin, Player p) {
        Settings.VisualMode mode = plugin.settings().visuals();
        if (mode == Settings.VisualMode.ALWAYS) {
            return true;
        }
        if (mode == Settings.VisualMode.NEVER) {
            return false;
        }
        // мод arbuzik-client слушает каналы arbuzik:* — значит, его рисунки у игрока есть
        for (String ch : p.getListeningPluginChannels()) {
            if (ch.startsWith("arbuzik:")) {
                return true;
            }
        }
        return false;
    }

    protected abstract Background background();

    protected abstract String titleText();

    protected abstract void draw();

    public void open() {
        inventory = Bukkit.createInventory(this, SIZE, background().title(fancy, titleText()));
        refresh();
        viewer.openInventory(inventory);
    }

    public void refresh() {
        if (inventory == null) {
            return;
        }
        actions.clear();
        inventory.clear();
        draw();
    }

    protected void set(int slot, ItemStack item, Click action) {
        if (slot < 0 || slot >= SIZE || item == null) {
            return;
        }
        inventory.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    void handle(int slot, ClickType type) {
        Click a = actions.get(slot);
        if (a != null) {
            a.click(type);
        }
    }

    public Player viewer() {
        return viewer;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
