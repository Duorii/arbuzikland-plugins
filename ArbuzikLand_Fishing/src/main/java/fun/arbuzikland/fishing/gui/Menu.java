package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.util.Settings;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Окно рыбалки на 54 ячейки (6 рядов). Наследник рисует содержимое в {@link #draw()} через {@link #set},
 * а клики приходят в привязанные к ячейкам действия. Любой клик в окне отменяется — забрать
 * предмет-кнопку или подложить свой нельзя.
 */
public abstract class Menu implements InventoryHolder {

    public static final int SIZE = 54;

    @FunctionalInterface
    public interface Action {
        void click(ClickType type);
    }

    protected final ArbuzikFishing plugin;
    protected final Player viewer;
    protected final boolean fancy;
    private final Map<Integer, Action> actions = new HashMap<>();
    private Inventory inventory;

    protected Menu(ArbuzikFishing plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.fancy = isFancy(plugin, viewer);
    }

    public static boolean isFancy(ArbuzikFishing plugin, Player p) {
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

    /** Клик по своему инвентарю внизу (снасть на удочку, рыба на продажу). */
    public void clickBottom(int slot, ItemStack item, ClickType type) {}

    public void closed() {}

    public void open() {
        inventory = Bukkit.createInventory(this, SIZE, background().title(fancy, titleText()));
        refresh();
        viewer.openInventory(inventory);
    }

    /** Перерисовать на месте, не переоткрывая окно (курсор не прыгает). */
    public void refresh() {
        if (inventory == null) {
            return;
        }
        actions.clear();
        inventory.clear();
        draw();
    }

    protected void set(int slot, ItemStack item, Action action) {
        if (slot < 0 || slot >= SIZE) {
            return;
        }
        inventory.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    /** Открыть другое меню со следующего тика (так безопаснее внутри события клика). */
    protected void go(Menu next) {
        Bukkit.getScheduler().runTask(plugin, next::open);
    }

    protected void close() {
        Bukkit.getScheduler().runTask(plugin, () -> viewer.closeInventory());
    }

    protected void click() {
        plugin.sound(viewer, Sound.UI_BUTTON_CLICK, 1.2f);
    }

    protected void error() {
        plugin.sound(viewer, Sound.ENTITY_VILLAGER_NO, 1.1f);
    }

    void handle(int slot, ClickType type) {
        if (!alive()) {
            close();
            return;
        }
        Action a = actions.get(slot);
        if (a != null) {
            a.click(type);
        }
    }

    /** Меню ещё имеет смысл (например, удочка всё ещё в руке). */
    protected boolean alive() {
        return true;
    }

    public Player viewer() {
        return viewer;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
