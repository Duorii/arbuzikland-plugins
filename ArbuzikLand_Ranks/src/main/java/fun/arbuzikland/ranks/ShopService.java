package fun.arbuzikland.ranks;

import fun.arbuzikland.ranks.hook.LuckHook;
import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Settings;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Покупки с сайта, которые сложнее «выдать ранг на N дней»: повышение ранга с доплатой,
 * перенос ранга на другой ник и учёт заказов Tebex.
 *
 * <p>Tebex выполняет команду после оплаты и подставляет номер транзакции. Если тот же заказ придёт
 * ещё раз, он не выполнится повторно. Если заказ выполнить нельзя (повышают не тот ранг, перенос
 * раньше 30 дней…), он помечается «вернуть деньги»: админы видят это в чате и в {@code ranks orders}.
 */
public final class ShopService {

    /** Итог покупки. {@code refund} — выполнить нельзя, деньги надо вернуть. */
    public record Outcome(boolean ok, boolean refund, String message) {
        public static Outcome done(String message) {
            return new Outcome(true, false, message);
        }

        public static Outcome refuse(String message) {
            return new Outcome(false, true, message);
        }

        public static Outcome error(String message) {
            return new Outcome(false, false, message);
        }
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"));

    private final ArbuzikRanks plugin;

    ShopService(ArbuzikRanks plugin) {
        this.plugin = plugin;
    }

    private Settings s() {
        return plugin.settings();
    }

    private LuckHook luck() {
        return plugin.service().luck();
    }

    // ---------- заказ ----------

    /**
     * Выполнить покупку один раз на номер заказа ({@code order} может быть null — выдача руками).
     * Итог приходит в главном потоке; невыполнимый заказ записывается и показывается админам.
     */
    public CompletableFuture<Outcome> order(String order, String kind, String nick, Supplier<CompletableFuture<Outcome>> action) {
        CompletableFuture<Outcome> out = new CompletableFuture<>();
        CompletableFuture<Boolean> claim = order == null
                ? CompletableFuture.completedFuture(true)
                : plugin.storage().claimOrder(order, kind, nick);
        claim.whenComplete((fresh, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err != null) {
                out.complete(Outcome.error("база рангов недоступна: " + err.getMessage()));
                return;
            }
            if (!fresh) {
                out.complete(Outcome.done("заказ " + order + " уже выполнен раньше — повтор пропущен"));
                return;
            }
            CompletableFuture<Outcome> run;
            try {
                run = action.get();
            } catch (RuntimeException e) {
                run = CompletableFuture.completedFuture(Outcome.error(e.toString()));
            }
            run.whenComplete((res, e2) -> Bukkit.getScheduler().runTask(plugin, () -> {
                Outcome o = e2 != null ? Outcome.error(String.valueOf(e2.getMessage())) : res;
                if (order != null) {
                    plugin.storage().finishOrder(order, o.ok() ? "done" : o.refund() ? "refund" : "error", o.message());
                }
                if (!o.ok()) {
                    alert(order, kind, nick, o);
                }
                out.complete(o);
            }));
        }));
        return out;
    }

    /** Предупредить админов в игре и в консоли: заказ не выполнен. */
    private void alert(String order, String kind, String nick, Outcome o) {
        String what = (o.refund() ? "нужно вернуть деньги" : "сбой, можно повторить команду")
                + " · " + kind + " · " + nick + (order == null ? "" : " · заказ " + order) + " · " + o.message();
        plugin.getLogger().warning("Заказ не выполнен: " + what);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("arbuzik.ranks.admin")) {
                plugin.send(p, "<#FF6B6B>Заказ не выполнен: <#FFF1E2>" + what.replace("<", "‹"));
            }
        }
    }

    // ---------- повышение ранга ----------

    /**
     * Повышение с доплатой разницы. Покупатель платит разницу цен, поэтому повысить можно только тот ранг,
     * который у него сейчас (иначе цена была бы другой).
     * <ul>
     *   <li>{@code forever}: вечный {@code from} → вечный {@code to};</li>
     *   <li>помесячно: {@code to} на оставшийся срок {@code from}, но не больше одного месяца
     *       (у вечного {@code from} — ровно месяц). Лишний срок {@code from} не пропадает: он идёт дальше.</li>
     * </ul>
     */
    public CompletableFuture<Outcome> upgrade(String nick, Rank from, Rank to, boolean forever) {
        if (from == null || to == null || from.isDefault() || to.index() <= from.index()) {
            return CompletableFuture.completedFuture(Outcome.refuse("повышать можно только на ранг выше"));
        }
        Settings st = s();
        return plugin.service().resolve(nick).thenCompose(uuid -> {
            if (uuid == null) {
                return CompletableFuture.completedFuture(Outcome.refuse("игрок " + nick + " ни разу не заходил на сервер"));
            }
            return luck().heldAsync(uuid, st).thenCompose(h -> {
                if (h.rank() == null || h.rank().index() != from.index()) {
                    String now = h.rank() == null ? "нет ранга" : h.rank().name();
                    return CompletableFuture.completedFuture(Outcome.refuse(
                            "сейчас у игрока «" + now + "», а оплачено повышение с «" + from.name() + "»"));
                }
                if (forever) {
                    return luck().hasForever(uuid, from).thenCompose(has -> {
                        if (!has) {
                            return CompletableFuture.completedFuture(Outcome.refuse(
                                    "«" + from.name() + "» у игрока не навсегда — вечное повышение недоступно"));
                        }
                        return luck().giveForever(uuid, to).thenApply(v -> {
                            after(uuid, nick, to, 0, "upgrade",
                                    "<#5FD08A>Ранг повышен до <" + to.hex() + ">" + to.name() + "</" + to.hex() + "> навсегда! Спасибо за поддержку 🍉");
                            return Outcome.done(nick + ": " + from.name() + " → " + to.name() + " навсегда");
                        });
                    });
                }
                Duration month = Duration.ofDays(st.durationDays());
                Duration left = h.until() == null ? month : Duration.between(Instant.now(), h.until());
                if (left.isNegative() || left.isZero()) {
                    return CompletableFuture.completedFuture(Outcome.refuse("срок ранга уже закончился"));
                }
                Duration give = left.compareTo(month) > 0 ? month : left;
                int days = (int) Math.max(1, (give.toHours() + 23) / 24);
                return luck().giveTemp(uuid, to, give).thenApply(v -> {
                    after(uuid, nick, to, days, "upgrade",
                            "<#5FD08A>Ранг повышен до <" + to.hex() + ">" + to.name() + "</" + to.hex() + "> на "
                                    + plugin.service().until(Instant.now().plus(give)) + ". Спасибо за поддержку 🍉");
                    return Outcome.done(nick + ": " + from.name() + " → " + to.name() + " на " + days + " дн.");
                });
            });
        });
    }

    // ---------- перенос ранга ----------

    /**
     * Перенос всех купленных рангов на другой ник (например, сменил аккаунт). Оставшийся срок переносится,
     * у старого ника ранги снимаются. Не чаще раза в {@code transfer.cooldown-days} для каждого из двух ников.
     */
    public CompletableFuture<Outcome> transfer(String fromNick, String toNick) {
        if (fromNick.equalsIgnoreCase(toNick)) {
            return CompletableFuture.completedFuture(Outcome.refuse("старый и новый ник совпадают"));
        }
        Settings st = s();
        int cooldown = plugin.getConfig().getInt("transfer.cooldown-days", 30);
        CompletableFuture<UUID> a = plugin.service().resolve(fromNick);
        CompletableFuture<UUID> b = plugin.service().resolve(toNick);
        return a.thenCombine(b, (x, y) -> new UUID[]{x, y}).thenCompose(ids -> {
            UUID from = ids[0];
            UUID to = ids[1];
            if (from == null) {
                return CompletableFuture.completedFuture(Outcome.refuse("игрок " + fromNick + " ни разу не заходил на сервер"));
            }
            if (to == null) {
                return CompletableFuture.completedFuture(Outcome.refuse(
                        "новый ник " + toNick + " ни разу не заходил на сервер — пусть зайдёт хотя бы раз"));
            }
            if (from.equals(to)) {
                return CompletableFuture.completedFuture(Outcome.refuse("это один и тот же игрок"));
            }
            long since = System.currentTimeMillis() - Duration.ofDays(cooldown).toMillis();
            return plugin.storage().lastTransfer(from).thenCombine(plugin.storage().lastTransfer(to), Math::max)
                    .thenCompose(last -> {
                        if (last > since) {
                            Instant next = Instant.ofEpochMilli(last).plus(Duration.ofDays(cooldown));
                            return CompletableFuture.completedFuture(Outcome.refuse(
                                    "ранг переносили меньше " + cooldown + " дней назад, следующий перенос — с "
                                            + DATE.format(next.atZone(st.zone()))));
                        }
                        return luck().moveRanks(from, to, st).thenApply(moved -> {
                            if (moved == 0) {
                                return Outcome.refuse("у " + fromNick + " нет купленного ранга");
                            }
                            String realTo = Objects.requireNonNullElse(Bukkit.getOfflinePlayer(to).getName(), toNick);
                            plugin.storage().logTransfer(from, fromNick, to, realTo);
                            plugin.storage().logHistory(to, realTo, "transfer", 0, "transfer", fromNick);
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                tell(from, "<#FFC46B>Твой ранг перенесён на ник <#FFF1E2>" + realTo + "</#FFF1E2>, как ты и просил.");
                                tell(to, "<#5FD08A>На твой ник перенесён ранг с <#FFF1E2>" + fromNick
                                        + "</#FFF1E2>. Оставшийся срок сохранён. Добро пожаловать обратно 🍉");
                                refresh(from);
                                refresh(to);
                            });
                            return Outcome.done(fromNick + " → " + realTo + ": перенесено выдач " + moved);
                        });
                    });
        });
    }

    // ---------- общее ----------

    private void after(UUID uuid, String nick, Rank rank, int days, String source, String text) {
        plugin.storage().logHistory(uuid, nick, rank.id(), days, source, "Сайт");
        Bukkit.getScheduler().runTask(plugin, () -> {
            tell(uuid, text);
            refresh(uuid);
        });
    }

    /** Сообщить игроку сейчас или при следующем входе. Только в главном потоке. */
    private void tell(UUID uuid, String text) {
        Player p = Bukkit.getPlayer(uuid);
        if (p != null) {
            plugin.send(p, text);
            plugin.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f);
        } else {
            plugin.storage().notice(uuid, text);
        }
    }

    private void refresh(UUID uuid) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                plugin.service().refresh(p, false);
            }
        }, 20L);
    }

    /** Разобрать срок из команды: число дней или forever/навсегда (0). null — не понял. */
    public static Integer parseDays(String raw, int def) {
        if (raw == null) {
            return def;
        }
        String r = raw.toLowerCase(Locale.ROOT);
        if (r.equals("forever") || r.equals("навсегда") || r.equals("perm")) {
            return 0;
        }
        try {
            int d = Integer.parseInt(r);
            return d >= 1 && d <= 3650 ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Номер заказа Tebex: латиница, цифры и дефис, до 64 символов. */
    public static String cleanOrder(String raw) {
        if (raw == null || raw.isBlank() || raw.startsWith("{")) {
            return null;
        }
        return raw.matches("[A-Za-z0-9_-]{1,64}") ? raw : null;
    }
}
