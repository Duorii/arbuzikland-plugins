package fun.arbuzikland.hud.slices;

import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.util.Messages;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Обёртка над PlayerPoints с арбузными сообщениями.
 * /ломтики                          — свой баланс
 * /ломтики <ник>                    — баланс игрока (arbuzik.slices.others)
 * /ломтики передать <ник> <кол-во>  — перевод другу (arbuzik.slices.pay)
 * /ломтики топ                      — топ-10
 * /ломтики дать|забрать|установить <ник> <кол-во> [причина] — админам и консоли (сайт через RCON)
 */
public final class SlicesCommand implements TabExecutor {

    private static final List<String> GIVE = List.of("дать", "give", "add");
    private static final List<String> TAKE = List.of("забрать", "take", "remove");
    private static final List<String> SET = List.of("установить", "set");
    private static final List<String> PAY = List.of("передать", "pay");
    private static final List<String> TOP = List.of("топ", "top");
    private static final List<String> HELP = List.of("помощь", "help");

    private final ArbuzikHud plugin;
    private final Messages msg;

    public SlicesCommand(ArbuzikHud plugin) {
        this.plugin = plugin;
        this.msg = plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.slices().available()) {
            msg.send(sender, "slices-unavailable");
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player p) {
                if (!p.hasPermission("arbuzik.slices.use")) {
                    msg.send(p, "no-permission");
                    return true;
                }
                async(() -> plugin.slices().look(p.getUniqueId())).thenAccept(b -> sync(() ->
                        msg.send(p, "balance-self", amount(b))));
            } else {
                help(sender);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (HELP.contains(sub)) {
            help(sender);
        } else if (TOP.contains(sub)) {
            top(sender);
        } else if (PAY.contains(sub)) {
            pay(sender, args);
        } else if (GIVE.contains(sub) || TAKE.contains(sub) || SET.contains(sub)) {
            admin(sender, sub, args);
        } else {
            other(sender, args[0]);
        }
        return true;
    }

    private void help(CommandSender sender) {
        msg.sendList(sender, "slices-help");
        if (sender.hasPermission("arbuzik.slices.admin")) {
            msg.sendList(sender, "slices-admin-help");
        }
    }

    private void top(CommandSender sender) {
        async(() -> plugin.slices().top(10)).thenAccept(list -> sync(() -> {
            sender.sendMessage(Messages.MM.deserialize("<#ff4d6d><b>Топ по ломтикам</b>"));
            int i = 1;
            for (SlicesHook.TopEntry e : list) {
                sender.sendMessage(Messages.MM.deserialize(
                        "<gray><place>.</gray> <white><name></white> <dark_gray>—</dark_gray> <#ff4d6d><amount>",
                        Placeholder.unparsed("place", String.valueOf(i++)),
                        Placeholder.unparsed("name", e.name()),
                        Placeholder.unparsed("amount", Messages.number(e.amount()))));
            }
            if (list.isEmpty()) {
                sender.sendMessage(Messages.MM.deserialize("<gray>Пока пусто. Арбузы ещё зреют!"));
            }
        })).exceptionally(err(sender));
    }

    private void other(CommandSender sender, String name) {
        if (!sender.hasPermission("arbuzik.slices.others")) {
            help(sender);
            return;
        }
        OfflinePlayer target = resolve(sender, name);
        if (target == null) {
            return;
        }
        async(() -> plugin.slices().look(target.getUniqueId())).thenAccept(b -> sync(() ->
                msg.send(sender, "balance-other", amount(b), targetTag(target)))).exceptionally(err(sender));
    }

    private void pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player from)) {
            sender.sendMessage("Передавать ломтики может только игрок.");
            return;
        }
        if (!from.hasPermission("arbuzik.slices.pay")) {
            msg.send(from, "no-permission");
            return;
        }
        if (!plugin.getConfig().getBoolean("slices.allow-pay", true)) {
            msg.send(from, "pay-disabled");
            return;
        }
        if (args.length < 3) {
            msg.sendList(from, "slices-help");
            return;
        }
        OfflinePlayer to = resolve(from, args[1]);
        if (to == null) {
            return;
        }
        if (to.getUniqueId().equals(from.getUniqueId())) {
            msg.send(from, "pay-self");
            return;
        }
        long n = parse(from, args[2]);
        if (n <= 0) {
            return;
        }
        int amt = (int) n;
        async(() -> plugin.slices().pay(from.getUniqueId(), to.getUniqueId(), amt)
                ? -1L : plugin.slices().look(from.getUniqueId())).thenAccept(left -> sync(() -> {
            if (left >= 0) {
                msg.send(from, "not-enough", amount(left));
                return;
            }
            msg.send(from, "pay-sent", amount(n), targetTag(to));
            Player online = to.getPlayer();
            if (online != null) {
                msg.send(online, "pay-received", amount(n), Placeholder.unparsed("from", from.getName()));
                online.playSound(Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.PLAYER, 1f, 1.2f));
            }
        })).exceptionally(err(from));
    }

    private void admin(CommandSender sender, String sub, String[] args) {
        if (!sender.hasPermission("arbuzik.slices.admin")) {
            msg.send(sender, "no-permission");
            return;
        }
        if (args.length < 3) {
            msg.sendList(sender, "slices-admin-help");
            return;
        }
        OfflinePlayer target = resolve(sender, args[1]);
        if (target == null) {
            return;
        }
        long n = SET.contains(sub) ? parseNonNegative(sender, args[2]) : parse(sender, args[2]);
        if (n < 0 || (n == 0 && !SET.contains(sub))) {
            return;
        }
        String reason = args.length > 3 ? String.join(" ", Arrays.copyOfRange(args, 3, args.length)) : null;

        java.util.UUID id = target.getUniqueId();
        int amt = (int) n;
        String doneKey = GIVE.contains(sub) ? "give-done" : TAKE.contains(sub) ? "take-done" : "set-done";
        CompletableFuture<long[]> f = async(() -> {
            boolean ok;
            if (GIVE.contains(sub)) {
                ok = plugin.slices().give(id, amt);
            } else if (TAKE.contains(sub)) {
                ok = plugin.slices().take(id, amt);
            } else {
                ok = plugin.slices().set(id, amt);
            }
            return new long[]{ok ? 1 : 0, plugin.slices().look(id)};
        });

        f.thenAccept(r -> sync(() -> {
            if (r[0] == 0) {
                msg.send(sender, "not-enough", amount(r[1]));
                return;
            }
            long balance = r[1];
            msg.send(sender, doneKey, amount(n), targetTag(target),
                    Placeholder.unparsed("balance", Messages.number(balance)));
            plugin.getLogger().info("Ломтики: " + sender.getName() + " " + sub + " " + target.getName()
                    + " " + n + " → " + balance + (reason == null ? "" : " (" + reason + ")"));
            Player online = target.getPlayer();
            if (online != null && GIVE.contains(sub)) {
                msg.send(online, "received", amount(n));
                online.playSound(Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 0.8f, 1.4f));
            } else if (online != null && TAKE.contains(sub)) {
                msg.send(online, "taken", amount(n));
            }
        })).exceptionally(err(sender));
    }

    private OfflinePlayer resolve(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached == null || (!cached.hasPlayedBefore() && !cached.isOnline())) {
            msg.send(sender, "player-unknown", Placeholder.unparsed("target", name));
            return null;
        }
        return cached;
    }

    private long parse(CommandSender sender, String raw) {
        try {
            long n = Long.parseLong(raw);
            if (n > 0 && n <= Integer.MAX_VALUE) {
                return n;
            }
        } catch (NumberFormatException ignored) {
            // ниже
        }
        msg.send(sender, "bad-amount");
        return -1;
    }

    private long parseNonNegative(CommandSender sender, String raw) {
        try {
            long n = Long.parseLong(raw);
            if (n >= 0 && n <= Integer.MAX_VALUE) {
                return n;
            }
        } catch (NumberFormatException ignored) {
            // ниже
        }
        msg.send(sender, "bad-amount");
        return -1;
    }

    private static TagResolver amount(long n) {
        return TagResolver.resolver(
                Placeholder.unparsed("amount", Messages.number(n)),
                Placeholder.unparsed("word", Messages.slicesWord(n)));
    }

    private static TagResolver targetTag(OfflinePlayer p) {
        String n = p.getName();
        return Placeholder.unparsed("target", n == null ? "?" : n);
    }

    private <T> CompletableFuture<T> async(Supplier<T> task) {
        CompletableFuture<T> f = new CompletableFuture<>();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                f.complete(task.get());
            } catch (Throwable t) {
                plugin.getLogger().warning("PlayerPoints: " + t);
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    private void sync(Runnable r) {
        if (Bukkit.isPrimaryThread()) {
            r.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, r);
        }
    }

    private <T> java.util.function.Function<Throwable, T> err(CommandSender sender) {
        return t -> {
            sync(() -> msg.send(sender, "error"));
            return null;
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("передать");
            out.add("топ");
            out.add("помощь");
            if (sender.hasPermission("arbuzik.slices.admin")) {
                out.add("дать");
                out.add("забрать");
                out.add("установить");
            }
            if (sender.hasPermission("arbuzik.slices.others")) {
                Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (PAY.contains(sub) || GIVE.contains(sub) || TAKE.contains(sub) || SET.contains(sub)) {
                Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            }
        } else if (args.length == 3) {
            out.addAll(List.of("1", "10", "100"));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
