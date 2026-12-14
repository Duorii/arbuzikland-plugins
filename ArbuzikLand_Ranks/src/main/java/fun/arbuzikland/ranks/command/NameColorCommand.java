package fun.arbuzikland.ranks.command;

import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.gui.ColorMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** /цвет — меню цвета ника (с ранга Воин). */
public final class NameColorCommand implements CommandExecutor, TabCompleter {

    private final ArbuzikRanks plugin;

    public NameColorCommand(ArbuzikRanks plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p) {
            new ColorMenu(plugin, p).open();
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command command, String label, String[] args) {
        return List.of();
    }
}
