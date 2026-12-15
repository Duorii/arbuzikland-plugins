package fun.arbuzikland.core;

import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.claim.ClaimsApi;
import fun.arbuzikland.api.combat.CombatApi;
import fun.arbuzikland.api.economy.Currency;
import fun.arbuzikland.api.economy.EconomyApi;
import fun.arbuzikland.api.mod.ModApi;
import fun.arbuzikland.api.moderation.ModerationApi;
import fun.arbuzikland.api.rank.RanksApi;
import fun.arbuzikland.api.stats.StatEntry;
import fun.arbuzikland.api.stats.StatsApi;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * /arbuzik статус | стат &lt;ник&gt; [всё] | топ &lt;ключ&gt; [всё] | перезагрузить — для админов.
 */
final class CoreCommand implements TabExecutor {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String HEAD = "<#FF5A6E>◆</#FF5A6E> <#FFF3D6>Ядро</#FFF3D6> <#8A8A8A>·</#8A8A8A> ";

    private final ArbuzikCore plugin;

    CoreCommand(ArbuzikCore plugin) {
        this.plugin = plugin;
    }

    private static void say(CommandSender to, String mm, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        to.sendMessage(MM.deserialize(HEAD + mm, r));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        String sub = args.length == 0 ? "статус" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "статус", "status" -> status(sender);
            case "стат", "stats" -> {
                if (args.length < 2) {
                    say(sender, "<#FFC46B>/arbuzik стат <ник> [всё]</#FFC46B>");
                    return true;
                }
                stats(sender, args[1], args.length > 2);
            }
            case "топ", "top" -> {
                if (args.length < 2) {
                    say(sender, "<#FFC46B>/arbuzik топ <ключ> [всё]</#FFC46B> <#8A8A8A>например fishing.caught</#8A8A8A>");
                    return true;
                }
                top(sender, args[1].toLowerCase(Locale.ROOT), args.length > 2);
            }
            case "перезагрузить", "reload" -> {
                plugin.reload();
                say(sender, "<#5FD08A>Настройки перечитаны.</#5FD08A> Сезон статистики: <#FFC46B><s></#FFC46B>",
                        Placeholder.unparsed("s", plugin.stats().season()));
            }
            default -> say(sender, "<#FFC46B>/arbuzik статус | стат <ник> [всё] | топ <ключ> [всё] | перезагрузить</#FFC46B>");
        }
        return true;
    }

    private void status(CommandSender s) {
        say(s, "API v" + ArbuzikApi.VERSION + ", сезон статистики <#FFC46B>" + plugin.stats().season() + "</#FFC46B>");
        line(s, "Ранги", RanksApi.class);
        line(s, "Бой и PvP", CombatApi.class);
        line(s, "Приваты", ClaimsApi.class);
        line(s, "Модерация", ModerationApi.class);
        line(s, "Кошелёк", EconomyApi.class);
        line(s, "Статистика", StatsApi.class);
        line(s, "Мод", ModApi.class);
        EconomyApi eco = ArbuzikApi.economy();
        s.sendMessage(MM.deserialize("  <#8A8A8A>монеты (Vault):</#8A8A8A> " + yes(eco.ready(Currency.COINS))
                + "  <#8A8A8A>ломтики (PlayerPoints):</#8A8A8A> " + yes(eco.ready(Currency.SLICES))));
        s.sendMessage(MM.deserialize("  <#8A8A8A>с модом в сети:</#8A8A8A> <#FFF3D6>" + plugin.mod().modded()
                + "</#FFF3D6> из " + Bukkit.getOnlinePlayers().size()));
    }

    private static String yes(boolean b) {
        return b ? "<#5FD08A>да</#5FD08A>" : "<#FF5A6E>нет</#FF5A6E>";
    }

    private static void line(CommandSender s, String what, Class<?> type) {
        RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(type);
        String who = rsp == null || !rsp.getPlugin().isEnabled()
                ? "<#FF5A6E>нет поставщика</#FF5A6E>"
                : "<#5FD08A>" + rsp.getPlugin().getName() + "</#5FD08A>";
        s.sendMessage(MM.deserialize("  <#FFF3D6>" + what + "</#FFF3D6> <#8A8A8A>—</#8A8A8A> " + who));
    }

    private void stats(CommandSender s, String name, boolean allTime) {
        Player online = Bukkit.getPlayerExact(name);
        var idFuture = online != null
                ? java.util.concurrent.CompletableFuture.completedFuture(online.getUniqueId())
                : plugin.stats().findByName(name);
        idFuture.thenCompose(id -> id == null
                        ? java.util.concurrent.CompletableFuture.completedFuture((Map<String, Long>) null)
                        : plugin.stats().all(id, allTime))
                .thenAccept(m -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (m == null) {
                        say(s, "<#FF5A6E>Игрок <n> ещё не заходил.</#FF5A6E>", Placeholder.unparsed("n", name));
                        return;
                    }
                    say(s, "<#FFF3D6><n></#FFF3D6> <#8A8A8A>" + (allTime ? "за всё время" : "за сезон " + plugin.stats().season()) + "</#8A8A8A>",
                            Placeholder.unparsed("n", name));
                    if (m.isEmpty()) {
                        s.sendMessage(MM.deserialize("  <#8A8A8A>пока пусто</#8A8A8A>"));
                    }
                    new TreeMap<>(m).forEach((k, v) -> s.sendMessage(Component.text("  " + k + " = " + v)));
                }));
    }

    private void top(CommandSender s, String key, boolean allTime) {
        plugin.stats().top(key, 10, allTime).thenAccept(list -> Bukkit.getScheduler().runTask(plugin, () -> {
            say(s, "топ <#FFC46B><k></#FFC46B> <#8A8A8A>" + (allTime ? "за всё время" : "за сезон") + "</#8A8A8A>",
                    Placeholder.unparsed("k", key));
            if (list.isEmpty()) {
                s.sendMessage(MM.deserialize("  <#8A8A8A>пока пусто</#8A8A8A>"));
            }
            int i = 1;
            for (StatEntry e : list) {
                s.sendMessage(Component.text("  " + (i++) + ". " + e.name() + " — " + e.value()));
            }
        })).exceptionally(t -> {
            Bukkit.getScheduler().runTask(plugin, () -> say(s, "<#FF5A6E>Ошибка базы, см. консоль.</#FF5A6E>"));
            return null;
        });
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String @NotNull [] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String o : List.of("статус", "стат", "топ", "перезагрузить")) {
                if (o.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(o);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("стат") || args[0].equalsIgnoreCase("stats"))) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(p.getName());
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("топ") || args[0].equalsIgnoreCase("top"))) {
            for (String k : List.of("fishing.caught", "fishing.best_grams", "fishing.earned", "auction.sold", "auction.earned",
                    "exchange.deals", "pvp.kills", "core.playtime_min")) {
                if (k.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(k);
            }
        } else if (args.length == 3) {
            out.add("всё");
        }
        return out;
    }

}
