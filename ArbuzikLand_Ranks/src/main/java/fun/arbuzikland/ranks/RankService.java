package fun.arbuzikland.ranks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fun.arbuzikland.ranks.core.CoreLink;
import fun.arbuzikland.ranks.hook.LuckHook;
import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Role;
import fun.arbuzikland.ranks.util.Settings;
import fun.arbuzikland.ranks.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Состояние рангов онлайн-игроков и всё, что от него зависит:
 * <ul>
 *   <li>метки в PersistentDataContainer игрока — их читают ArbuzikLand_Chat и ArbuzikLand_Hud
 *       без зависимости от этого плагина: {@code arbuzikland:rank}, {@code arbuzikland:rank_name}, {@code arbuzikland:rank_glyph},
 *       {@code arbuzikland:rank_color}, {@code arbuzikland:name_color};</li>
 *   <li>пакет {@code arbuzik:ranks} для мода (значки над головой, походки, круг чар);</li>
 *   <li>выдача, продление, снятие и подарки (/grant).</li>
 * </ul>
 */
public final class RankService {

    public static final String MOD_CHANNEL = "arbuzik:ranks";
    public static final NamespacedKey KEY_RANK = new NamespacedKey("arbuzikland", "rank");
    public static final NamespacedKey KEY_NAME = new NamespacedKey("arbuzikland", "rank_name");
    public static final NamespacedKey KEY_GLYPH = new NamespacedKey("arbuzikland", "rank_glyph");
    public static final NamespacedKey KEY_COLOR = new NamespacedKey("arbuzikland", "rank_color");
    public static final NamespacedKey KEY_NAME_COLOR = new NamespacedKey("arbuzikland", "name_color");
    public static final NamespacedKey KEY_ROLE = new NamespacedKey("arbuzikland", "role");
    public static final NamespacedKey KEY_ROLE_NAME = new NamespacedKey("arbuzikland", "role_name");
    public static final NamespacedKey KEY_ROLE_GLYPH = new NamespacedKey("arbuzikland", "role_glyph");
    public static final NamespacedKey KEY_ROLE_COLOR = new NamespacedKey("arbuzikland", "role_color");

    /** Перки-«стили» для мода: право → имя стиля в пакете. */
    private static final Map<String, String> STYLES = Map.of(
            "arbuzik.style.walk", "walk",
            "arbuzik.style.trail", "trail",
            "arbuzik.style.animated", "animated",
            "arbuzik.style.circle", "circle");

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM, HH:mm",
            java.util.Locale.forLanguageTag("ru"));

    private final ArbuzikRanks plugin;
    private final LuckHook luck;
    private final Map<UUID, LuckHook.Held> online = new ConcurrentHashMap<>();
    private final Map<UUID, String> nameColors = new ConcurrentHashMap<>();
    private String lastPacket = "";

    RankService(ArbuzikRanks plugin, LuckHook luck) {
        this.plugin = plugin;
        this.luck = luck;
    }

    private Settings s() {
        return plugin.settings();
    }

    public void loadColors(Map<UUID, String> colors) {
        nameColors.putAll(colors);
    }

    // ---------- чтение ----------

    public LuckHook.Held held(Player p) {
        LuckHook.Held h = online.get(p.getUniqueId());
        return h != null ? h : luck.held(p.getUniqueId(), s());
    }

    public Rank rank(Player p) {
        return held(p).rank();
    }

    public String nameColor(UUID uuid) {
        return nameColors.get(uuid);
    }

    public LuckHook luck() {
        return luck;
    }

    // ---------- обновление ----------

    /** Пересчитать ранг игрока (вход, выдача, истечение). Вызывать в главном потоке. */
    public void refresh(Player p, boolean announce) {
        LuckHook.Held now = luck.held(p.getUniqueId(), s());
        LuckHook.Held before = online.put(p.getUniqueId(), now);
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        Rank r = now.rank();
        if (r != null) {
            pdc.set(KEY_RANK, PersistentDataType.STRING, r.id());
            pdc.set(KEY_NAME, PersistentDataType.STRING, r.name());
            pdc.set(KEY_GLYPH, PersistentDataType.STRING, r.glyph());
            pdc.set(KEY_COLOR, PersistentDataType.STRING, r.hex());
        }
        Role role = luck.role(p.getUniqueId(), s());
        if (role != null) {
            pdc.set(KEY_ROLE, PersistentDataType.STRING, role.id());
            pdc.set(KEY_ROLE_NAME, PersistentDataType.STRING, role.name());
            pdc.set(KEY_ROLE_GLYPH, PersistentDataType.STRING, role.glyph());
            pdc.set(KEY_ROLE_COLOR, PersistentDataType.STRING, role.hex());
        } else {
            pdc.remove(KEY_ROLE);
            pdc.remove(KEY_ROLE_NAME);
            pdc.remove(KEY_ROLE_GLYPH);
            pdc.remove(KEY_ROLE_COLOR);
        }
        String color = nameColors.get(p.getUniqueId());
        if (color != null && p.hasPermission("arbuzik.ranks.namecolor") && s().nameColors().containsKey(color)) {
            pdc.set(KEY_NAME_COLOR, PersistentDataType.STRING, s().nameColors().get(color).value());
        } else {
            pdc.remove(KEY_NAME_COLOR);
        }
        if (before != null && before.rank() != null && r != null && before.rank().index() != r.index()) {
            CoreLink.rankChanged(p, before.rank(), r);
        }
        if (announce && before != null && before.rank() != null && r != null && before.rank().index() != r.index()) {
            if (r.index() > before.rank().index()) {
                plugin.send(p, "<#5FD08A>Твой ранг теперь <" + r.hex() + ">" + r.name() + "</" + r.hex() + ">! Спасибо, что поддерживаешь сервер.");
                plugin.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f);
            } else {
                plugin.send(p, "<#FFC46B>Срок ранга <" + before.rank().hex() + ">" + before.rank().name()
                        + "</" + before.rank().hex() + "> закончился. Теперь ты <" + r.hex() + ">" + r.name() + "</" + r.hex() + ">."
                        + " <click:run_command:'/ранги'><#5FD08A><u>Продлить</u></click>");
            }
        }
        broadcast();
    }

    public void forget(UUID uuid) {
        online.remove(uuid);
        Bukkit.getScheduler().runTask(plugin, this::broadcast);
    }

    // ---------- пакет для мода ----------

    /**
     * {@code {"v":1,"players":{"Ник":{"rank":"voin","name":"Воин","glyph":"sword","color":"#7FC8FF",
     * "nameColor":"#FF5A6E","styles":["walk"],
     * "role":"moder","roleName":"Модер","roleGlyph":"moder","roleColor":"#FFB703"}}}} (role — если есть) — всем, у кого есть мод, при любом изменении.
     */
    public void broadcast() {
        JsonObject root = new JsonObject();
        root.addProperty("v", 1);
        JsonObject players = new JsonObject();
        for (Player p : Bukkit.getOnlinePlayers()) {
            LuckHook.Held h = online.get(p.getUniqueId());
            if (h == null || h.rank() == null) {
                continue;
            }
            Rank r = h.rank();
            JsonObject o = new JsonObject();
            o.addProperty("rank", r.id());
            o.addProperty("name", r.name());
            o.addProperty("glyph", r.glyph());
            o.addProperty("color", r.hex());
            Role role = luck.role(p.getUniqueId(), s());
            if (role != null) {
                o.addProperty("role", role.id());
                o.addProperty("roleName", role.name());
                o.addProperty("roleGlyph", role.glyph());
                o.addProperty("roleColor", role.hex());
            }
            String nc = p.getPersistentDataContainer().get(KEY_NAME_COLOR, PersistentDataType.STRING);
            if (nc != null) {
                o.addProperty("nameColor", nc);
            }
            JsonArray styles = new JsonArray();
            STYLES.forEach((perm, style) -> {
                if (p.hasPermission(perm)) {
                    styles.add(style);
                }
            });
            o.add("styles", styles);
            players.add(p.getName(), o);
        }
        root.add("players", players);
        String json = root.toString();
        if (json.equals(lastPacket)) {
            return;
        }
        lastPacket = json;
        byte[] payload = encode(json);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getListeningPluginChannels().contains(MOD_CHANNEL)) {
                p.sendPluginMessage(plugin, MOD_CHANNEL, payload);
            }
        }
    }

    /** Отправить текущий пакет одному игроку (только что подключил мод). */
    public void sendTo(Player p) {
        if (!lastPacket.isEmpty() && p.getListeningPluginChannels().contains(MOD_CHANNEL)) {
            p.sendPluginMessage(plugin, MOD_CHANNEL, encode(lastPacket));
        }
    }

    /** VarInt длина + UTF-8, как у arbuzik:hud и arbuzik:menu_state. */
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

    // ---------- выдача ----------

    public enum GiveResult { OK, UNKNOWN_PLAYER, NOT_FOR_SALE, FAILED }

    /**
     * Выдать или продлить ранг (покупка на сайте, админ, донат-кейс). Срок прибавляется к оставшемуся.
     * {@code days <= 0} — навсегда. Будущее завершается в главном потоке.
     */
    public CompletableFuture<GiveResult> give(String name, Rank rank, int days, String source, String by) {
        CompletableFuture<GiveResult> out = new CompletableFuture<>();
        if (rank == null || rank.isDefault()) {
            out.complete(GiveResult.NOT_FOR_SALE);
            return out;
        }
        resolve(name).thenCompose(uuid -> {
            if (uuid == null) {
                return CompletableFuture.completedFuture(GiveResult.UNKNOWN_PLAYER);
            }
            CompletableFuture<Void> op = days > 0
                    ? luck.giveTemp(uuid, rank, Duration.ofDays(days))
                    : luck.giveForever(uuid, rank);
            return op.thenApply(v -> {
                plugin.storage().logHistory(uuid, name, rank.id(), days, source, by);
                Bukkit.getScheduler().runTask(plugin, () -> afterGive(uuid, rank, days, source, by));
                return GiveResult.OK;
            });
        }).whenComplete((res, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err != null) {
                plugin.getLogger().warning("Не удалось выдать ранг " + rank.id() + " игроку " + name + ": " + err);
                out.complete(GiveResult.FAILED);
            } else {
                out.complete(res);
            }
        }));
        return out;
    }

    private void afterGive(UUID uuid, Rank rank, int days, String source, String by) {
        String what = "<" + rank.hex() + ">" + rank.name() + "</" + rank.hex() + "> " + term(days);
        String text = switch (source) {
            case "grant" -> "<#FFC46B>" + by + " подарил тебе ранг " + what + "! Не забудь сказать спасибо :)";
            case "case" -> "<#5FD08A>Из донат-кейса выпал ранг " + what + "!";
            default -> "<#5FD08A>Тебе выдан ранг " + what + ". Спасибо, что поддерживаешь Arbuzik Land!";
        };
        Player p = Bukkit.getPlayer(uuid);
        if (p != null) {
            plugin.send(p, text);
            plugin.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f);
            // LuckPerms сам пересчитает права и вызовет refresh, но на всякий случай — через секунду
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Player now = Bukkit.getPlayer(uuid);
                if (now != null) {
                    refresh(now, false);
                }
            }, 20L);
        } else {
            plugin.storage().notice(uuid, text);
        }
    }

    /** «на 30 дней» или «навсегда». */
    public static String term(int days) {
        return days > 0 ? "на " + days + " " + Text.plural(days, "день", "дня", "дней") : "навсегда";
    }

    public CompletableFuture<Boolean> take(String name, Rank rank) {
        CompletableFuture<Boolean> out = new CompletableFuture<>();
        resolve(name).thenCompose(uuid -> uuid == null
                        ? CompletableFuture.completedFuture(false)
                        : luck.take(uuid, rank).thenApply(v -> true))
                .whenComplete((ok, err) -> Bukkit.getScheduler().runTask(plugin,
                        () -> out.complete(err == null && Boolean.TRUE.equals(ok))));
        return out;
    }

    /** UUID по нику: сначала онлайн, потом LuckPerms (все, кто заходил). */
    public CompletableFuture<UUID> resolve(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) {
            return CompletableFuture.completedFuture(p.getUniqueId());
        }
        return luck.lookup(name).exceptionally(t -> null);
    }

    // ---------- подарки Чародея ----------

    public String month() {
        return YearMonth.now(s().zone()).toString();
    }

    /** /grant ник — Чародей дарит ранг (по умолчанию Воина) на месяц. Вызывать в главном потоке. */
    public void grant(Player from, String targetName) {
        Settings st = s();
        Rank gift = st.rank(st.grantRank());
        if (gift == null) {
            plugin.send(from, "<#FF6B6B>Подарки сейчас не настроены. Напиши админу.");
            return;
        }
        if (!from.hasPermission("arbuzik.ranks.grant")) {
            Rank top = st.ranks().getLast();
            plugin.send(from, "<#FFC46B>Дарить ранги могут только <" + top.hex() + ">" + top.name() + "</" + top.hex() + ">ы.");
            return;
        }
        if (targetName.equalsIgnoreCase(from.getName())) {
            plugin.send(from, "<#FFC46B>Себе подарок не подаришь :) Выбери друга.");
            return;
        }
        UUID granter = from.getUniqueId();
        String month = month();
        resolve(targetName).thenCompose(target -> {
            if (target == null) {
                return CompletableFuture.completedFuture(new Object[]{null, null});
            }
            return luck.heldAsync(target, st).thenApply(h -> new Object[]{target, h});
        }).whenComplete((arr, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            Player me = Bukkit.getPlayer(granter);
            if (me == null) {
                return;
            }
            if (err != null || arr == null || arr[0] == null) {
                plugin.send(me, "<#FFC46B>Игрок <#FFF1E2>" + targetName + "</#FFF1E2> ещё ни разу не заходил на сервер.");
                return;
            }
            UUID target = (UUID) arr[0];
            LuckHook.Held h = (LuckHook.Held) arr[1];
            if (h.rank() != null && (h.rank().index() > gift.index() || (h.rank().index() == gift.index() && h.until() == null))) {
                plugin.send(me, "<#FFC46B>У " + targetName + " уже есть ранг <" + h.rank().hex() + ">" + h.rank().name()
                        + "</" + h.rank().hex() + "> — подарок ему не нужен.");
                return;
            }
            String realName = Objects.requireNonNullElse(Bukkit.getOfflinePlayer(target).getName(), targetName);
            plugin.storage().tryGrant(granter, me.getName(), target, realName, gift.id(), month, st.grantPerMonth())
                    .whenComplete((ok, e2) -> Bukkit.getScheduler().runTask(plugin, () -> {
                        Player me2 = Bukkit.getPlayer(granter);
                        if (e2 != null) {
                            if (me2 != null) {
                                plugin.send(me2, "<#FF6B6B>Не получилось записать подарок. Попробуй позже.");
                            }
                            return;
                        }
                        if (!ok) {
                            if (me2 != null) {
                                plugin.send(me2, "<#FFC46B>В этом месяце ты уже подарил " + st.grantPerMonth() + " "
                                        + Text.plural(st.grantPerMonth(), "ранг", "ранга", "рангов") + ". Новые подарки — с 1-го числа.");
                            }
                            return;
                        }
                        String byName = me2 != null ? me2.getName() : "Чародей";
                        give(realName, gift, st.grantDays(), "grant", byName).thenAccept(res -> {
                            Player me3 = Bukkit.getPlayer(granter);
                            if (res == GiveResult.OK) {
                                if (me3 != null) {
                                    plugin.send(me3, "<#5FD08A>Готово! " + realName + " получил ранг <" + gift.hex() + ">" + gift.name()
                                            + "</" + gift.hex() + "> на " + st.grantDays() + " " + Text.plural(st.grantDays(), "день", "дня", "дней") + ".");
                                    plugin.sound(me3, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
                                }
                            } else {
                                plugin.storage().undoLastGrant(granter, month);
                                if (me3 != null) {
                                    plugin.send(me3, "<#FF6B6B>Не получилось выдать ранг. Подарок не потрачен.");
                                }
                            }
                        });
                    }));
        }));
    }

    // ---------- цвет ника ----------

    public void setNameColor(Player p, String id) {
        if (id == null) {
            nameColors.remove(p.getUniqueId());
        } else {
            nameColors.put(p.getUniqueId(), id);
        }
        plugin.storage().saveColor(p.getUniqueId(), id);
        refresh(p, false);
    }

    // ---------- текст ----------

    public String until(Instant until) {
        if (until == null) {
            return "навсегда";
        }
        long left = until.toEpochMilli() - System.currentTimeMillis();
        return Text.left(left) + " (до " + DATE.format(until.atZone(s().zone())) + ")";
    }

    public Map<String, Integer> counts() {
        Map<String, Integer> c = new HashMap<>();
        for (LuckHook.Held h : online.values()) {
            if (h.rank() != null) {
                c.merge(h.rank().id(), 1, Integer::sum);
            }
        }
        return c;
    }
}
