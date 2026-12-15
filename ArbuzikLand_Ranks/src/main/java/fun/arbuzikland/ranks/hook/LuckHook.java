package fun.arbuzikland.ranks.hook;

import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Role;
import fun.arbuzikland.ranks.util.Settings;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.data.DataType;
import net.luckperms.api.model.data.TemporaryNodeMergeStrategy;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.DisplayNameNode;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.PrefixNode;
import net.luckperms.api.node.types.WeightNode;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Мостик к LuckPerms. Ранг игрока = самая главная из наших групп, которую он наследует.
 * Покупка/подарок = временная группа: повторная выдача ДОБАВЛЯЕТ срок к оставшемуся.
 * Методы с CompletableFuture завершаются не в главном потоке — результат возвращать в него самим.
 */
public final class LuckHook {

    /** Ранг и до какого момента он действует (null — навсегда или это ранг по умолчанию). */
    public record Held(Rank rank, Instant until) {}

    private final JavaPlugin plugin;
    private final Logger log;
    private final LuckPerms lp;
    private EventSubscription<UserDataRecalculateEvent> sub;

    public LuckHook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.lp = LuckPermsProvider.get();
    }

    /** Когда у игрока пересчитались права (покупка, подарок, истёк срок) — сообщить плагину. */
    public void onRecalculate(Consumer<UUID> handler) {
        close();
        sub = lp.getEventBus().subscribe(plugin, UserDataRecalculateEvent.class,
                e -> handler.accept(e.getUser().getUniqueId()));
    }

    public void close() {
        if (sub != null) {
            sub.close();
            sub = null;
        }
    }

    /**
     * Создать недостающие группы и дописать им вес, имя, наследование, префикс и права из config.yml.
     * Ничего не удаляет: ручные настройки админа остаются.
     */
    public CompletableFuture<Void> setup(Settings s) {
        List<Rank> ranks = s.ranks();
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (int i = 0; i < ranks.size(); i++) {
            Rank r = ranks.get(i);
            String parent = i == 0 ? null : ranks.get(i - 1).group();
            chain = chain.thenCompose(v -> lp.getGroupManager().createAndLoadGroup(r.group()))
                    .thenCompose(g -> {
                        boolean changed = false;
                        if (!r.isDefault()) {
                            changed |= single(g, WeightNode.builder(r.weight()).build());
                            changed |= single(g, DisplayNameNode.builder(r.name()).build());
                            changed |= add(g, PrefixNode.builder("&f[" + r.name() + "] ", r.weight()).build());
                        }
                        if (parent != null) {
                            changed |= add(g, InheritanceNode.builder(parent).build());
                        }
                        for (String perm : r.perms()) {
                            changed |= add(g, Node.builder(perm).build());
                        }
                        if (changed) {
                            log.info("LuckPerms: группа «" + r.group() + "» дополнена (" + r.name() + ")");
                            return lp.getGroupManager().saveGroup(g);
                        }
                        return CompletableFuture.completedFuture(null);
                    });
        }
        return chain.exceptionally(t -> {
            log.warning("Не удалось настроить группы LuckPerms: " + t);
            return null;
        });
    }

    /**
     * Группы ролей (персонал, медиа): вес, имя и права из config.yml (только дописываем).
     * Вес ролей выше донатных, чтобы основной группой LuckPerms была роль.
     */
    public CompletableFuture<Void> setupRoles(Settings s) {
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (Role r : s.roles()) {
            chain = chain.thenCompose(v -> lp.getGroupManager().createAndLoadGroup(r.group()))
                    .thenCompose(g -> {
                        boolean changed = single(g, WeightNode.builder(r.weight()).build());
                        changed |= single(g, DisplayNameNode.builder(r.name()).build());
                        for (String perm : r.perms()) {
                            changed |= add(g, Node.builder(perm).build());
                        }
                        if (changed) {
                            log.info("LuckPerms: группа роли «" + r.group() + "» дополнена (" + r.name() + ")");
                            return lp.getGroupManager().saveGroup(g);
                        }
                        return CompletableFuture.completedFuture(null);
                    });
        }
        return chain.exceptionally(t -> {
            log.warning("Не удалось настроить группы ролей LuckPerms: " + t);
            return null;
        });
    }

    /** Главная роль онлайн-игрока (первая по порядку в config.yml) или null. */
    public Role role(UUID uuid, Settings s) {
        User u = lp.getUserManager().getUser(uuid);
        if (u == null || s.roles().isEmpty()) {
            return null;
        }
        Role best = null;
        for (Group g : u.getInheritedGroups(u.getQueryOptions())) {
            Role r = s.role(g.getName());
            if (r != null && (best == null || r.priority() < best.priority())) {
                best = r;
            }
        }
        return best;
    }

    /** Выдать роль навсегда. */
    public CompletableFuture<Void> giveRole(UUID uuid, Role role) {
        return lp.getUserManager().modifyUser(uuid, u -> u.data().add(InheritanceNode.builder(role.group()).build()));
    }

    /** Убрать роль. */
    public CompletableFuture<Void> takeRole(UUID uuid, Role role) {
        return lp.getUserManager().modifyUser(uuid, u -> u.data().clear(
                NodeType.INHERITANCE.predicate(n -> n.getGroupName().equalsIgnoreCase(role.group()))));
    }

    /** Узел, который у группы может быть только один (вес, имя): заменить, если отличается. */
    private static boolean single(Group g, Node node) {
        NodeType<?> type = node.getType();
        boolean same = g.getNodes().stream().anyMatch(n -> n.getKey().equals(node.getKey()));
        if (same) {
            return false;
        }
        g.data().clear(type::matches);
        return g.data().add(node).wasSuccessful();
    }

    private static boolean add(Group g, Node node) {
        boolean has = g.getNodes().stream().anyMatch(n -> n.getKey().equals(node.getKey()) && !n.hasExpiry());
        return !has && g.data().add(node).wasSuccessful();
    }

    /** Ранг онлайн-игрока (LuckPerms держит его данные в памяти). */
    public Held held(UUID uuid, Settings s) {
        User u = lp.getUserManager().getUser(uuid);
        return u == null ? new Held(s.defaultRank(), null) : held(u, s);
    }

    /** Ранг любого игрока, в том числе не в сети (данные подгружаются из хранилища LuckPerms). */
    public CompletableFuture<Held> heldAsync(UUID uuid, Settings s) {
        return lp.getUserManager().loadUser(uuid).thenApply(u -> held(u, s));
    }

    private Held held(User u, Settings s) {
        Collection<Group> groups = u.getInheritedGroups(u.getQueryOptions());
        Rank best = s.defaultRank();
        for (Group g : groups) {
            Rank r = s.rank(g.getName());
            if (r != null && (best == null || r.index() > best.index())) {
                best = r;
            }
        }
        if (best == null || best.isDefault()) {
            return new Held(best, null);
        }
        // срок — по самому долгому узлу этого ранга или старше (старший ранг включает младший)
        Instant until = null;
        boolean direct = false;
        for (InheritanceNode n : u.getNodes(NodeType.INHERITANCE)) {
            Rank r = s.rank(n.getGroupName());
            if (r == null || r.index() < best.index()) {
                continue;
            }
            direct = true;
            if (!n.hasExpiry()) {
                return new Held(best, null);
            }
            if (until == null || n.getExpiry().isAfter(until)) {
                until = n.getExpiry();
            }
        }
        // ранг мог прийти не напрямую (например, через группу «admin»): тогда считаем навсегда
        return new Held(best, direct ? until : null);
    }

    /** Выдать ранг на срок; если он уже есть на срок — срок прибавляется к оставшемуся. */
    public CompletableFuture<Void> giveTemp(UUID uuid, Rank rank, Duration duration) {
        return lp.getUserManager().modifyUser(uuid, u -> u.getData(DataType.NORMAL).add(
                InheritanceNode.builder(rank.group()).expiry(duration).build(),
                TemporaryNodeMergeStrategy.ADD_NEW_DURATION_TO_EXISTING));
    }

    /**
     * Выдать ранг навсегда. Временные выдачи этого же ранга больше не нужны — убираем их,
     * чтобы в /ранги не висел «остаток» у вечного ранга.
     */
    public CompletableFuture<Void> giveForever(UUID uuid, Rank rank) {
        return lp.getUserManager().modifyUser(uuid, u -> {
            u.data().clear(NodeType.INHERITANCE.predicate(
                    n -> n.getGroupName().equalsIgnoreCase(rank.group()) && n.hasExpiry()));
            u.data().add(InheritanceNode.builder(rank.group()).build());
        });
    }

    /** Есть ли у игрока этот ранг навсегда (прямая выдача без срока). Работает и для тех, кто не в сети. */
    public CompletableFuture<Boolean> hasForever(UUID uuid, Rank rank) {
        return lp.getUserManager().loadUser(uuid).thenApply(u -> u.getNodes(NodeType.INHERITANCE).stream()
                .anyMatch(n -> n.getGroupName().equalsIgnoreCase(rank.group()) && !n.hasExpiry()));
    }

    /**
     * Перенести все купленные ранги (наши группы, кроме default) с одного игрока на другого.
     * Временные переходят с оставшимся сроком (если у получателя такой уже есть — сроки складываются),
     * вечные — навсегда. У отправителя эти ранги снимаются. @return сколько выдач перенесено (0 — нечего).
     */
    public CompletableFuture<Integer> moveRanks(UUID from, UUID to, Settings s) {
        return lp.getUserManager().loadUser(from).thenCompose(src -> {
            Instant now = Instant.now();
            List<InheritanceNode> nodes = src.getNodes(NodeType.INHERITANCE).stream()
                    .filter(n -> {
                        Rank r = s.rank(n.getGroupName());
                        return r != null && !r.isDefault() && (!n.hasExpiry() || n.getExpiry().isAfter(now));
                    })
                    .toList();
            if (nodes.isEmpty()) {
                return CompletableFuture.completedFuture(0);
            }
            return lp.getUserManager().loadUser(to)
                    .thenCompose(dst -> lp.getUserManager().modifyUser(to, u -> {
                        for (InheritanceNode n : nodes) {
                            if (n.hasExpiry()) {
                                Duration left = Duration.between(Instant.now(), n.getExpiry());
                                if (!left.isNegative() && !left.isZero()) {
                                    u.getData(DataType.NORMAL).add(n.toBuilder().expiry(left).build(),
                                            TemporaryNodeMergeStrategy.ADD_NEW_DURATION_TO_EXISTING);
                                }
                            } else {
                                u.data().add(n);
                            }
                        }
                    }))
                    .thenCompose(v -> lp.getUserManager().modifyUser(from, u -> {
                        for (InheritanceNode n : nodes) {
                            u.data().remove(n);
                        }
                    }))
                    .thenApply(v -> nodes.size());
        });
    }

    /** Убрать у игрока выдачу ранга (временную и постоянную). */
    public CompletableFuture<Void> take(UUID uuid, Rank rank) {
        return lp.getUserManager().modifyUser(uuid, u -> u.data().clear(
                NodeType.INHERITANCE.predicate(n -> n.getGroupName().equalsIgnoreCase(rank.group()))));
    }

    /** UUID по нику через LuckPerms (знает всех, кто когда-либо заходил). */
    public CompletableFuture<UUID> lookup(String name) {
        return lp.getUserManager().lookupUniqueId(name);
    }
}
