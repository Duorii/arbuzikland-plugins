package fun.arbuzikland.fishing.command;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.fish.FishItems;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.gui.CollectionMenu;
import fun.arbuzikland.fishing.gui.MainMenu;
import fun.arbuzikland.fishing.gui.RecordsMenu;
import fun.arbuzikland.fishing.gui.RodMenu;
import fun.arbuzikland.fishing.gui.SellMenu;
import fun.arbuzikland.fishing.gui.ShopMenu;
import fun.arbuzikland.fishing.gui.SkillsMenu;
import fun.arbuzikland.fishing.gui.TournamentMenu;
import fun.arbuzikland.fishing.listener.DungeonLoot;
import fun.arbuzikland.fishing.model.FishType;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** /рыбалка — меню и разделы; /рыбалка админ … — выдача, турниры, перезагрузка, вайп. */
public final class FishingCommand implements TabExecutor {

    private static final List<String> SUBS = List.of("удочка", "лавка", "продать", "навыки", "коллекция", "рекорды", "турнир");
    private static final List<String> ADMIN = List.of("перезагрузить", "турнир", "рыба", "снасть", "книга", "данж", "опыт", "вайп");

    private final ArbuzikFishing plugin;

    private FishingCommand(ArbuzikFishing plugin) {
        this.plugin = plugin;
    }

    public static void register(ArbuzikFishing plugin) {
        PluginCommand cmd = plugin.getCommand("fishing");
        if (cmd != null) {
            FishingCommand c = new FishingCommand(plugin);
            cmd.setExecutor(c);
            cmd.setTabCompleter(c);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && (args[0].equalsIgnoreCase("админ") || args[0].equalsIgnoreCase("admin"))) {
            if (!sender.hasPermission("arbuzik.fishing.admin")) {
                sender.sendMessage(Text.line("Это только для админов.", Text.BAD));
                return true;
            }
            admin(sender, args);
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Только для игроков. Админ-команды: /рыбалка админ ...");
            return true;
        }
        if (!p.hasPermission("arbuzik.fishing.use")) {
            p.sendMessage(Text.line("Рыбалка сейчас недоступна.", Text.BAD));
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> new MainMenu(plugin, p).open();
            case "удочка", "rod" -> {
                if (!RodData.isRod(p.getInventory().getItemInMainHand())) {
                    p.sendMessage(Text.line("Возьми удочку в руку.", Text.BAD));
                } else {
                    new RodMenu(plugin, p).open();
                }
            }
            case "лавка", "shop" -> new ShopMenu(plugin, p).open();
            case "продать", "sell" -> {
                if (args.length > 1 && (args[1].equalsIgnoreCase("всё") || args[1].equalsIgnoreCase("все")
                        || args[1].equalsIgnoreCase("all"))) {
                    FishingService.Sale s = plugin.service().sell(p, null);
                    if (s.fish() == 0) {
                        p.sendMessage(Text.line("Рыбы в инвентаре нет.", Text.MUTED));
                    } else {
                        p.sendMessage(Text.line("Продано " + s.fish() + " " + Text.plural(s.fish(), "рыба", "рыбы", "рыб")
                                + " за " + Text.coins(s.coins()) + ".", Text.COIN));
                    }
                } else {
                    new SellMenu(plugin, p).open();
                }
            }
            case "навыки", "skills" -> new SkillsMenu(plugin, p).open();
            case "коллекция", "collection" -> new CollectionMenu(plugin, p, 0).open();
            case "рекорды", "top" -> new RecordsMenu(plugin, p).open();
            case "турнир", "tournament" -> new TournamentMenu(plugin, p).open();
            default -> p.sendMessage(Text.line("Есть: /рыбалка [" + String.join(" | ", SUBS) + "]", Text.MUTED));
        }
        return true;
    }

    private void admin(CommandSender s, String[] a) {
        String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "перезагрузить", "reload" -> {
                plugin.loadConfigs();
                s.sendMessage(Text.line("Рыбалка перезагружена: " + plugin.catalog().size() + " видов рыбы.", Text.RIND));
            }
            case "турнир", "tournament" -> {
                String act = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "";
                if (act.equals("старт") || act.equals("start")) {
                    int min = a.length > 3 ? parse(a[3], plugin.settings().tournament().durationMinutes())
                            : plugin.settings().tournament().durationMinutes();
                    s.sendMessage(Text.line(plugin.tournament().begin(Math.max(1, min))
                            ? "Турнир начат на " + min + " мин." : "Турнир уже идёт.", Text.RIND));
                } else if (act.equals("стоп") || act.equals("stop")) {
                    boolean pay = !(a.length > 3 && a[3].equalsIgnoreCase("без-призов"));
                    if (plugin.tournament().running()) {
                        plugin.tournament().finish(pay);
                        s.sendMessage(Text.line("Турнир остановлен" + (pay ? " с призами." : " без призов."), Text.RIND));
                    } else {
                        s.sendMessage(Text.line("Турнир не идёт.", Text.MUTED));
                    }
                } else {
                    s.sendMessage(Text.line("/рыбалка админ турнир старт [минут] | стоп [без-призов]", Text.MUTED));
                }
            }
            case "рыба", "fish" -> {
                Player p = target(s, a, 2);
                FishType f = a.length > 3 ? plugin.catalog().get(a[3].toLowerCase(Locale.ROOT)) : null;
                if (p == null || f == null) {
                    s.sendMessage(Text.line("/рыбалка админ рыба <игрок> <id из fish.yml>", Text.MUTED));
                    return;
                }
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                double len = f.minLength() + (f.maxLength() - f.minLength()) * rnd.nextDouble();
                double w = f.weightFor(len, 0);
                double frac = f.sizeFraction(w);
                CaughtFish fish = new CaughtFish(f, Math.round(len * 10) / 10.0, Math.round(w * 1000) / 1000.0,
                        Math.max(1, Math.round(f.basePrice() * (0.5 + frac))), p.getName(), System.currentTimeMillis(),
                        f.waters().iterator().next(), false);
                FishingService.give(p, FishItems.create(fish, plugin.models(), plugin.settings().tournament().zone()));
                s.sendMessage(Text.line("Выдано: " + f.name() + " → " + p.getName(), Text.RIND));
            }
            case "снасть", "gear" -> {
                Player p = target(s, a, 2);
                Gear g = a.length > 3 ? Gear.parse(a[3]) : null;
                if (p == null || g == null) {
                    s.sendMessage(Text.line("/рыбалка админ снасть <игрок> <" + keys(Gear.values()) + "> [кол-во]", Text.MUTED));
                    return;
                }
                int n = a.length > 4 ? parse(a[4], 1) : 1;
                FishingService.give(p, GearItems.gear(g, Math.max(1, Math.min(64, n)), plugin.models()));
                s.sendMessage(Text.line("Выдано: " + g.title() + " ×" + n + " → " + p.getName(), Text.RIND));
            }
            case "книга", "book" -> {
                Player p = target(s, a, 2);
                FishEnchant e = a.length > 3 ? FishEnchant.parse(a[3]) : null;
                if (p == null || e == null) {
                    s.sendMessage(Text.line("/рыбалка админ книга <игрок> <" + keys(FishEnchant.values()) + "> [уровень]", Text.MUTED));
                    return;
                }
                int lvl = Math.max(1, Math.min(e.maxLevel(), a.length > 4 ? parse(a[4], 1) : 1));
                FishingService.give(p, GearItems.book(e, lvl, plugin.models()));
                s.sendMessage(Text.line("Выдано: " + e.titled(lvl) + " → " + p.getName(), Text.RIND));
            }
            case "данж", "dungeon" -> {
                Player p = target(s, a, 2);
                if (p == null) {
                    s.sendMessage(Text.line("/рыбалка админ данж <игрок> — случайная награда данжа (для своих данжей)", Text.MUTED));
                    return;
                }
                FishingService.give(p, DungeonLoot.roll(plugin, ThreadLocalRandom.current()));
                s.sendMessage(Text.line("Награда данжа выдана " + p.getName(), Text.RIND));
            }
            case "опыт", "xp" -> {
                Player p = target(s, a, 2);
                if (p == null || a.length < 4) {
                    s.sendMessage(Text.line("/рыбалка админ опыт <игрок> <сколько>", Text.MUTED));
                    return;
                }
                Profile prof = plugin.profile(p);
                prof.xp(prof.xp() + parse(a[3], 0));
                plugin.storage().saveProfile(prof);
                s.sendMessage(Text.line(p.getName() + ": уровень " + prof.level() + ", опыт " + prof.xp(), Text.RIND));
            }
            case "вайп", "wipe" -> {
                if (a.length < 3 || !a[2].equalsIgnoreCase("подтверждаю")) {
                    s.sendMessage(Text.line("Сотрёт уровни, навыки, коллекции и рекорды ВСЕХ рыбаков. "
                            + "Журнал уловов останется. Чтобы точно: /рыбалка админ вайп подтверждаю", Text.BAD));
                    return;
                }
                plugin.wipe();
                s.sendMessage(Text.line("Прогресс рыбаков стёрт. Новый сезон!", Text.RIND));
            }
            default -> s.sendMessage(Text.line("/рыбалка админ [" + String.join(" | ", ADMIN) + "]", Text.MUTED));
        }
    }

    private static Player target(CommandSender s, String[] a, int i) {
        if (a.length <= i) {
            return null;
        }
        Player p = Bukkit.getPlayerExact(a[i]);
        if (p == null) {
            s.sendMessage(Text.line("Игрок " + a[i] + " не в сети.", Text.BAD));
        }
        return p;
    }

    private static int parse(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String keys(Enum<?>[] values) {
        List<String> l = new ArrayList<>();
        for (Enum<?> v : values) {
            l.add(v.name().toLowerCase(Locale.ROOT));
        }
        return String.join("|", l);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(SUBS);
            if (sender.hasPermission("arbuzik.fishing.admin")) {
                out.add("админ");
            }
        } else if (args[0].equalsIgnoreCase("админ") && sender.hasPermission("arbuzik.fishing.admin")) {
            if (args.length == 2) {
                out.addAll(ADMIN);
            } else if (args.length == 3) {
                switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "турнир" -> out.addAll(List.of("старт", "стоп"));
                    case "вайп" -> out.add("подтверждаю");
                    default -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                }
            } else if (args.length == 4) {
                switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "рыба" -> plugin.catalog().all().forEach(f -> out.add(f.id()));
                    case "снасть" -> {
                        for (Gear g : Gear.values()) out.add(g.key());
                    }
                    case "книга" -> {
                        for (FishEnchant e : FishEnchant.values()) out.add(e.key());
                    }
                    default -> { }
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("продать")) {
            out.add("всё");
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
