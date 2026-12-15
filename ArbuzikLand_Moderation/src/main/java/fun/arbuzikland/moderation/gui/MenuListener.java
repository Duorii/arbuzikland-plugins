package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.ArbuzikModeration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Клики в окнах модерации: всё отменяем и передаём в меню. Защита от двойных кликов. */
public final class MenuListener implements Listener {

    private static final long CLICK_COOLDOWN_MS = 120;

    private final ArbuzikModeration plugin;
    private final Map<UUID, Long> lastClick = new HashMap<>();

    public MenuListener(ArbuzikModeration plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Menu menu)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        ClickType type = e.getClick();
        if (type == ClickType.DOUBLE_CLICK || type == ClickType.UNKNOWN || type == ClickType.WINDOW_BORDER_LEFT
                || type == ClickType.WINDOW_BORDER_RIGHT || type == ClickType.CREATIVE) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastClick.get(player.getUniqueId());
        if (last != null && now - last < CLICK_COOLDOWN_MS) {
            return;
        }
        lastClick.put(player.getUniqueId(), now);

        int raw = e.getRawSlot();
        if (raw >= 0 && raw < top.getSize()) {
            menu.handle(raw, type);
        } else if (e.getClickedInventory() != null && e.getClickedInventory() != top) {
            menu.clickBottom(e.getSlot(), e.getCurrentItem(), type);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Menu menu) {
            menu.closed();
            lastClick.remove(e.getPlayer().getUniqueId());
        }
    }
}
