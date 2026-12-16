package fun.arbuzikland.chat;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Главный класс: конфиг, кэш игроков, чат, уведомления-баннеры и приветствие. */
public final class ArbuzikChat extends JavaPlugin implements Listener {

    public static final MiniMessage MM = MiniMessage.miniMessage();
    private static final TextColor BANNER_TEXT = TextColor.color(0xF3ECFF);

    private volatile Settings settings;
    private PlayerCache cache;
    private BukkitTask announceTask;
    private int nextAnnouncement;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cache = new PlayerCache(this);
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        // метка мода arbuzik:chat приходит в minecraft:register — объявим канал, чтобы Paper его принимал
        getServer().getMessenger().registerOutgoingPluginChannel(this, PlayerCache.MOD_CHANNEL);
        getServer().getScheduler().runTaskTimer(this, cache::refreshAll, 1L, 10L);
        new Commands(this).register();
        if (getServer().getPluginManager().getPlugin("EssentialsChat") != null) {
            getLogger().warning("Найден EssentialsXChat — он тоже форматирует чат и делает свой локальный чат. "
                    + "Удали EssentialsXChat-*.jar из plugins, чтобы не было двойного формата.");
        }
    }

    @Override
    public void onDisable() {
        if (announceTask != null) announceTask.cancel();
    }

    public void loadSettings() {
        reloadConfig();
        settings = Settings.load(getConfig(), getLogger());
        if (announceTask != null) announceTask.cancel();
        announceTask = null;
        nextAnnouncement = 0;
        if (settings.announceEnabled() && !settings.announcements().isEmpty()) {
            long period = settings.intervalMinutes() * 60L * 20L;
            announceTask = getServer().getScheduler().runTaskTimer(this, this::announceNext, period, period);
        }
        cache.refreshAll();
    }

    public Settings settings() {
        return settings;
    }

    public PlayerCache cache() {
        return cache;
    }

    // ------------------------------------------------------------------ MiniMessage с картинками

    /** {@code <icon:имя>}: картинка шрифта мода или (без мода) цветной символ. */
    public static TagResolver icons(boolean glyphs) {
        return TagResolver.resolver("icon", (args, ctx) -> {
            String name = args.hasNext() ? args.pop().value().toLowerCase(Locale.ROOT) : "";
            if (glyphs) return Tag.selfClosingInserting(Glyphs.icon(name));
            String fb = switch (name) {
                case "globe" -> "<#7dff9a>◎</#7dff9a>";
                case "pin" -> "<#ff7cc0>⚑</#ff7cc0>";
                case "diamond" -> "<#5ae1eb>◆</#5ae1eb>";
                case "gift" -> "<#ffbe32>✦</#ffbe32>";
                case "pickaxe" -> "<#5ae1eb>⛏</#5ae1eb>";
                case "melon" -> "<#ff5a6e>●</#ff5a6e>";
                case "join" -> "<#5fd08a><bold>+</bold></#5fd08a>";
                case "quit" -> "<#ff6b6b><bold>-</bold></#ff6b6b>";
                default -> "";
            };
            return Tag.selfClosingInserting(MM.deserialize(fb));
        });
    }

    public Component parse(String raw, boolean glyphs, TagResolver... extra) {
        return MM.deserialize(raw, TagResolver.resolver(TagResolver.resolver(extra), icons(glyphs)));
    }

    /** Служебное сообщение из раздела messages. */
    public void message(Audience to, String key, TagResolver... extra) {
        to.sendMessage(parse(settings.msg(key), false, extra));
    }

    // ------------------------------------------------------------------ баннеры

    /** Баннер для конкретного получателя (у кого мод — картинка, у кого нет — текст). */
    public Component banner(String style, List<String> rawLines, Audience viewer) {
        boolean glyphs = viewer instanceof Player p && cache.glyphs(p.getUniqueId());
        TagResolver ph = TagResolver.resolver(
                Placeholder.unparsed("player", viewer instanceof Player p ? p.getName() : "Арбузик"),
                Placeholder.unparsed("online", String.valueOf(Bukkit.getOnlinePlayers().size())));
        List<Component> lines = new ArrayList<>();
        for (String raw : rawLines) {
            Component c = parse(raw, glyphs, ph);
            if (glyphs) lines.addAll(Glyphs.wrap(c, Glyphs.TEXT_WIDTH, Glyphs.MAX_LINES));
            else lines.add(c);
        }
        if (glyphs) {
            if (lines.size() > Glyphs.MAX_LINES) lines = lines.subList(0, Glyphs.MAX_LINES);
            if (Glyphs.WELCOME.equals(style)) return Glyphs.welcome(lines, BANNER_TEXT);
            return Glyphs.banner(style, lines, BANNER_TEXT);
        }
        return Glyphs.bannerFallback(style, lines, BANNER_TEXT);
    }

    /** Показать баннер игрокам (и коротко — в консоль). Возвращает число игроков. */
    public int broadcast(String style, List<String> lines, Collection<? extends Player> to) {
        Sound sound = null;
        String s = settings.sound();
        if (s != null && !s.isBlank()) {
            try {
                sound = Sound.sound(Key.key(s), Sound.Source.MASTER, 0.6f, 1.2f);
            } catch (Exception e) {
                getLogger().warning("Неверный звук уведомлений: " + s);
            }
        }
        for (Player p : to) {
            p.sendMessage(banner(style, lines, p));
            if (sound != null) p.playSound(sound, Sound.Emitter.self());
        }
        getComponentLogger().info(Component.text("[Уведомление] ").append(
                Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Component.text(" / ")),
                        lines.stream().map(l -> parse(l, false, Placeholder.unparsed("player", "*"),
                                Placeholder.unparsed("online", "?"))).toList())));
        return to.size();
    }

    private void announceNext() {
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.isEmpty() || online.size() < settings.minPlayers()) return;
        List<Settings.Announcement> all = new ArrayList<>(settings.announcements().values());
        if (all.isEmpty()) return;
        Settings.Announcement a;
        if (settings.randomOrder()) {
            a = all.get(ThreadLocalRandom.current().nextInt(all.size()));
        } else {
            a = all.get(nextAnnouncement % all.size());
            nextAnnouncement++;
        }
        broadcast(a.style(), a.lines(), online);
    }

    // ------------------------------------------------------------------ вход / выход

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        cache.refresh(p);
        Settings st = settings;
        boolean first = !p.hasPlayedBefore();
        if (st.joinQuit().enabled() && e.joinMessage() != null) { // null — кто-то уже спрятал вход (например, ваниш)
            e.joinMessage(null);
            announceJoinQuit(p, first ? st.joinQuit().firstJoin() : st.joinQuit().join(), true);
        }
        if (!st.welcomeEnabled()) return;
        List<String> lines = first && !st.firstJoinLines().isEmpty() ? st.firstJoinLines() : st.welcomeLines();
        if (lines.isEmpty()) return;
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) return;
            cache.refresh(p); // к этому моменту мод уже прислал свои каналы
            p.sendMessage(banner(st.welcomeStyle(), lines, p));
        }, st.welcomeDelay());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent e) {
        Settings st = settings;
        if (st.joinQuit().enabled() && e.quitMessage() != null) {
            e.quitMessage(null);
            announceJoinQuit(e.getPlayer(), st.joinQuit().quit(), false);
        }
        cache.remove(e.getPlayer().getUniqueId());
    }

    /**
     * «+ ник» / «− ник» всем в чат: у кого мод — нарисованный значок, у остальных цветной символ.
     * Самому вошедшему строку не шлём — ему приходит плашка приветствия.
     */
    private void announceJoinQuit(Player who, String format, boolean join) {
        if (format == null || format.isBlank()) return;
        // <icon> без аргумента — значок входа/выхода; <icon:имя> по-прежнему разбирает icons()
        format = format.replace("<icon>", "<jq_icon>");
        Settings.JoinQuit jq = settings.joinQuit();
        Component colored = RankBadge.coloredName(who);
        Component name = colored != null ? colored : Component.text(who.getName(), TextColor.color(0xFFF1E2));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(who) || !viewer.canSee(who)) continue;
            boolean glyphs = cache.glyphs(viewer.getUniqueId());
            Component icon = glyphs ? Glyphs.icon(join ? "join" : "quit") : parse(join ? jq.fallbackJoin() : jq.fallbackQuit(), false);
            viewer.sendMessage(parse(format, glyphs,
                    Placeholder.component("jq_icon", icon),
                    Placeholder.component("rank", RankBadge.of(who, glyphs)),
                    Placeholder.component("name", name)));
        }
        getComponentLogger().info(parse(format, false,
                Placeholder.component("jq_icon", parse(join ? jq.fallbackJoin() : jq.fallbackQuit(), false)),
                Placeholder.component("rank", Component.empty()),
                Placeholder.component("name", Component.text(who.getName()))));
    }
}
