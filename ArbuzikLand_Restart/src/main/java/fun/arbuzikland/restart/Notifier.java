package fun.arbuzikland.restart;

import com.google.gson.JsonObject;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Как игроки узнают о перезагрузке.
 * С модом arbuzik-client — тост в правом верхнем углу (пакет {@code arbuzik:restart}, его рисует мод).
 * Без мода — запасной вариант: строка в чате, боссбар сверху, в последние секунды — титр.
 * Звук слышат все.
 */
public final class Notifier implements Listener {

    public static final String CHANNEL = "arbuzik:restart";
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final ArbuzikRestart plugin;
    private final Set<UUID> modded = new HashSet<>();
    private final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.PINK, BossBar.Overlay.NOTCHED_10);
    private final Set<UUID> barViewers = new HashSet<>();
    /** До какого момента (мс) боссбар висит после очередного предупреждения. */
    private long barUntil;

    public Notifier(ArbuzikRestart plugin) {
        this.plugin = plugin;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    public void shutdown() {
        hideBar();
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL);
    }

    public boolean hasMod(Player p) {
        return modded.contains(p.getUniqueId());
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent event) {
        if (!CHANNEL.equals(event.getChannel())) {
            return;
        }
        Player p = event.getPlayer();
        if (modded.add(p.getUniqueId())) {
            // мод появился уже во время отсчёта — показать тост, а боссбар убрать
            bar.removeViewer(p);
            barViewers.remove(p.getUniqueId());
            plugin.onModDetected(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        modded.remove(event.getPlayer().getUniqueId());
        barViewers.remove(event.getPlayer().getUniqueId());
    }

    // ================================================================= события отсчёта

    /** Очередное предупреждение (30, 20, 10, 5, 3, 2, 1 минута или ручной запуск). */
    public void warn(Collection<? extends Player> to, Countdown c, boolean sound) {
        long left = c.secondsLeft(System.currentTimeMillis());
        TagResolver tags = tags(c, left);
        boolean chatForMod = cfg().getBoolean("notify.chat-for-mod-players", false);
        for (Player p : to) {
            if (hasMod(p)) {
                sendMod(p, "pending", c, left, true);
                if (chatForMod) {
                    p.sendMessage(msg("warn", tags));
                }
            } else {
                p.sendMessage(msg("warn", tags));
            }
            if (sound) {
                play(p, "notify.sound.warn");
            }
        }
        barUntil = System.currentTimeMillis() + cfg().getLong("notify.bossbar.show-seconds", 15) * 1000L;
        updateBar(c, to);
    }

    /** Каждую секунду: обновить боссбар, а в последние секунды — титр и тиканье. */
    public void second(Collection<? extends Player> online, Countdown c) {
        long left = c.secondsLeft(System.currentTimeMillis());
        updateBar(c, online);
        int fin = cfg().getInt("notify.final-countdown-seconds", 10);
        if (left > 0 && left <= fin) {
            Title title = Title.title(
                    msg("final-title", tags(c, left)),
                    msg("final-subtitle", tags(c, left)),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200)));
            for (Player p : online) {
                if (!hasMod(p)) {
                    p.showTitle(title);
                }
                play(p, "notify.sound.tick");
            }
        }
    }

    /** Отсчёт отменили. */
    public void cancelled(Collection<? extends Player> online, Countdown c) {
        for (Player p : online) {
            if (hasMod(p)) {
                sendMod(p, "cancel", c, 0, true);
            } else {
                p.sendMessage(msg("cancelled", tags(c, 0)));
            }
            play(p, "notify.sound.cancel");
        }
        hideBar();
    }

    /** Время вышло: сейчас перезагрузимся. */
    public void now(Collection<? extends Player> online, Countdown c) {
        for (Player p : online) {
            if (hasMod(p)) {
                sendMod(p, "now", c, 0, true);
            } else {
                p.sendMessage(msg("now", tags(c, 0)));
            }
            play(p, "notify.sound.now");
        }
        hideBar();
    }

    /** Показать уведомление одному игроку (вход во время отсчёта, /рестарт тест). */
    public void preview(Player p, Countdown c) {
        long left = c.secondsLeft(System.currentTimeMillis());
        if (hasMod(p)) {
            sendMod(p, "pending", c, left, true);
        } else {
            p.sendMessage(msg("warn", tags(c, left)));
            BossBar preview = BossBar.bossBar(msg("bossbar", tags(c, left)), 1f, BossBar.Color.PINK, BossBar.Overlay.NOTCHED_10);
            p.showBossBar(preview);
            Bukkit.getScheduler().runTaskLater(plugin, () -> p.hideBossBar(preview), 20L * 8);
        }
        play(p, "notify.sound.warn");
    }

    /** Новый игрок во время отсчёта: показать, сколько осталось. */
    public void join(Player p, Countdown c) {
        // мод сообщает о себе чуть позже входа: ждём секунду, и если мода нет — пишем в чат
        // (игроку с модом тост отправит onModDetected)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !hasMod(p) && plugin.current() != null) {
                p.sendMessage(msg("warn", tags(c, c.secondsLeft(System.currentTimeMillis()))));
            }
        }, 30L);
    }

    public void sendModState(Player p, Countdown c) {
        sendMod(p, "pending", c, c.secondsLeft(System.currentTimeMillis()), true);
    }

    // ================================================================= боссбар

    private void updateBar(Countdown c, Collection<? extends Player> online) {
        long now = System.currentTimeMillis();
        long left = c.secondsLeft(now);
        long sticky = cfg().getLong("notify.bossbar.sticky-minutes", 5) * 60;
        boolean show = cfg().getBoolean("notify.bossbar.enabled", true) && left > 0 && (now < barUntil || left <= sticky);
        if (!show) {
            hideBar();
            return;
        }
        bar.name(msg("bossbar", tags(c, left)));
        bar.progress(progress(left));
        bar.color(left <= 60 ? BossBar.Color.RED : BossBar.Color.PINK);
        for (Player p : online) {
            if (!hasMod(p) && barViewers.add(p.getUniqueId())) {
                p.showBossBar(bar);
            }
        }
    }

    private float progress(long left) {
        long window = Math.max(60, plugin.window());
        return (float) Math.max(0, Math.min(1, left / (double) window));
    }

    public void hideBar() {
        for (UUID id : barViewers) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.hideBossBar(bar);
            }
        }
        barViewers.clear();
        barUntil = 0;
    }

    // ================================================================= мод

    private void sendMod(Player p, String state, Countdown c, long left, boolean notify) {
        JsonObject o = new JsonObject();
        o.addProperty("state", state);
        o.addProperty("at", c.at().toEpochMilli());
        o.addProperty("left", left);
        o.addProperty("time", c.localTime());
        o.addProperty("reason", c.reason());
        o.addProperty("notify", notify);
        p.sendPluginMessage(plugin, CHANNEL, encode(o.toString()));
    }

    /** VarInt длина + UTF-8 JSON, как у arbuzik:hud. */
    static byte[] encode(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length + 5);
        int v = body.length;
        while ((v & ~0x7F) != 0) {
            out.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.write(v);
        out.write(body, 0, body.length);
        return out.toByteArray();
    }

    // ================================================================= тексты и звуки

    private ConfigurationSection cfg() {
        return plugin.getConfig();
    }

    private TagResolver tags(Countdown c, long left) {
        return TagResolver.resolver(
                Placeholder.unparsed("left", Schedule.left(left)),
                Placeholder.unparsed("seconds", Long.toString(Math.max(0, left))),
                Placeholder.unparsed("time", c.localTime()),
                Placeholder.unparsed("reason", c.reason()));
    }

    public Component msg(String key, TagResolver tags) {
        String raw = cfg().getString("messages." + key, "<red>messages." + key);
        return MM.deserialize(raw, tags);
    }

    private void play(Player p, String path) {
        String key = cfg().getString(path + ".key", "");
        if (key == null || key.isBlank()) {
            return;
        }
        try {
            p.playSound(Sound.sound(Key.key(key), Sound.Source.MASTER,
                    (float) cfg().getDouble(path + ".volume", 0.8),
                    (float) cfg().getDouble(path + ".pitch", 1.0)));
        } catch (Exception e) {
            plugin.getLogger().warning("Неверный звук в " + path + ": " + key);
        }
    }
}
