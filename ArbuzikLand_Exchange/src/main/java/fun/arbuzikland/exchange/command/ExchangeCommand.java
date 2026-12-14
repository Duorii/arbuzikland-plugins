package fun.arbuzikland.exchange.command;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.gui.BrowseMenu;
import fun.arbuzikland.exchange.gui.CreateMenu;
import fun.arbuzikland.exchange.gui.MyOrdersMenu;
import fun.arbuzikland.exchange.model.Order;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /exchange (/биржа, /echange, /обмен) — открыть биржу.
 * /exchange мои — мои заявки; /exchange создать — новая заявка.
 * /exchange админ перезагрузить | снять &lt;номер&gt; — для админов.
 */
public final class ExchangeCommand implements CommandExecutor, TabCompleter {

    private final ArbuzikExchange plugin;

    public ExchangeCommand(ArbuzikExchange plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("админ") || sub.equals("admin")) {
            return admin(sender, args);
        }
        if (!(sender instanceof Player p)) {
            plugin.send(sender, "<#FF6B6B>Биржа открывается только в игре.");
            return true;
        }
        if (!p.hasPermission("arbuzik.exchange.use")) {
            plugin.send(p, "<#FF6B6B>Тебе пока нельзя на биржу.");
            return true;
        }
        switch (sub) {
            case "", "открыть", "open" -> new BrowseMenu(plugin, p).open();
            case "ломтики", "slices" -> {
                plugin.session(p).filter = fun.arbuzikland.exchange.model.Filter.SLICES;
                plugin.session(p).page = 0;
                new BrowseMenu(plugin, p).open();
            }
            case "монеты", "coins" -> {
                plugin.session(p).filter = fun.arbuzikland.exchange.model.Filter.COINS;
                plugin.session(p).page = 0;
                new BrowseMenu(plugin, p).open();
            }
            case "мои", "my" -> new MyOrdersMenu(plugin, p).open();
            case "создать", "create", "new" -> new CreateMenu(plugin, p).open();
            default -> plugin.send(p, "<#B8A6CC>Команды: <#FFC46B>/биржа</#FFC46B>, <#FFC46B>/биржа ломтики|монеты</#FFC46B>, <#FFC46B>/биржа мои</#FFC46B>, "
                    + "<#FFC46B>/биржа создать</#FFC46B>");
        }
        return true;
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("arbuzik.exchange.admin")) {
            plugin.send(sender, "<#FF6B6B>Это только для админов.");
            return true;
        }
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (what) {
            case "перезагрузить", "reload" -> {
                plugin.reloadSettings();
                plugin.send(sender, "<#5FD08A>Настройки биржи перечитаны.");
            }
            case "снять", "cancel" -> {
                if (args.length < 3 || !(sender instanceof Player p)) {
                    plugin.send(sender, "<#FFC46B>/биржа админ снять <номер> — в игре (или Q по заявке в меню).");
                    return true;
                }
                try {
                    plugin.service().cancel(p, Long.parseLong(args[2]), true);
                } catch (NumberFormatException e) {
                    plugin.send(sender, "<#FF6B6B>Номер заявки — число.");
                }
            }
            case "список", "list" -> {
                List<Order> all = new ArrayList<>();
                for (fun.arbuzikland.exchange.model.Filter f : fun.arbuzikland.exchange.model.Filter.values()) {
                    all.addAll(plugin.service().browse(f, fun.arbuzikland.exchange.model.SortMode.NEWEST));
                }
                plugin.send(sender, "<#B8A6CC>Заявок: " + all.size());
                for (Order o : all.subList(0, Math.min(20, all.size()))) {
                    plugin.send(sender, "<#7C6C90>#" + o.id() + " <#FFC46B>" + o.ownerName() + "</#FFC46B> "
                            + o.side().name() + " " + o.remaining() + "/" + o.amount() + " × " + o.rate());
                }
            }
            default -> plugin.send(sender, "<#FFC46B>/биржа админ перезагрузить | снять <номер> | список");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("ломтики", "монеты", "мои", "создать")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
            if (sender.hasPermission("arbuzik.exchange.admin") && "админ".startsWith(args[0].toLowerCase(Locale.ROOT))) {
                out.add("админ");
            }
        } else if (args.length == 2 && sender.hasPermission("arbuzik.exchange.admin")
                && (args[0].equalsIgnoreCase("админ") || args[0].equalsIgnoreCase("admin"))) {
            for (String s : List.of("перезагрузить", "снять", "список")) {
                if (s.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
