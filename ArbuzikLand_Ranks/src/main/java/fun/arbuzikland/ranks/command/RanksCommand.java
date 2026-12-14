package fun.arbuzikland.ranks.command;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.RankService;
import fun.arbuzikland.ranks.gui.RanksMenu;
import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /ранги — меню привилегий. Для админа и консоли (сайт выдаёт ранги через RCON):
 * <pre>
 * ranks give &lt;ник&gt; &lt;ранг&gt; [дней]   выдать или продлить (срок прибавляется)
 * ranks take &lt;ник&gt; &lt;ранг&gt;          забрать
 * ranks info &lt;ник&gt;                  ранг и срок
 * ranks reload                       перечитать config.yml
 * </pre>
 * Русские синонимы: выдать, забрать, инфо, перезагрузить.
 */
public final class RanksCommand implements CommandExecutor, TabCompleter {

    private final ArbuzikRanks plugin;

    public RanksCommand(ArbuzikRanks plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) {
                new RanksMenu(plugin, p).open();
            } else {
                help(sender);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!sender.hasPermission("arbuzik.ranks.admin")) {
            if (sender instanceof Player p) {
                new RanksMenu(plugin, p).open();
            }
            return true;
        }
        switch (sub) {
            case "give", "выдать" -> give(sender, args);
            case "take", "забрать" -> take(sender, args);
            case "info", "инфо" -> info(sender, args);
            case "reload", "перезагрузить" -> {
                plugin.reloadSettings();
                plugin.send(sender, "<#5FD08A>Настройки рангов перечитаны.");
            }
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender s) {
        plugin.send(s, "<#FFC46B>Команды рангов:");
        s.sendMessage(Text.mm("<#7C6C90> • <#FFF1E2>ranks give <ник> <ранг> [дней]</#FFF1E2> — выдать или продлить"));
        s.sendMessage(Text.mm("<#7C6C90> • <#FFF1E2>ranks take <ник> <ранг></#FFF1E2> — забрать"));
        s.sendMessage(Text.mm("<#7C6C90> • <#FFF1E2>ranks info <ник></#FFF1E2> — ранг и срок"));
        s.sendMessage(Text.mm("<#7C6C90> • <#FFF1E2>ranks reload</#FFF1E2> — перечитать config.yml"));
    }

    private void give(CommandSender s, String[] args) {
        if (args.length < 3) {
            plugin.send(s, "<#FFC46B>Так: <#FFF1E2>ranks give <ник> <ранг> [дней]");
            return;
        }
        Rank r = plugin.settings().rank(args[2]);
        if (r == null || r.isDefault()) {
            plugin.send(s, "<#FF6B6B>Нет такого ранга: " + args[2] + ". Есть: " + names());
            return;
        }
        int days = plugin.settings().durationDays();
        if (args.length >= 4) {
            try {
                days = Integer.parseInt(args[3]);
            } catch (NumberFormatException e) {
                plugin.send(s, "<#FF6B6B>Дни — это число.");
                return;
            }
            if (days < 1 || days > 3650) {
                plugin.send(s, "<#FF6B6B>Дней — от 1 до 3650.");
                return;
            }
        }
        final int d = days;
        String name = args[1];
        String by = s instanceof Player p ? p.getName() : "Сайт";
        plugin.service().give(name, r, d, s instanceof Player ? "admin" : "site", by).thenAccept(res -> {
            switch (res) {
                case OK -> plugin.send(s, "<#5FD08A>Выдано: " + name + " — <" + r.hex() + ">" + r.name() + "</" + r.hex() + "> на " + d + " дн.");
                case UNKNOWN_PLAYER -> plugin.send(s, "<#FF6B6B>Игрок " + name + " ни разу не заходил на сервер.");
                case NOT_FOR_SALE -> plugin.send(s, "<#FF6B6B>Этот ранг выдать нельзя.");
                case FAILED -> plugin.send(s, "<#FF6B6B>LuckPerms не смог выдать ранг, подробности в консоли.");
            }
        });
    }

    private void take(CommandSender s, String[] args) {
        if (args.length < 3) {
            plugin.send(s, "<#FFC46B>Так: <#FFF1E2>ranks take <ник> <ранг>");
            return;
        }
        Rank r = plugin.settings().rank(args[2]);
        if (r == null || r.isDefault()) {
            plugin.send(s, "<#FF6B6B>Нет такого ранга: " + args[2]);
            return;
        }
        plugin.service().take(args[1], r).thenAccept(ok -> plugin.send(s, ok
                ? "<#5FD08A>Ранг " + r.name() + " у " + args[1] + " снят."
                : "<#FF6B6B>Не получилось: игрока нет в базе LuckPerms."));
    }

    private void info(CommandSender s, String[] args) {
        if (args.length < 2) {
            plugin.send(s, "<#FFC46B>Так: <#FFF1E2>ranks info <ник>");
            return;
        }
        RankService svc = plugin.service();
        svc.resolve(args[1]).thenCompose(uuid -> uuid == null
                        ? java.util.concurrent.CompletableFuture.completedFuture(null)
                        : svc.luck().heldAsync(uuid, plugin.settings()))
                .whenComplete((h, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (h == null || h.rank() == null) {
                        plugin.send(s, "<#FF6B6B>Игрок " + args[1] + " не найден.");
                        return;
                    }
                    Rank r = h.rank();
                    plugin.send(s, "<#FFF1E2>" + args[1] + "</#FFF1E2>: <" + r.hex() + ">" + r.name() + "</" + r.hex() + ">"
                            + (r.isDefault() ? "" : ", осталось " + svc.until(h.until())));
                }));
    }

    private String names() {
        List<String> out = new ArrayList<>();
        for (Rank r : plugin.settings().ranks()) {
            if (!r.isDefault()) {
                out.add(r.id());
            }
        }
        return String.join(", ", out);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (!s.hasPermission("arbuzik.ranks.admin")) {
            return out;
        }
        if (args.length == 1) {
            for (String o : List.of("give", "take", "info", "reload")) {
                if (o.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(o);
                }
            }
        } else if (args.length == 2) {
            Bukkit.getOnlinePlayers().forEach(p -> {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(p.getName());
                }
            });
        } else if (args.length == 3 && !args[0].toLowerCase(Locale.ROOT).startsWith("info")) {
            for (Rank r : plugin.settings().ranks()) {
                if (!r.isDefault() && r.id().startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    out.add(r.id());
                }
            }
        } else if (args.length == 4) {
            out.add(String.valueOf(plugin.settings().durationDays()));
        }
        return out;
    }
}
