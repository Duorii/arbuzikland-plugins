package fun.arbuzikland.pvp;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import fun.arbuzikland.pvp.core.CoreLink;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Режим боя: после удара по игроку (или от игрока) оба 30 секунд «в бою» — команды недоступны,
 * в мирную зону не войти, а выход из игры оставляет «тело». Отсчёт сверху: у игроков с модом —
 * рисованная плашка (пакет arbuzik:pvp), у остальных — полоска босса.
 */
public final class CombatManager implements Listener {
    public static final String CHANNEL = "arbuzik:pvp";

    private static final class Tag {
        long until;
        long total;
        UUID opponent;
        String opponentName;
        BossBar bar;
        long shownSecond = -1;
    }

    private final ArbuzikPvP plugin;
    private final Map<UUID, Tag> tags = new HashMap<>();

    CombatManager(ArbuzikPvP plugin) {
        this.plugin = plugin;
    }

    public boolean isTagged(Player p) {
        Tag t = tags.get(p.getUniqueId());
        return t != null && t.until > System.currentTimeMillis();
    }

    public long leftMs(Player p) {
        Tag t = tags.get(p.getUniqueId());
        return t == null ? 0 : Math.max(0, t.until - System.currentTimeMillis());
    }

    public String opponentName(Player p) {
        Tag t = tags.get(p.getUniqueId());
        return t == null ? null : t.opponentName;
    }

    /** Удар между двумя игроками — оба в бою (или бой продлевается). */
    public void hit(Player attacker, Player victim) {
        tag(attacker, victim);
        tag(victim, attacker);
    }

    private void tag(Player p, Player opponent) {
        long now = System.currentTimeMillis();
        long total = plugin.settings().combatMs();
        Tag t = tags.get(p.getUniqueId());
        boolean fresh = t == null || t.until <= now;
        if (t == null) {
            t = new Tag();
            tags.put(p.getUniqueId(), t);
        }
        t.until = now + total;
        t.total = total;
        t.opponent = opponent.getUniqueId();
        t.opponentName = opponent.getName();
        if (fresh) {
            CoreLink.combatStart(p, opponent, total);
            p.sendActionBar(Text.mm("<melon>⚔ Режим боя!</melon> <cream>Команды недоступны <lamp><s></lamp>, не выходи из игры.",
                    Placeholder.unparsed("s", Text.duration(total))));
            p.playSound(p, Sound.ITEM_ARMOR_EQUIP_CHAIN, 0.8f, 0.7f);
        }
        show(p, t, true);
    }

    /** Выйти из боя (смерть, конец отсчёта, админ). */
    public void untag(Player p, boolean notify) {
        untag(p, notify, "OTHER");
    }

    /** reason для ArbuzikLand_Core: TIMEOUT, DEATH, QUIT, OTHER. */
    void untag(Player p, boolean notify, String reason) {
        Tag t = tags.remove(p.getUniqueId());
        if (t == null) return;
        CoreLink.combatEnd(p, reason);
        if (t.bar != null) {
            p.hideBossBar(t.bar);
        }
        if (fancy(p)) {
            send(p, "{\"combat\":0}");
        }
        if (notify && p.isOnline()) {
            p.sendActionBar(Text.mm("<rind>✔ Ты вышел из режима боя</rind>"));
            p.playSound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.4f);
        }
    }

    /** Каждые 4 тика: тает отсчёт, по окончании — выход из боя. */
    void tick() {
        long now = System.currentTimeMillis();
        java.util.List<Player> ended = new java.util.ArrayList<>();
        Iterator<Map.Entry<UUID, Tag>> it = tags.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Tag> e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) {
                it.remove();
            } else if (e.getValue().until <= now) {
                ended.add(p);
            } else {
                show(p, e.getValue(), false);
            }
        }
        for (Player p : ended) {
            untag(p, true, "TIMEOUT");
        }
    }

    private void show(Player p, Tag t, boolean changed) {
        long left = Math.max(0, t.until - System.currentTimeMillis());
        if (fancy(p)) {
            if (changed) {
                send(p, "{\"combat\":" + left + ",\"total\":" + t.total + ",\"opponent\":\"" + json(t.opponentName) + "\"}");
            }
            return;
        }
        long sec = (left + 999) / 1000;
        float progress = Math.max(0f, Math.min(1f, left / (float) t.total));
        if (t.bar == null) {
            t.bar = BossBar.bossBar(Component.empty(), progress, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
            p.showBossBar(t.bar);
        }
        t.bar.progress(progress);
        if (sec != t.shownSecond) {
            t.shownSecond = sec;
            t.bar.name(Text.mm("<melon>⚔ Режим боя</melon> <muted>·</muted> <cream><s> с</cream> <muted>· команды недоступны</muted>",
                    Placeholder.unparsed("s", String.valueOf(sec))));
        }
    }

    // ================================================================= события

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!isTagged(p) || p.hasPermission("arbuzik.pvp.bypass")) return;
        String msg = e.getMessage();
        String root = msg.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = root.indexOf(':');
        if (colon >= 0) root = root.substring(colon + 1);
        if (plugin.settings().allowedCommands().contains(root)) return;
        if (root.equals("pvp") || root.equals("пвп")) {
            // посмотреть статус можно, переключить — нет (проверит сама команда)
            return;
        }
        e.setCancelled(true);
        Text.send(p, "<bad>В режиме боя команды недоступны.</bad> Осталось <lamp><t></lamp>.",
                Placeholder.unparsed("t", Text.duration(leftMs(p))));
        p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.8f, 1.1f);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        untag(e.getEntity(), false, "DEATH");
        Player killer = e.getEntity().getKiller();
        if (killer != null && !killer.equals(e.getEntity())) {
            CoreLink.kill(killer.getUniqueId(), e.getEntity().getUniqueId());
        }
    }

    /** Выход в бою — оставить тело (если сервер не выключается). Раньше, чем Tag пропадёт. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        boolean tagged = isTagged(p);
        String opponent = opponentName(p);
        Tag t = tags.remove(p.getUniqueId());
        if (t != null && t.bar != null) p.hideBossBar(t.bar);
        if (tagged) CoreLink.combatEnd(p, "QUIT");
        if (tagged && !Bukkit.isStopping() && !p.isDead() && !plugin.pvp().disabledIn(p.getWorld())) {
            plugin.bodies().leave(p, opponent);
        }
    }

    void clear() {
        for (UUID id : Map.copyOf(tags).keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) untag(p, false);
        }
        tags.clear();
    }

    // ================================================================= мод

    boolean fancy(Player p) {
        return plugin.settings().visualsAuto() && p.getListeningPluginChannels().contains(CHANNEL);
    }

    void send(Player p, String json) {
        p.sendPluginMessage(plugin, CHANNEL, encode(json));
    }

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

    private static String json(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
