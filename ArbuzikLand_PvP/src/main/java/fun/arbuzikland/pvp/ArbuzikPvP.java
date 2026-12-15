package fun.arbuzikland.pvp;

import fun.arbuzikland.pvp.core.CoreLink;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

/**
 * ArbuzikLand_PvP: личный PvP-режим (/pvp on|off), защита новичков, режим боя с запретом команд
 * и отсчётом сверху, отталкивание от мирных зон в бою и «тело» сбежавшего из боя.
 */
public final class ArbuzikPvP extends JavaPlugin implements TabCompleter {
    private Settings settings;
    private Storage storage;
    private PvpService pvp;
    private CombatManager combat;
    private BodyManager bodies;
    private DamageListener damage;
    private RegionGuard guard;
    private Regions regions = Regions.NONE;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.load(getConfig());
        storage = new Storage(getLogger());
        try {
            getDataFolder().mkdirs();
            storage.open(new File(getDataFolder(), "pvp.db"));
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Не удалось открыть pvp.db — плагин выключен.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            try {
                regions = new WorldGuardRegions();
                getLogger().info("WorldGuard найден: мирные зоны (pvp: deny) учитываются.");
            } catch (Throwable t) {
                getLogger().log(Level.WARNING, "WorldGuard есть, но подключиться к нему не вышло — мирные зоны не учитываются.", t);
            }
        } else {
            getLogger().warning("WorldGuard не найден: отталкивание от мирных зон работать не будет.");
        }
        pvp = new PvpService(this);
        combat = new CombatManager(this);
        bodies = new BodyManager(this);
        damage = new DamageListener(this);
        guard = new RegionGuard(this);
        var pm = getServer().getPluginManager();
        pm.registerEvents(pvp, this);
        pm.registerEvents(combat, this);
        pm.registerEvents(bodies, this);
        pm.registerEvents(damage, this);
        pm.registerEvents(guard, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, CombatManager.CHANNEL);

        var cmd = getCommand("pvp");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        CoreLink.init(this);
        // игроки, которые уже в сети (запуск плагина на ходу)
        for (Player p : Bukkit.getOnlinePlayers()) pvp.get(p);

        bodies.load();
        Bukkit.getScheduler().runTaskTimer(this, combat::tick, 4, 4);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            pvp.tickSecond();
            bodies.tickSecond();
        }, 20, 20);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            pvp.saveAll();
            damage.cleanup();
            guard.cleanup();
        }, 20 * 60, 20 * 60);
        if (settings.debug()) {
            Bukkit.getScheduler().runTask(this, () -> {
                for (var l : org.bukkit.event.entity.EntityDamageByEntityEvent.getHandlerList().getRegisteredListeners()) {
                    getLogger().info("[debug] урон слушают: " + l.getPlugin().getName() + " " + l.getPriority() + " " + l.getListener().getClass().getSimpleName());
                }
            });
        }
        getLogger().info("Арбузный PvP готов: защита новичка " + settings.protectionMs() / 60000 + " мин, бой "
                + settings.combatMs() / 1000 + " с, тело " + settings.bodyMs() / 1000 + " с.");
    }

    @Override
    public void onDisable() {
        if (combat != null) combat.clear();
        if (bodies != null) bodies.unload();
        if (pvp != null) pvp.saveAll();
        if (storage != null) storage.close();
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    public Settings settings() { return settings; }
    public Storage storage() { return storage; }
    public PvpService pvp() { return pvp; }
    public CombatManager combat() { return combat; }
    public BodyManager bodies() { return bodies; }
    public Regions regions() { return regions; }

    // ================================================================= /pvp

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("admin") || sub.equals("reload")) {
            admin(sender, args);
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("/pvp admin <ник> on|off|protect <мин>|untag   ·   /pvp reload   ·   /pvp admin bodies");
            return true;
        }
        switch (sub) {
            case "on", "вкл", "1" -> pvp.toggle(p, true);
            case "off", "выкл", "0" -> pvp.toggle(p, false);
            default -> pvp.status(p);
        }
        return true;
    }

    private void admin(CommandSender s, String[] args) {
        if (!s.hasPermission("arbuzik.pvp.admin")) {
            Text.send(s, "<bad>Нет прав.</bad>");
            return;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            settings = Settings.load(getConfig());
            Text.send(s, "Настройки перечитаны.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("bodies")) {
            List<String> list = bodies.describe();
            Text.send(s, "Тел на сервере: <lamp>" + list.size() + "</lamp>");
            for (String line : list) s.sendMessage(Text.mm("<muted> · <l>", Placeholder.unparsed("l", line)));
            return;
        }
        if (args.length < 3) {
            Text.send(s, "<lamp>/pvp admin <ник> on|off|protect <мин>|untag</lamp>, <lamp>/pvp admin bodies</lamp>, <lamp>/pvp reload</lamp>");
            return;
        }
        PlayerData d = pvp.adminData(args[1]);
        if (d == null) {
            Text.send(s, "<bad>Игрок не найден.</bad>");
            return;
        }
        Player online = Bukkit.getPlayer(d.id);
        boolean before = d.canFight();
        switch (args[2].toLowerCase(Locale.ROOT)) {
            case "on" -> { d.pvp = true; d.protectLeftMs = 0; }
            case "off" -> d.pvp = false;
            case "protect" -> {
                long min = args.length >= 4 ? parse(args[3]) : settings.protectionMs() / 60000;
                d.protectLeftMs = Math.max(0, min) * 60_000L;
            }
            case "untag" -> {
                if (online != null) combat.untag(online, true);
            }
            default -> {
                Text.send(s, "<bad>Не понял действие.</bad>");
                return;
            }
        }
        boolean fightBefore = before;
        storage.savePlayer(d);
        storage.event(d.id, d.name, "admin_" + args[2].toLowerCase(Locale.ROOT), s.getName());
        if (fightBefore != d.canFight()) CoreLink.pvpToggled(d.id, d.canFight(), "ADMIN");
        Text.send(s, "<cream><n></cream>: PvP <p>, защита <t>.",
                Placeholder.unparsed("n", d.name),
                Placeholder.parsed("p", d.pvp ? "<melon>вкл</melon>" : "<rind>выкл</rind>"),
                Placeholder.unparsed("t", d.isProtected() ? Text.duration(d.protectLeftMs) : "нет"));
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("on");
            out.add("off");
            if (sender.hasPermission("arbuzik.pvp.admin")) {
                out.add("admin");
                out.add("reload");
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("admin")) {
            out.add("bodies");
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin")) {
            out.addAll(List.of("on", "off", "protect", "untag"));
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
