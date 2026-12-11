package fun.arbuzikland.chat;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Глобальный и локальный чат. Сообщение без префикса идёт в канал по умолчанию (config: chat.default),
 * с префиксом «!» — в глобальный. Каждый получатель видит свою версию строки: с картинками мода или текстом.
 */
public final class ChatListener implements Listener {

    public enum Channel { GLOBAL, LOCAL }

    private final ArbuzikChat plugin;
    /** Канал, выбранный командой /g или /l для следующего сообщения игрока. */
    private final Map<UUID, Channel> forced = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastGlobal = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastLonely = new ConcurrentHashMap<>();

    public ChatListener(ArbuzikChat plugin) {
        this.plugin = plugin;
        INSTANCE = this;
    }

    static ChatListener INSTANCE;

    /** Отправить сообщение в указанный канал от имени игрока (команды /g и /l). */
    public void chatAs(Player p, Channel ch, String text) {
        forced.put(p.getUniqueId(), ch);
        p.chat(text);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        Settings st = plugin.settings();
        Player src = e.getPlayer();
        UUID id = src.getUniqueId();
        String plain = PlainTextComponentSerializer.plainText().serialize(e.message());

        Channel ch = forced.remove(id);
        if (ch == null) {
            String pref = st.globalPrefix();
            if (!pref.isEmpty() && plain.startsWith(pref)) {
                ch = Channel.GLOBAL;
                plain = plain.substring(pref.length()).strip();
                e.message(Component.text(plain));
            } else {
                ch = st.defaultGlobal() ? Channel.GLOBAL : Channel.LOCAL;
            }
        }
        if (plain.isBlank()) {
            e.setCancelled(true);
            plugin.message(src, "empty");
            return;
        }

        long now = System.currentTimeMillis();
        if (ch == Channel.GLOBAL && st.globalCooldown() > 0 && !src.hasPermission("arbuzik.chat.bypass")) {
            Long last = lastGlobal.get(id);
            long wait = last == null ? 0 : last + st.globalCooldown() * 1000L - now;
            if (wait > 0) {
                e.setCancelled(true);
                plugin.message(src, "cooldown", Placeholder.unparsed("seconds", String.valueOf((wait + 999) / 1000)));
                return;
            }
            lastGlobal.put(id, now);
        }

        PlayerCache cache = plugin.cache();
        if (ch == Channel.LOCAL) {
            double r = st.localRadius();
            final boolean[] heard = {false};
            e.viewers().removeIf(a -> {
                if (!(a instanceof Player p) || p.getUniqueId().equals(id)) return false;
                if (cache.near(id, p.getUniqueId(), r)) {
                    heard[0] = true;
                    return false;
                }
                PlayerCache.Snap s = cache.get(p.getUniqueId());
                return s == null || !s.spy();
            });
            if (!heard[0]) {
                Long last = lastLonely.get(id);
                if (last == null || now - last > 60_000L) {
                    lastLonely.put(id, now);
                    plugin.getServer().getScheduler().runTaskLater(plugin, () -> plugin.message(src, "nobody-heard"), 2L);
                }
            }
        }

        final Channel channel = ch;
        e.renderer(new Renderer(channel));
    }

    /** Строка чата для конкретного получателя. */
    private final class Renderer implements ChatRenderer {
        private final Channel channel;

        Renderer(Channel channel) {
            this.channel = channel;
        }

        @Override
        public Component render(Player source, Component displayName,
                                         Component message, Audience viewer) {
            Settings st = plugin.settings();
            boolean glyphs = viewer instanceof Player p && plugin.cache().glyphs(p.getUniqueId());
            boolean global = channel == Channel.GLOBAL;

            Component icon = glyphs ? Glyphs.icon(global ? "globe" : "pin")
                    : plugin.parse(global ? st.fallbackGlobal() : st.fallbackLocal(), false);
            String hover = global ? st.hoverGlobal() : st.hoverLocal();
            if (!hover.isBlank()) {
                icon = icon.hoverEvent(HoverEvent.showText(plugin.parse(hover, false,
                        Placeholder.unparsed("radius", String.valueOf((int) st.localRadius())))));
            }
            String name = source.getName();
            Component nameC = Component.text(name);
            if (!st.hoverName().isBlank()) {
                nameC = nameC.hoverEvent(HoverEvent.showText(plugin.parse(st.hoverName(), false, Placeholder.unparsed("player", name))));
            }
            if (!st.nameClick().isBlank()) {
                nameC = nameC.clickEvent(ClickEvent.suggestCommand(st.nameClick().replace("<player>", name)));
            }
            // <icon> без аргумента — картинка канала; <icon:имя> — картинка по имени (его разбирает ArbuzikChat.icons)
            String fmt = (global ? st.formatGlobal() : st.formatLocal()).replace("<icon>", "<channel_icon>");
            Component line = plugin.parse(fmt, glyphs,
                    Placeholder.component("channel_icon", icon),
                    Placeholder.component("name", nameC),
                    Placeholder.component("message", message));

            if (!global && viewer instanceof Player p && !p.getUniqueId().equals(source.getUniqueId())
                    && !plugin.cache().near(source.getUniqueId(), p.getUniqueId(), st.localRadius())) {
                line = plugin.parse(st.msg("spy-tag"), false).append(line); // админ со слежкой видит издалека
            }
            return line;
        }
    }
}
