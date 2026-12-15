package fun.arbuzikland.moderation.service;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.model.Punishment;
import fun.arbuzikland.moderation.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Разбан и размут за деньги (покупка на сайте, команда приходит от магазина Tebex):
 * <pre>moderation buyout {username} ban|mute {transaction}</pre>
 * Снимается только наказание по «мелким» пунктам из {@code buyout.ban-rules / mute-rules}, не навсегда,
 * и не чаще {@code buyout.per-season} раз за сезон. Читы, признание на /check и отказ от проверки
 * за деньги не снимаются. Если снять нельзя — заказ помечается «вернуть деньги», персонал видит это в чате,
 * а список — в {@code /moderation buyouts}.
 */
public final class BuyoutService {

    private final ArbuzikModeration plugin;

    public BuyoutService(ArbuzikModeration plugin) {
        this.plugin = plugin;
    }

    /** Метка сезона: своя из config или текущий месяц (вайпы ежемесячные). */
    public String season() {
        String s = plugin.settings().buyout().season();
        return s == null || s.isBlank() || s.equalsIgnoreCase("auto")
                ? YearMonth.now(ZoneId.of("Europe/Moscow")).toString()
                : s;
    }

    /** Выполнить покупку. Вызывать в главном потоке. */
    public void buy(CommandSender sender, String nick, PunishType type, String order) {
        if (order == null) {
            run(sender, nick, type, null);
            return;
        }
        plugin.storage().buyoutOrderSeen(order).whenComplete((seen, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err != null) {
                plugin.send(sender, "<#FF6B6B>База модерации недоступна, заказ " + Text.escape(order) + " не выполнен — повтори команду.");
                return;
            }
            if (seen) {
                plugin.send(sender, "<#B8A6CC>Заказ " + Text.escape(order) + " уже обработан раньше — повтор пропущен.");
                return;
            }
            run(sender, nick, type, order);
        }));
    }

    private void run(CommandSender sender, String nick, PunishType type, String order) {
        Settings.Buyout cfg = plugin.settings().buyout();
        String season = season();
        if (!cfg.enabled()) {
            refuse(sender, order, null, nick, type, 0, season, "выкуп наказаний выключен в config.yml");
            return;
        }
        plugin.punish().resolve(nick, target -> {
            Punishment p = type == PunishType.BAN ? plugin.punish().ban(target.id()) : plugin.punish().mute(target.id());
            if (p == null) {
                refuse(sender, order, target.id(), target.name(), type, 0, season,
                        "у игрока нет действующего " + (type == PunishType.BAN ? "бана" : "мута"));
                return;
            }
            if (p.permanent()) {
                refuse(sender, order, target.id(), target.name(), type, p.id(), season, "наказание навсегда — за деньги не снимается");
                return;
            }
            if (p.ruleId() == null || !cfg.rules(type).contains(p.ruleId())) {
                Rule r = plugin.settings().rule(p.ruleId());
                refuse(sender, order, target.id(), target.name(), type, p.id(), season,
                        "пункт " + (p.ruleId() == null ? "без пункта" : p.ruleId() + (r == null ? "" : " «" + r.title() + "»"))
                                + " за деньги не снимается");
                return;
            }
            plugin.storage().buyoutsInSeason(target.id(), season).whenComplete((count, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (err != null) {
                    plugin.send(sender, "<#FF6B6B>База модерации недоступна — повтори команду.");
                    return;
                }
                if (count >= cfg.perSeason()) {
                    refuse(sender, order, target.id(), target.name(), type, p.id(), season,
                            "в этом сезоне игрок уже снимал наказание за деньги");
                    return;
                }
                String why = "выкуп на сайте" + (order == null ? "" : ", заказ " + order);
                String error = plugin.punish().remove(Bukkit.getConsoleSender(), target.id(), type, why);
                if (error != null) {
                    refuse(sender, order, target.id(), target.name(), type, p.id(), season, error);
                    return;
                }
                plugin.storage().insertBuyout(order, target.id(), target.name(), type, p.id(), season, "done", why);
                plugin.send(sender, "<#5FD08A>" + Text.escape(target.name()) + ": " + (type == PunishType.BAN ? "бан" : "мут")
                        + " #" + p.id() + " снят (" + Text.escape(why) + ").");
            }));
        }, () -> refuse(sender, order, null, nick, type, 0, season, "игрок не найден"));
    }

    private void refuse(CommandSender sender, String order, UUID target, String name, PunishType type, long punishmentId,
                        String season, String why) {
        plugin.storage().insertBuyout(order, target, name, type, punishmentId, season, "refund", why);
        String line = "Выкуп " + (type == PunishType.BAN ? "бана" : "мута") + " для " + name
                + (order == null ? "" : " (заказ " + order + ")") + " не выполнен: " + why + ". Деньги нужно вернуть в панели Tebex.";
        plugin.getLogger().warning(line);
        plugin.staffBroadcast("<#FF6B6B>" + Text.escape(line));
        if (!(sender instanceof org.bukkit.command.ConsoleCommandSender)) {
            plugin.send(sender, "<#FF6B6B>" + Text.escape(line));
        }
    }
}
