package fun.arbuzikland.ranks.command;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.util.Rank;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /grant &lt;ник&gt; — Чародей дарит другу ранг (по умолчанию Воина на 30 дней), 2 раза в месяц. */
public final class GrantCommand implements CommandExecutor, TabCompleter {

    private final ArbuzikRanks plugin;

    public GrantCommand(ArbuzikRanks plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            plugin.send(sender, "<#FFC46B>Подарки дарят игроки. Консоли — ranks give.");
            return true;
        }
        if (args.length < 1) {
            Rank gift = plugin.settings().rank(plugin.settings().grantRank());
            String name = gift == null ? "ранг" : "<" + gift.hex() + ">" + gift.name() + "</" + gift.hex() + ">";
            plugin.send(p, "<#FFC46B>Так: <#FFF1E2>/grant <ник></#FFF1E2> — подарить другу " + name + " на "
                    + plugin.settings().grantDays() + " дней.");
            return true;
        }
        plugin.service().grant(p, args[0]);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            Bukkit.getOnlinePlayers().forEach(p -> {
                if (!p.equals(s) && p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(p.getName());
                }
            });
        }
        return out;
    }
}
