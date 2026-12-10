package fun.arbuzikland.hud.friends;

import fun.arbuzikland.hud.ArbuzikHud;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /друзья [добавить|принять|отклонить|удалить <ник>] */
public final class FriendCommand implements TabExecutor {

    private final ArbuzikHud plugin;

    public FriendCommand(ArbuzikHud plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Друзья есть только у игроков.");
            return true;
        }
        FriendService f = plugin.friends();
        if (args.length == 0) {
            f.list(p);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length < 2) {
            plugin.messages().sendList(p, "friend-help");
            return true;
        }
        String name = args[1];
        switch (sub) {
            case "добавить", "add" -> f.add(p, name);
            case "принять", "accept" -> f.accept(p, name);
            case "отклонить", "deny" -> f.deny(p, name);
            case "удалить", "remove" -> f.remove(p, name);
            default -> plugin.messages().sendList(p, "friend-help");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("добавить", "принять", "отклонить", "удалить"));
        } else if (args.length == 2 && sender instanceof Player p) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("удалить") || sub.equals("remove")) {
                plugin.friends().friendsOf(p.getUniqueId()).forEach(fr -> out.add(fr.name()));
            } else if (sub.equals("принять") || sub.equals("отклонить") || sub.equals("accept") || sub.equals("deny")) {
                out.addAll(plugin.friends().incoming(p.getUniqueId()));
            } else {
                Bukkit.getOnlinePlayers().forEach(o -> {
                    if (!o.equals(p)) {
                        out.add(o.getName());
                    }
                });
            }
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
