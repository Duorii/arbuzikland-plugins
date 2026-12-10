package fun.arbuzikland.hud.hud;

import fun.arbuzikland.hud.ArbuzikHud;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /худ скорборд — спрятать/показать скорборд; /худ перезагрузить — перечитать конфиг. */
public final class HudCommand implements TabExecutor {

    private final ArbuzikHud plugin;

    public HudCommand(ArbuzikHud plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "скорборд", "scoreboard", "sb" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Только для игроков.");
                    return true;
                }
                if (!p.hasPermission("arbuzik.hud.toggle")) {
                    plugin.messages().send(p, "no-permission");
                    return true;
                }
                boolean visible = plugin.hud().toggleSidebar(p);
                plugin.messages().send(p, visible ? "sidebar-on" : "sidebar-off");
            }
            case "перезагрузить", "reload" -> {
                if (!sender.hasPermission("arbuzik.hud.reload")) {
                    plugin.messages().send(sender, "no-permission");
                    return true;
                }
                plugin.reload();
                plugin.messages().send(sender, "reloaded");
            }
            default -> plugin.messages().sendList(sender, "hud-help");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("скорборд");
            if (sender.hasPermission("arbuzik.hud.reload")) {
                out.add("перезагрузить");
            }
            String last = args[0].toLowerCase(Locale.ROOT);
            out.removeIf(s -> !s.startsWith(last));
        }
        return out;
    }
}
