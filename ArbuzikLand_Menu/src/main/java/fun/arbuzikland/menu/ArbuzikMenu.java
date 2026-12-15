package fun.arbuzikland.menu;

import fun.arbuzikland.menu.gui.MainMenu;
import fun.arbuzikland.menu.gui.Menu;
import fun.arbuzikland.menu.gui.MenuListener;
import fun.arbuzikland.menu.gui.StatsMenu;
import fun.arbuzikland.menu.gui.WarpsMenu;
import fun.arbuzikland.menu.util.Hooks;
import fun.arbuzikland.menu.util.Settings;
import fun.arbuzikland.menu.util.Settings.Action;
import fun.arbuzikland.menu.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ArbuzikLand_Menu — арбузное меню навигации /menu. Все разделы сервера в одном рисованном окне:
 * аукцион, биржа, рыбалка, приват, PvP, привилегии, друзья, статистика, спавн, варпы и сайт.
 * Кнопки и их команды задаются в config.yml; рисунки — в моде arbuzik-client (шрифт arbuzik:menu).
 */
public final class ArbuzikMenu extends JavaPlugin implements TabExecutor {

    private Settings settings;
    private Hooks hooks;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = new Settings(getConfig(), getLogger());
        hooks = new Hooks(getLogger());
        // Vault и PlayerPoints регистрируют свои сервисы в onEnable — ищем их, когда загрузятся все
        getServer().getScheduler().runTask(this, hooks::connect);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        PluginCommand cmd = getCommand("menu");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        getLogger().info("Меню навигации готово: " + settings.buttons().size() + " кнопок, "
                + settings.warps().size() + " варпов.");
    }

    @Override
    public void onDisable() {
        // открытые окна закрываем, чтобы после перезапуска не остались «мёртвые» кнопки
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
    }

    public Settings settings() {
        return settings;
    }

    public Hooks hooks() {
        return hooks;
    }

    // ================================================================= /menu

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload") || sub.equals("перезагрузить")) {
            if (!sender.hasPermission("arbuzik.menu.admin")) {
                sender.sendMessage(Text.mm(settings.message("no-permission", "<red>Нет прав.")));
                return true;
            }
            reloadConfig();
            settings = new Settings(getConfig(), getLogger());
            hooks.connect();
            sender.sendMessage(Text.mm(settings.message("reloaded", "<green>Меню перезагружено: <count> кнопок."),
                    Placeholder.unparsed("count", String.valueOf(settings.buttons().size() + settings.warps().size()))));
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Меню открывается в игре. Из консоли: /menu reload");
            return true;
        }
        if (!p.hasPermission("arbuzik.menu.use")) {
            p.sendMessage(Text.mm(settings.message("no-permission", "<red>Нет прав.")));
            return true;
        }
        String page = switch (sub) {
            case "варпы", "warps", "warp" -> "warps";
            case "статистика", "stats", "стата" -> "stats";
            default -> "main";
        };
        page(p, page).open();
        sound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        List<String> all = new ArrayList<>(List.of("варпы", "статистика"));
        if (sender.hasPermission("arbuzik.menu.admin")) {
            all.add("reload");
        }
        String start = args[0].toLowerCase(Locale.ROOT);
        all.removeIf(s -> !s.startsWith(start));
        return all;
    }

    // ================================================================= действия кнопок

    private Menu page(Player p, String name) {
        return switch (name) {
            case "warps" -> new WarpsMenu(this, p);
            case "stats" -> new StatsMenu(this, p);
            default -> new MainMenu(this, p);
        };
    }

    /** Открыть окно со следующего тика (внутри события клика так безопаснее). */
    public void open(Player p, String name) {
        click(p);
        getServer().getScheduler().runTask(this, () -> {
            if (p.isOnline()) {
                page(p, name).open();
            }
        });
    }

    public void run(Player p, Action a) {
        if (a == null) {
            return;
        }
        switch (a.type()) {
            case MENU -> open(p, a.value());
            case CLOSE -> {
                click(p);
                getServer().getScheduler().runTask(this, () -> p.closeInventory());
            }
            case COMMAND -> {
                click(p);
                getServer().getScheduler().runTask(this, () -> {
                    if (!p.isOnline()) {
                        return;
                    }
                    p.closeInventory();
                    p.performCommand(a.value());
                });
            }
            case URL -> {
                click(p);
                getServer().getScheduler().runTask(this, () -> {
                    p.closeInventory();
                    String raw = settings.message("site", "<click:open_url:'<url>'><url></click>").replace("<url>", a.value());
                    p.sendMessage(Text.mm(raw));
                });
            }
        }
    }

    /** Кнопка плагина, которого пока нет на сервере. */
    public void soon(Player p) {
        sound(p, Sound.ENTITY_VILLAGER_NO, 1.1f);
        p.sendMessage(Text.mm(settings.message("soon", "<gold>Скоро!")));
    }

    private void click(Player p) {
        sound(p, Sound.UI_BUTTON_CLICK, 1.2f);
    }

    public void sound(Player p, Sound s, float pitch) {
        if (settings.sounds()) {
            p.playSound(p.getLocation(), s, 0.6f, pitch);
        }
    }
}
