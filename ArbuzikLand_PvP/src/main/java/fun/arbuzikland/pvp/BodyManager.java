package fun.arbuzikland.pvp;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * «Тело» игрока, вышедшего из игры в режиме боя. Висит на месте выхода (манекен со скином игрока
 * и его бронёй), ничего его не ранит, над ним таймер. Вернулся вовремя — тело исчезает, всё как было.
 * Не вернулся — тело рассыпается: вещи и опыт падают на землю, а при следующем входе игрок
 * умирает (уже без вещей) и появляется на спавне.
 *
 * Всё хранится в pvp.db (таблица bodies), поэтому переживает перезагрузку сервера.
 */
public final class BodyManager implements Listener {
    private static final Particle.DustOptions MELON = new Particle.DustOptions(Color.fromRGB(0xFF5A6E), 1.2f);
    private static final Particle.DustOptions RIND = new Particle.DustOptions(Color.fromRGB(0x5FD08A), 1.0f);

    private static final class Live {
        Storage.Body rec;
        Mannequin entity;
        Chunk chunk;
        long shownSecond = -1;
    }

    private final ArbuzikPvP plugin;
    private final NamespacedKey key;
    private final Map<UUID, Live> live = new HashMap<>();
    /** Тела, которые уже рассыпались: при входе игрок умрёт. */
    private final Map<UUID, Storage.Body> dead = new HashMap<>();
    /** Игроки, которых мы прямо сейчас «добиваем» при входе. */
    private final Set<UUID> dying = new HashSet<>();

    BodyManager(ArbuzikPvP plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "body");
    }

    public boolean isBody(Entity e) {
        return e instanceof Mannequin && e.getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    public int count() {
        return live.size();
    }

    // ================================================================= выход в бою

    void leave(Player p, String opponent) {
        long now = System.currentTimeMillis();
        Location l = p.getLocation();
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] == null) contents[i] = ItemStack.empty();
        }
        String skin = null, sig = null;
        for (ProfileProperty pp : p.getPlayerProfile().getProperties()) {
            if (pp.getName().equals("textures")) {
                skin = pp.getValue();
                sig = pp.getSignature();
            }
        }
        Storage.Body rec = new Storage.Body(p.getUniqueId(), p.getName(), l.getWorld().getName(), l.getX(), l.getY(), l.getZ(),
                l.getYaw(), l.getPitch(), now, now + plugin.settings().bodyMs(), "body",
                ItemStack.serializeItemsAsBytes(contents), Math.min(p.getLevel() * 7, 100), opponent, skin, sig);
        plugin.storage().saveBody(rec);
        plugin.storage().event(p.getUniqueId(), p.getName(), "combat_log", opponent == null ? null : "против " + opponent);
        Live b = spawn(rec, p);
        if (b != null) live.put(rec.id(), b);
        plugin.getLogger().info(p.getName() + " вышел в режиме боя — тело на " + plugin.settings().bodyMs() / 1000 + " с.");
        if (opponent != null) {
            Player o = Bukkit.getPlayerExact(opponent);
            if (o != null) {
                Text.send(o, "<cream><n></cream> вышел из игры прямо в бою! Его тело висит на месте <lamp><t></lamp> — "
                        + "не вернётся, рассыплется вместе с вещами.",
                        Placeholder.unparsed("n", p.getName()), Placeholder.unparsed("t", Text.duration(plugin.settings().bodyMs())));
            }
        }
    }

    private Live spawn(Storage.Body rec, Player source) {
        World w = Bukkit.getWorld(rec.world());
        if (w == null) return null;
        Location l = new Location(w, rec.x(), rec.y(), rec.z(), rec.yaw(), 0);
        Chunk chunk = l.getChunk();
        chunk.addPluginChunkTicket(plugin);
        ResolvableProfile profile;
        if (source != null) {
            profile = ResolvableProfile.resolvableProfile(source.getPlayerProfile());
        } else {
            ResolvableProfile.Builder b = ResolvableProfile.resolvableProfile().uuid(rec.id()).name(rec.name());
            if (rec.skin() != null) b.addProperty(new ProfileProperty("textures", rec.skin(), rec.skinSig()));
            profile = b.build();
        }
        ItemStack[] items = ItemStack.deserializeItemsFromBytes(rec.items());
        Mannequin m = w.spawn(l, Mannequin.class, mm -> {
            mm.setProfile(profile);
            mm.setImmovable(true);
            mm.setAI(false);
            mm.setGravity(false);
            mm.setInvulnerable(true);
            mm.setSilent(true);
            mm.setPersistent(false);
            mm.setCollidable(false);
            mm.setRemoveWhenFarAway(false);
            mm.customName(Text.mm("<melon>⚔</melon> <cream><n></cream>", Placeholder.unparsed("n", rec.name())));
            mm.setCustomNameVisible(true);
            mm.setDescription(timer(rec.expires() - System.currentTimeMillis()));
            mm.getPersistentDataContainer().set(key, PersistentDataType.STRING, rec.id().toString());
            EntityEquipment eq = mm.getEquipment();
            if (source != null) {
                PlayerInventory inv = source.getInventory();
                eq.setHelmet(inv.getHelmet());
                eq.setChestplate(inv.getChestplate());
                eq.setLeggings(inv.getLeggings());
                eq.setBoots(inv.getBoots());
                eq.setItemInMainHand(inv.getItemInMainHand());
                eq.setItemInOffHand(inv.getItemInOffHand());
            } else if (items.length >= 41) {
                // порядок PlayerInventory#getContents: 0–35 сумка, 36 ботинки, 37 поножи, 38 нагрудник, 39 шлем, 40 левая рука
                eq.setBoots(items[36]);
                eq.setLeggings(items[37]);
                eq.setChestplate(items[38]);
                eq.setHelmet(items[39]);
                eq.setItemInOffHand(items[40]);
            }
            for (EquipmentSlot s : EquipmentSlot.values()) {
                try {
                    eq.setDropChance(s, 0f);
                } catch (IllegalArgumentException ignored) {
                    // у манекена нет такого слота
                }
            }
        });
        w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 30, 0.35, 0.6, 0.35, 0, MELON);
        Live b = new Live();
        b.rec = rec;
        b.entity = m;
        b.chunk = chunk;
        return b;
    }

    private static Component timer(long leftMs) {
        return Text.mm("<lamp>⌛ <t></lamp> <muted>· вышел из боя</muted>", Placeholder.unparsed("t", Text.clock(leftMs)));
    }

    // ================================================================= время

    void tickSecond() {
        long now = System.currentTimeMillis();
        for (Live b : List.copyOf(live.values())) {
            long left = b.rec.expires() - now;
            if (left <= 0) {
                crumble(b);
                continue;
            }
            if (b.entity == null || !b.entity.isValid()) {
                Live re = spawn(b.rec, null);
                if (re == null) continue;
                b.entity = re.entity;
                b.chunk = re.chunk;
            }
            long sec = (left + 999) / 1000;
            if (sec != b.shownSecond) {
                b.shownSecond = sec;
                b.entity.setDescription(timer(left));
            }
            // тихо «дышит»: пара частиц вокруг
            if (sec % 2 == 0) {
                b.entity.getWorld().spawnParticle(Particle.DUST, b.entity.getLocation().add(0, 1.0, 0), 2, 0.3, 0.5, 0.3, 0,
                        sec <= 30 ? MELON : RIND);
            }
        }
    }

    /** Время вышло: тело рассыпается, вещи падают на землю. */
    private void crumble(Live b) {
        live.remove(b.rec.id());
        Storage.Body rec = b.rec.withState("dead");
        dead.put(rec.id(), rec);
        plugin.storage().saveBody(rec); // сначала запись в базу, потом вещи на землю
        Location l = b.entity != null && b.entity.isValid() ? b.entity.getLocation()
                : new Location(Bukkit.getWorld(rec.world()), rec.x(), rec.y(), rec.z());
        if (b.entity != null) b.entity.remove();
        World w = l.getWorld();
        if (w != null) {
            w.spawnParticle(Particle.BLOCK, l.clone().add(0, 1, 0), 80, 0.3, 0.7, 0.3, 0, Material.MELON.createBlockData());
            w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0, MELON);
            w.spawnParticle(Particle.POOF, l.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
            w.playSound(l, Sound.BLOCK_SAND_BREAK, 1.2f, 0.7f);
            w.playSound(l, Sound.ENTITY_PLAYER_DEATH, 0.8f, 0.8f);
            for (ItemStack it : ItemStack.deserializeItemsFromBytes(rec.items())) {
                if (it != null && !it.isEmpty() && !it.containsEnchantment(org.bukkit.enchantments.Enchantment.VANISHING_CURSE)) {
                    w.dropItemNaturally(l, it);
                }
            }
            if (rec.xpDrop() > 0) {
                w.spawn(l, ExperienceOrb.class, orb -> orb.setExperience(rec.xpDrop()));
            }
        }
        if (b.chunk != null) b.chunk.removePluginChunkTicket(plugin);
        PlayerData d = plugin.pvp().get(rec.id());
        if (d != null) {
            d.escapes++;
            plugin.storage().savePlayer(d);
        }
        plugin.storage().event(rec.id(), rec.name(), "body_crumbled", rec.opponent() == null ? null : "против " + rec.opponent());
        if (plugin.settings().announceBodies()) {
            Component msg = Text.mm("<melon>⚔</melon> <cream><n></cream> <muted>сбежал из боя и рассыпался, как переспелый арбуз. Вещи остались на месте.</muted>",
                    Placeholder.unparsed("n", rec.name()));
            Bukkit.getServer().sendMessage(msg);
        }
    }

    // ================================================================= возвращение

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        Live b = live.remove(id);
        if (b != null) {
            if (b.entity != null) b.entity.remove();
            if (b.chunk != null) b.chunk.removePluginChunkTicket(plugin);
            plugin.storage().deleteBody(id);
            plugin.storage().event(id, p.getName(), "body_returned", Text.clock(b.rec.expires() - System.currentTimeMillis()) + " до конца");
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) Text.send(p, "Фух, ты успел вернуться! Твоё тело ждало тебя на месте.");
            }, 20);
            return;
        }
        Storage.Body rec = dead.remove(id);
        if (rec != null) {
            plugin.storage().deleteBody(id);
            dying.add(id);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) {
                    dying.remove(id);
                    dead.put(id, rec);
                    plugin.storage().saveBody(rec);
                    return;
                }
                // вещи уже лежат там, где рассыпалось тело
                p.getInventory().clear();
                p.setLevel(0);
                p.setExp(0);
                p.setTotalExperience(0);
                p.setHealth(0);
            }, 5);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        if (!dying.contains(e.getEntity().getUniqueId())) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        e.setKeepInventory(false);
        e.deathMessage(Text.mm("<cream><n></cream> <muted>не вернулся в бой вовремя и рассыпался.</muted>",
                Placeholder.unparsed("n", e.getEntity().getName())));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent e) {
        if (!dying.remove(e.getPlayer().getUniqueId())) return;
        e.setRespawnLocation(Bukkit.getWorlds().getFirst().getSpawnLocation().add(0.5, 0, 0.5));
        Bukkit.getScheduler().runTaskLater(plugin, () -> Text.send(e.getPlayer(),
                "Ты вышел из игры в бою и не вернулся за " + Text.duration(plugin.settings().bodyMs())
                        + " — тело рассыпалось, вещи остались на месте выхода. В следующий раз доиграй бой!"), 20);
    }

    // ================================================================= неуязвимость

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyDamage(EntityDamageEvent e) {
        if (isBody(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyClick(PlayerInteractEntityEvent e) {
        if (isBody(e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBodyClickAt(PlayerInteractAtEntityEvent e) {
        if (isBody(e.getRightClicked())) e.setCancelled(true);
    }

    // ================================================================= запуск/остановка

    void load() {
        long now = System.currentTimeMillis();
        for (Storage.Body rec : plugin.storage().loadBodies()) {
            if ("dead".equals(rec.state())) {
                dead.put(rec.id(), rec);
                continue;
            }
            Live b = spawn(rec, null);
            if (b == null) {
                // мир не загружен — оставим «висеть» в памяти, вещи не теряем
                b = new Live();
                b.rec = rec;
            }
            live.put(rec.id(), b);
            if (rec.expires() <= now) crumble(b);
        }
        // хвосты от аварийного выключения: манекены без записи
        for (World w : Bukkit.getWorlds()) {
            for (Mannequin m : w.getEntitiesByClass(Mannequin.class)) {
                if (isBody(m) && live.values().stream().noneMatch(b -> b.entity == m)) m.remove();
            }
        }
    }

    void unload() {
        for (Live b : live.values()) {
            if (b.entity != null) b.entity.remove();
            if (b.chunk != null) b.chunk.removePluginChunkTicket(plugin);
        }
        live.clear();
    }

    /** Для /pvp admin bodies. */
    List<String> describe() {
        long now = System.currentTimeMillis();
        return live.values().stream()
                .map(b -> b.rec.name() + " · " + b.rec.world() + " " + (int) b.rec.x() + " " + (int) b.rec.y() + " " + (int) b.rec.z()
                        + " · " + Text.clock(b.rec.expires() - now))
                .toList();
    }
}
