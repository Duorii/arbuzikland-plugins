package fun.arbuzikland.exchange.gui;

import fun.arbuzikland.exchange.ArbuzikExchange;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Ввод числа через чат: меню закрывается, игрок пишет цену или количество, меню открывается снова.
 * Сообщение в общий чат не уходит. «отмена» — выйти без изменений.
 */
public final class ChatPrompt implements Listener {

    private record Pending(Consumer<String> onInput, Runnable onCancel, long until) {}

    private static final long TIMEOUT_MS = 60_000;

    private final ArbuzikExchange plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ChatPrompt(ArbuzikExchange plugin) {
        this.plugin = plugin;
    }

    public void ask(Player p, String question, Consumer<String> onInput, Runnable onCancel) {
        pending.put(p.getUniqueId(), new Pending(onInput, onCancel, System.currentTimeMillis() + TIMEOUT_MS));
        Bukkit.getScheduler().runTask(plugin, () -> {
            p.closeInventory();
            plugin.send(p, question + " <#7C6C90>(или напиши «отмена»)");
        });
    }

    public void cancel(Player p) {
        pending.remove(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Pending p = pending.remove(id);
        if (p == null) {
            return;
        }
        e.setCancelled(true);
        if (System.currentTimeMillis() > p.until()) {
            return;
        }
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (Bukkit.getPlayer(id) == null) {
                return;
            }
            if (text.equalsIgnoreCase("отмена") || text.equalsIgnoreCase("cancel")) {
                p.onCancel().run();
            } else {
                p.onInput().accept(text);
            }
        });
    }

    /** «1 500», «1500», «1.5к», «2к», «1м» → число; null, если не похоже на число. */
    public static Long parseNumber(String raw) {
        String s = raw.toLowerCase(java.util.Locale.ROOT).replace(" ", "").replace("_", "").replace(",", ".");
        long mult = 1;
        if (s.endsWith("к") || s.endsWith("k")) {
            mult = 1_000;
            s = s.substring(0, s.length() - 1);
        } else if (s.endsWith("м") || s.endsWith("m")) {
            mult = 1_000_000;
            s = s.substring(0, s.length() - 1);
        }
        try {
            double v = Double.parseDouble(s) * mult;
            if (v < 0 || v > Long.MAX_VALUE / 2 || Double.isNaN(v)) {
                return null;
            }
            return (long) Math.floor(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
