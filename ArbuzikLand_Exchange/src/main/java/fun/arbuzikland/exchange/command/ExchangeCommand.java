package fun.arbuzikland.exchange.command;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.gui.BrowseMenu;
import fun.arbuzikland.exchange.gui.CreateMenu;
import fun.arbuzikland.exchange.gui.MyOrdersMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /биржа [создать|мои], админ: /биржа перезагрузить. */
public final class ExchangeCommand implements CommandExecutor, TabCompleter {

    private final ArbuzikExchange plugin;

    public ExchangeCommand(ArbuzikExchange plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload") || sub.equals("перезагрузить")) {
            if (!sender.hasPermission("arbuzik.exchange.admin")) {
                plugin.send(sender, "<#FF6B6B>Это только для админов.");
                return true;
            }
            plugin.reloadSettings();
            plugin.send(sender, "<#5FD08A>Настройки биржи перечитаны.");
            return true;
        }
        if (!(sender instanceof Player p)) {
            plugin.send(sender, "<#FFC46B>Биржа открывается у игрока: /exchange");
            return true;
        }
        switch (sub) {
            case "создать", "create", "new" -> new CreateMenu(plugin, p).open();
            case "мои", "my" -> new MyOrdersMenu(plugin, p).open();
            default -> new BrowseMenu(plugin, p).open();
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            List<String> opts = new ArrayList<>(List.of("создать", "мои"));
            if (s.hasPermission("arbuzik.exchange.admin")) {
                opts.add("перезагрузить");
            }
            for (String o : opts) {
                if (o.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(o);
                }
            }
        }
        return out;
    }
}
