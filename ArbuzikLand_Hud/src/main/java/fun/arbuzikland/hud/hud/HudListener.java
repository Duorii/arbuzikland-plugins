package fun.arbuzikland.hud.hud;

import fun.arbuzikland.hud.ArbuzikHud;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Вход и выход: грузим статистику и друзей, выдаём игроку его HUD. */
public final class HudListener implements Listener {

    private final ArbuzikHud plugin;

    public HudListener(ArbuzikHud plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.stats().load(event.getPlayer());
        plugin.friends().load(event.getPlayer());
        plugin.hud().add(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.hud().remove(event.getPlayer());
        plugin.stats().unload(event.getPlayer().getUniqueId());
        plugin.friends().unload(event.getPlayer().getUniqueId());
    }
}
