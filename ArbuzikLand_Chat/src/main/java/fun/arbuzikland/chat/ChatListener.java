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

        notifyMentions(st, src, plain, e.viewers());

        final Channel channel = ch;
        e.renderer(new Renderer(channel));
    }

    private final Map<String, Long> lastMention = new ConcurrentHashMap<>();

    /** Звук и надпись над хотбаром тем, чей ник есть в сообщении и кто это сообщение увидит. */
    private void notifyMentions(Settings st, Player src, String plain, java.util.Set<Audience> viewers) {
        Settings.Mentions m = st.mentions();
        java.util.regex.Pattern pat = plugin.cache().namePattern();
        if (!m.enabled() || pat == null) return;
        java.util.Set<UUID> hit = new java.util.LinkedHashSet<>();
        java.util.regex.Matcher mt = pat.matcher(plain);
        while (mt.find()) {
            UUID t = plugin.cache().byName(mt.group(1));
            if (t != null && !t.equals(src.getUniqueId())) hit.add(t);
        }
        if (hit.isEmpty()) return;
        long now = System.currentTimeMillis();
        java.util.List<Player> targets = new java.util.ArrayList<>();
        for (Audience a : viewers) {
            if (a instanceof Player p && hit.contains(p.getUniqueId())) {
                String key = src.getUniqueId() + ">" + p.getUniqueId();
                Long last = lastMention.get(key);
                if (last != null && now - last < m.cooldown() * 1000L) continue;
                lastMention.put(key, now);
                targets.add(p);
            }
        }
        if (targets.isEmpty()) return;
        String from = src.getName();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Player p : targets) {
                if (!p.isOnline()) continue;
                if (!m.sound().isBlank()) { // слышит только упомянутый
                    p.playSound(p, m.sound(), org.bukkit.SoundCategory.MASTER, 0.8f, 1.6f);
                }
                if (!m.actionbar().isBlank()) {
                    p.sendActionBar(plugin.parse(m.actionbar(), false, Placeholder.unparsed("player", from)));
                }
            }
        });
    }

    /** Подсвечивает ники онлайн-игроков в сообщении; ник самого получателя — ярче и жирным. */
    private Component highlight(Component message, Audience viewer, Settings st) {
        Settings.Mentions m = st.mentions();
        java.util.regex.Pattern pat = plugin.cache().namePattern();
        if (!m.enabled() || pat == null) return message;
        String self = viewer instanceof Player p ? p.getName() : null;
        net.kyori.adventure.text.format.TextColor col = net.kyori.adventure.text.format.TextColor.fromHexString(m.color());
        net.kyori.adventure.text.format.TextColor selfCol = net.kyori.adventure.text.format.TextColor.fromHexString(m.selfColor());
        return message.replaceText(net.kyori.adventure.text.TextReplacementConfig.builder().match(pat)
                .replacement((match, b) -> {
                    String n = match.group(1);
                    boolean me = self != null && self.equalsIgnoreCase(n);
                    Component c = Component.text(n).color(me ? selfCol : col);
                    if (me) c = c.decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true);
                    if (!m.hover().isBlank()) {
                        UUID id = plugin.cache().byName(n);
                        Player tp = id == null ? null : plugin.getServer().getPlayer(id);
                        String real = tp != null ? tp.getName() : n;
                        c = c.hoverEvent(HoverEvent.showText(plugin.parse(m.hover(), false, Placeholder.unparsed("player", real))))
                                .clickEvent(ClickEvent.suggestCommand(st.nameClick().replace("<player>", real)));
                    }
                    return c;
                }).build());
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
            Component colored = RankBadge.coloredName(source);
            Component nameC = colored != null ? colored : Component.text(name);
            if (!st.hoverName().isBlank()) {
                nameC = nameC.hoverEvent(HoverEvent.showText(plugin.parse(st.hoverName(), false, Placeholder.unparsed("player", name))));
            }
            if (!st.nameClick().isBlank()) {
                nameC = nameC.clickEvent(ClickEvent.suggestCommand(st.nameClick().replace("<player>", name)));
            }
            // <icon> без аргумента — картинка канала; <icon:имя> — картинка по имени (его разбирает ArbuzikChat.icons)
            String fmt = (global ? st.formatGlobal() : st.formatLocal()).replace("<icon>", "<channel_icon>");
            // значок ранга (ArbuzikLand_Ranks); в старых конфигах без <rank> ставим его перед ником
            if (!fmt.contains("<rank>")) {
                fmt = fmt.replaceFirst("<channel_icon> ", "<channel_icon> <rank>");
            }
            Component line = plugin.parse(fmt, glyphs,
                    Placeholder.component("channel_icon", icon),
                    Placeholder.component("name", nameC),
                    Placeholder.component("rank", RankBadge.of(source, glyphs)),
                    Placeholder.component("message", highlight(message, viewer, st)));

            if (!global && viewer instanceof Player p && !p.getUniqueId().equals(source.getUniqueId())
                    && !plugin.cache().near(source.getUniqueId(), p.getUniqueId(), st.localRadius())) {
                line = plugin.parse(st.msg("spy-tag"), false).append(line); // админ со слежкой видит издалека
            }
            return line;
        }
    }
}
