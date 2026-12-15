package fun.arbuzikland.moderation.service;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Слежка /spec: модератор становится невидимым (ваниш) и переходит в режим наблюдателя рядом с целью.
 * Откуда он пришёл, в каком режиме игры и летал ли — записано в PDC самого модератора, поэтому
 * даже после вылета или рестарта при следующем входе его вернут на место.
 */
public final class SpecService {

    /** Кто за кем следит. */
    public record Session(UUID target, String targetName) {}

    private final ArbuzikModeration plugin;
    private final NamespacedKey returnKey;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public SpecService(ArbuzikModeration plugin) {
        this.plugin = plugin;
        this.returnKey = new NamespacedKey(plugin, "spec_return");
    }

    public boolean watching(UUID mod) {
        return sessions.containsKey(mod);
    }

    public Session session(UUID mod) {
        return sessions.get(mod);
    }

    /** Ваниш: модератора не видят все, у кого нет arbuzik.mod.vanish.see. */
    public boolean vanished(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    // ---------------------------------------------------------------- начать / сменить цель

    /** @return текст ошибки или null. */
    public String start(Player mod, Player target) {
        if (mod.equals(target)) {
            return "За собой следить не нужно 🙂";
        }
        if (plugin.checks().frozen(mod.getUniqueId())) {
            return "Ты сам на проверке.";
        }
        boolean switching = sessions.containsKey(mod.getUniqueId());
        if (!switching) {
            saveReturn(mod);
            vanish(mod, true);
        }
        sessions.put(mod.getUniqueId(), new Session(target.getUniqueId(), target.getName()));
        mod.setGameMode(GameMode.SPECTATOR);
        mod.teleport(behind(target));
        plugin.send(mod, "<#B8A6CC>Следишь за <#FFF1E2>" + Text.escape(target.getName()) + "</#FFF1E2> — тебя никто не видит. "
                + "ЛКМ по игроку — смотреть его глазами, Shift — выйти из его глаз.");
        mod.sendMessage(Component.text("   ")
                .append(Component.text("[Вернуться на место]", Text.RIND)
                        .clickEvent(ClickEvent.runCommand("/spec"))
                        .hoverEvent(HoverEvent.showText(Component.text("/spec — назад, в свой режим игры", Text.MUTED))))
                .append(Component.space())
                .append(Component.text("[К игроку]", Text.LAMP)
                        .clickEvent(ClickEvent.runCommand("/spec " + target.getName()))
                        .hoverEvent(HoverEvent.showText(Component.text("Телепорт к нему ещё раз", Text.MUTED)))));
        plugin.staffBroadcast("<#7C6C90>" + Text.escape(mod.getName()) + " следит за " + Text.escape(target.getName()), mod);
        return null;
    }

    /** Закончить слежку и вернуть модератора как было. */
    public void stop(Player mod) {
        sessions.remove(mod.getUniqueId());
        if (mod.getSpectatorTarget() != null) {
            mod.setSpectatorTarget(null);
        }
        restore(mod);
        vanish(mod, false);
        plugin.send(mod, "<#5FD08A>Слежка закончена — ты снова на своём месте.");
    }

    // ---------------------------------------------------------------- раз в полсекунды

    public void tick() {
        for (Map.Entry<UUID, Session> e : sessions.entrySet()) {
            Player mod = Bukkit.getPlayer(e.getKey());
            if (mod == null) {
                continue;
            }
            Player target = Bukkit.getPlayer(e.getValue().target());
            if (target == null) {
                mod.sendActionBar(Component.text("👁 " + e.getValue().targetName() + " вышел с сервера · /spec — вернуться", Text.MUTED));
                continue;
            }
            if (mod.getGameMode() != GameMode.SPECTATOR) {
                mod.setGameMode(GameMode.SPECTATOR);
            }
            boolean sameWorld = mod.getWorld().equals(target.getWorld());
            double dist = sameWorld ? mod.getLocation().distance(target.getLocation()) : Double.MAX_VALUE;
            if (mod.getSpectatorTarget() == null && dist > plugin.settings().followDistance()) {
                mod.teleport(behind(target));
                dist = 3;
            }
            double hp = target.getHealth();
            var max = target.getAttribute(Attribute.MAX_HEALTH);
            String health = String.format(Locale.ROOT, "%.0f/%.0f", hp, max == null ? 20.0 : max.getValue());
            mod.sendActionBar(Component.text("👁 ", Text.MELON)
                    .append(Component.text(target.getName(), Text.CREAM))
                    .append(Component.text(" · " + (mod.getSpectatorTarget() != null ? "его глазами" : Math.round(dist) + " м"), Text.MUTED))
                    .append(Component.text(" · ❤ " + health, Text.BAD))
                    .append(Component.text(" · " + gm(target.getGameMode()), Text.MUTED))
                    .append(Component.text(" · /spec — вернуться", Text.DIM)));
        }
    }

    // ---------------------------------------------------------------- вход и выход

    /** Модератор вышел, следя за кем-то: данные возврата остаются в PDC и применятся при входе. */
    public void onQuit(Player p) {
        if (sessions.remove(p.getUniqueId()) != null) {
            p.removeMetadata("vanished", plugin);
        }
    }

    public void onJoin(Player p) {
        // спрятать от новичка всех, кто сейчас в ванише
        if (!p.hasPermission("arbuzik.mod.vanish.see")) {
            for (UUID id : sessions.keySet()) {
                Player mod = Bukkit.getPlayer(id);
                if (mod != null) {
                    p.hidePlayer(plugin, mod);
                }
            }
        }
        // вылетел во время слежки — вернуть на место
        if (!sessions.containsKey(p.getUniqueId()) && p.getPersistentDataContainer().has(returnKey, PersistentDataType.STRING)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline() && !sessions.containsKey(p.getUniqueId())) {
                    restore(p);
                    plugin.send(p, "<#B8A6CC>Ты вышел во время слежки — вернули тебя на место и в твой режим игры.");
                }
            }, 10L);
        }
    }

    /** При выключении плагина вернуть всех следящих. */
    public void stopAll() {
        for (UUID id : sessions.keySet()) {
            Player mod = Bukkit.getPlayer(id);
            if (mod != null) {
                sessions.remove(id);
                restore(mod);
                vanish(mod, false);
            }
        }
        sessions.clear();
    }

    // ---------------------------------------------------------------- внутреннее

    private void vanish(Player mod, boolean on) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(mod)) {
                continue;
            }
            if (on && !other.hasPermission("arbuzik.mod.vanish.see")) {
                other.hidePlayer(plugin, mod);
            } else if (!on) {
                other.showPlayer(plugin, mod);
            }
        }
        if (on) {
            // общепринятый флаг ваниша (его понимают EssentialsX, TAB-плагины и т. п.)
            mod.setMetadata("vanished", new FixedMetadataValue(plugin, true));
        } else {
            mod.removeMetadata("vanished", plugin);
        }
    }

    private void saveReturn(Player p) {
        Location l = p.getLocation();
        String data = String.join(";", l.getWorld().getName(),
                Double.toString(l.getX()), Double.toString(l.getY()), Double.toString(l.getZ()),
                Float.toString(l.getYaw()), Float.toString(l.getPitch()),
                p.getGameMode().name(), Boolean.toString(p.getAllowFlight()), Boolean.toString(p.isFlying()));
        p.getPersistentDataContainer().set(returnKey, PersistentDataType.STRING, data);
    }

    private void restore(Player p) {
        String data = p.getPersistentDataContainer().get(returnKey, PersistentDataType.STRING);
        p.getPersistentDataContainer().remove(returnKey);
        if (data == null) {
            if (p.getGameMode() == GameMode.SPECTATOR) {
                p.setGameMode(GameMode.SURVIVAL);
            }
            return;
        }
        String[] a = data.split(";");
        try {
            World w = Bukkit.getWorld(a[0]);
            GameMode gm = GameMode.valueOf(a[6]);
            p.setGameMode(gm);
            if (w != null) {
                p.teleport(new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]),
                        Float.parseFloat(a[4]), Float.parseFloat(a[5])));
            } else {
                p.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation());
            }
            boolean allow = Boolean.parseBoolean(a[7]);
            p.setAllowFlight(allow || gm == GameMode.CREATIVE);
            p.setFlying(allow && Boolean.parseBoolean(a[8]));
            p.setFallDistance(0);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Не смог вернуть " + p.getName() + " после слежки: " + data);
            p.setGameMode(GameMode.SURVIVAL);
        }
    }

    /** Точка в паре блоков за спиной цели, смотрящая на неё. */
    private static Location behind(Player target) {
        Location l = target.getEyeLocation();
        org.bukkit.util.Vector dir = l.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) {
            dir = new org.bukkit.util.Vector(0, 0, 1);
        }
        Location back = l.clone().subtract(dir.normalize().multiply(3)).add(0, 0.6, 0);
        back.setDirection(l.toVector().subtract(back.toVector()));
        return back;
    }

    private static String gm(GameMode m) {
        return switch (m) {
            case SURVIVAL -> "выживание";
            case CREATIVE -> "креатив";
            case ADVENTURE -> "приключение";
            case SPECTATOR -> "наблюдатель";
        };
    }
}
