package fun.arbuzikland.auction.command;

import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.gui.BrowseMenu;
import fun.arbuzikland.auction.gui.ChatPrompt;
import fun.arbuzikland.auction.gui.MyLotsMenu;
import fun.arbuzikland.auction.gui.SellMenu;
import fun.arbuzikland.auction.gui.StorageMenu;
import fun.arbuzikland.auction.service.Inventories;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * /аукцион — открыть; /аукцион продать &lt;цена&gt; [кол-во|всё]; /аукцион мои; /аукцион просроченные;
 * /аукцион админ перезагрузить|вайп подтвердить.
 */
public final class AuctionCommand implements TabExecutor {

    private static final Set<String> SELL = Set.of("продать", "sell", "выставить");
    private static final Set<String> MY = Set.of("мои", "my", "товары");
    private static final Set<String> EXPIRED = Set.of("просроченные", "expired", "склад", "забрать");
    private static final Set<String> ADMIN = Set.of("админ", "admin");

    private final ArbuzikAuction plugin;

    public AuctionCommand(ArbuzikAuction plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String [] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub)) {
            return admin(sender, args);
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Аукцион открывается только в игре. Для консоли: /" + label + " админ перезагрузить|вайп");
            return true;
        }
        if (!p.hasPermission("arbuzik.auction.use")) {
            plugin.send(p, "<#FF6B6B>Аукцион тебе пока недоступен.");
            return true;
        }
        if (sub.isEmpty()) {
            new BrowseMenu(plugin, p).open();
        } else if (MY.contains(sub)) {
            new MyLotsMenu(plugin, p).open();
        } else if (EXPIRED.contains(sub)) {
            new StorageMenu(plugin, p).open();
        } else if (SELL.contains(sub)) {
            if (args.length < 2) {
                new SellMenu(plugin, p).open();
                return true;
            }
            quickSell(p, args);
        } else {
            plugin.send(p, "<#FFF1E2>/" + label + " <#7C6C90>— открыть аукцион");
            plugin.send(p, "<#FFF1E2>/" + label + " продать <цена за 1 шт.> [кол-во|всё] <#7C6C90>— выставить предмет из руки");
            plugin.send(p, "<#FFF1E2>/" + label + " мои <#7C6C90>— мои товары, <#FFF1E2>/" + label + " просроченные <#7C6C90>— забрать непроданное");
        }
        return true;
    }

    private void quickSell(Player p, String[] args) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            plugin.send(p, "<#FFC46B>Возьми предмет в руку и повтори команду.");
            return;
        }
        Long price = ChatPrompt.parseNumber(args[1]);
        if (price == null || price < 1) {
            plugin.send(p, "<#FF6B6B>Цена должна быть числом, например 150 или 2к.");
            return;
        }
        int amount = hand.getAmount();
        if (args.length >= 3) {
            String a = args[2].toLowerCase(Locale.ROOT);
            if (a.equals("всё") || a.equals("все") || a.equals("all")) {
                amount = Inventories.count(p, hand);
            } else {
                Long v = ChatPrompt.parseNumber(a);
                if (v == null || v < 1) {
                    plugin.send(p, "<#FF6B6B>Количество должно быть числом или «всё».");
                    return;
                }
                amount = (int) Math.min(Integer.MAX_VALUE, v);
            }
        }
        plugin.session(p).lastPrice = price;
        plugin.service().sell(p, hand.asOne(), amount, price);
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("arbuzik.auction.admin")) {
            plugin.send(sender, "<#FF6B6B>Нет прав.");
            return true;
        }
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (what) {
            case "перезагрузить", "reload" -> {
                plugin.reloadSettings();
                plugin.send(sender, "<#5FD08A>Настройки аукциона перечитаны.");
            }
            case "вайп", "wipe" -> {
                if (args.length < 3 || !(args[2].equalsIgnoreCase("подтвердить") || args[2].equalsIgnoreCase("confirm"))) {
                    plugin.send(sender, "<#FFC46B>Это удалит ВСЕ лоты и «Просроченные» у всех игроков. "
                            + "Если точно: <#FFF1E2>/аукцион админ вайп подтвердить");
                    return true;
                }
                plugin.service().wipe();
                plugin.send(sender, "<#5FD08A>Аукцион очищен. Новый сезон — новый прилавок!");
            }
            default -> plugin.send(sender, "<#FFF1E2>/аукцион админ перезагрузить|вайп подтвердить "
                    + "<#7C6C90>(снять чужой лот: Shift+ПКМ по нему в меню)");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String [] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("продать", "мои", "просроченные"));
            if (sender.hasPermission("arbuzik.auction.admin")) {
                out.add("админ");
            }
        } else if (args.length == 2 && ADMIN.contains(args[0].toLowerCase(Locale.ROOT))) {
            out.addAll(List.of("перезагрузить", "вайп"));
        } else if (args.length == 2 && SELL.contains(args[0].toLowerCase(Locale.ROOT))) {
            out.add("<цена>");
        } else if (args.length == 3 && SELL.contains(args[0].toLowerCase(Locale.ROOT))) {
            out.addAll(List.of("всё", "64"));
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
