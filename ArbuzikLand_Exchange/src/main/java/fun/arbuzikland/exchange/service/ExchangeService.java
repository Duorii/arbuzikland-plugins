package fun.arbuzikland.exchange.service;

import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.OrderType;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.storage.ExchangeStorage;
import fun.arbuzikland.exchange.util.Settings;
import fun.arbuzikland.exchange.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Биржа ломтиков. Вся логика — в главном потоке, поэтому две сделки по одной заявке не пересекутся.
 *
 * <p>Деньги никогда не «висят в воздухе»: при создании заявки её содержимое сразу забирается у автора
 * (ломтики у продавца, монеты у покупателя) и лежит в заявке. Сделка, снятие и истечение срока
 * только раздают то, что уже лежит в заявке. Комиссия берётся монетами с того, кто продаёт ломтики,
 * и сгорает (убирает лишние монеты из экономики).
 */
public final class ExchangeService {

    public enum Result {
        OK, GONE, OWN, NOT_ENOUGH_LEFT, NO_COINS, NO_SLICES, TOO_MANY_ORDERS, BAD_AMOUNT, BAD_RATE,
        ECONOMY_ERROR, SLICES_ERROR
    }

    private final ArbuzikExchange plugin;
    private final ExchangeStorage storage;
    private final Map<Long, Order> orders = new LinkedHashMap<>();
    private long nextId;

    public ExchangeService(ArbuzikExchange plugin, ExchangeStorage storage, ExchangeStorage.Loaded loaded) {
        this.plugin = plugin;
        this.storage = storage;
        for (Order o : loaded.orders()) {
            orders.put(o.id(), o);
        }
        this.nextId = loaded.maxId() + 1;
    }

    private Settings s() {
        return plugin.settings();
    }

    // ---------- чтение ----------

    public Order order(long id) {
        Order o = orders.get(id);
        return o == null || o.expired(System.currentTimeMillis()) || o.left() <= 0 ? null : o;
    }

    public List<Order> browse(Filter filter, SortMode sort) {
        long now = System.currentTimeMillis();
        List<Order> out = new ArrayList<>();
        for (Order o : orders.values()) {
            if (!o.expired(now) && o.left() > 0 && filter.test(o)) {
                out.add(o);
            }
        }
        out.sort(sort.comparator());
        return out;
    }

    public List<Order> mine(UUID owner) {
        List<Order> out = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.owner().equals(owner) && o.left() > 0) {
                out.add(o);
            }
        }
        out.sort(SortMode.NEWEST.comparator());
        return out;
    }

    public int activeCount(UUID owner) {
        return mine(owner).size();
    }

    public int total() {
        return browse(Filter.ALL, SortMode.NEWEST).size();
    }

    /** Лучшая цена: у продающих — самая низкая, у покупающих — самая высокая. 0 — заявок нет. */
    public long best(OrderType type) {
        long best = 0;
        for (Order o : browse(Filter.ALL, SortMode.NEWEST)) {
            if (o.type() != type) {
                continue;
            }
            if (best == 0 || (type == OrderType.SELL ? o.rate() < best : o.rate() > best)) {
                best = o.rate();
            }
        }
        return best;
    }

    public long coins(Player p) {
        return (long) Math.floor(plugin.economy().balance(p));
    }

    public long slices(Player p) {
        return plugin.slices().balance(p.getUniqueId());
    }

    /** Сколько штук игрок может взять из заявки: хватит ли монет (если покупает) или ломтиков (если продаёт). */
    public int maxTake(Player p, Order o) {
        if (o.type() == OrderType.SELL) {
            long canPay = coins(p) / Math.max(1, o.rate());
            return (int) Math.min(o.left(), canPay);
        }
        return (int) Math.min(o.left(), slices(p));
    }

    // ---------- создание ----------

    public Result create(Player p, OrderType type, int amount, long rate) {
        Settings st = s();
        if (amount < st.minAmount() || amount > st.maxAmount()) {
            return Result.BAD_AMOUNT;
        }
        if (rate < st.minRate() || rate > st.maxRate()) {
            return Result.BAD_RATE;
        }
        if (activeCount(p.getUniqueId()) >= st.maxOrdersPerPlayer()) {
            return Result.TOO_MANY_ORDERS;
        }
        if (type == OrderType.SELL) {
            if (!plugin.slices().ready()) {
                return Result.SLICES_ERROR;
            }
            if (slices(p) < amount) {
                return Result.NO_SLICES;
            }
            if (!plugin.slices().take(p.getUniqueId(), amount)) {
                return Result.SLICES_ERROR;
            }
        } else {
            if (!plugin.economy().ready()) {
                return Result.ECONOMY_ERROR;
            }
            long cost = rate * (long) amount;
            if (!plugin.economy().has(p, cost)) {
                return Result.NO_COINS;
            }
            if (!plugin.economy().withdraw(p, cost)) {
                return Result.ECONOMY_ERROR;
            }
        }
        long now = System.currentTimeMillis();
        Order o = new Order(nextId++, p.getUniqueId(), p.getName(), type, rate, amount, amount, now, now + st.durationMillis());
        orders.put(o.id(), o);
        storage.insert(o);
        plugin.refreshOpenMenus();
        plugin.getLogger().info(p.getName() + " создал заявку #" + o.id() + ": " + type + " " + amount + " × " + rate);
        return Result.OK;
    }

    // ---------- сделка ----------

    public Result take(Player taker, long id, int qty) {
        Order o = order(id);
        if (o == null) {
            return Result.GONE;
        }
        if (o.owner().equals(taker.getUniqueId())) {
            return Result.OWN;
        }
        if (qty < 1 || qty > o.left()) {
            return Result.NOT_ENOUGH_LEFT;
        }
        if (!plugin.economy().ready()) {
            return Result.ECONOMY_ERROR;
        }
        if (!plugin.slices().ready()) {
            return Result.SLICES_ERROR;
        }
        long cost = o.cost(qty);
        long fee = s().fee(cost);
        OfflinePlayer owner = Bukkit.getOfflinePlayer(o.owner());

        if (o.type() == OrderType.SELL) {
            // покупатель платит монеты → получает ломтики из заявки; продавец получает монеты минус комиссия
            if (!plugin.economy().has(taker, cost)) {
                return Result.NO_COINS;
            }
            if (!plugin.economy().withdraw(taker, cost)) {
                return Result.ECONOMY_ERROR;
            }
            if (!plugin.slices().give(taker.getUniqueId(), qty)) {
                plugin.economy().deposit(taker, cost);
                return Result.SLICES_ERROR;
            }
            if (!plugin.economy().deposit(owner, cost - fee)) {
                plugin.getLogger().severe("Биржа: не удалось начислить " + (cost - fee) + " монет игроку " + o.ownerName()
                        + " за заявку #" + o.id() + " — начислите вручную!");
            }
        } else {
            // продавец отдаёт ломтики → получает монеты из заявки минус комиссия; автор заявки получает ломтики
            if (slices(taker) < qty) {
                return Result.NO_SLICES;
            }
            if (!plugin.slices().take(taker.getUniqueId(), qty)) {
                return Result.SLICES_ERROR;
            }
            if (!plugin.economy().deposit(taker, cost - fee)) {
                plugin.slices().give(taker.getUniqueId(), qty);
                return Result.ECONOMY_ERROR;
            }
            if (!plugin.slices().give(o.owner(), qty)) {
                plugin.getLogger().severe("Биржа: не удалось начислить " + qty + " ломтиков игроку " + o.ownerName()
                        + " за заявку #" + o.id() + " — начислите вручную!");
            }
        }

        o.left(o.left() - qty);
        storage.deal(o, taker.getUniqueId(), taker.getName(), qty, fee);
        if (o.left() <= 0) {
            orders.remove(o.id());
            storage.delete(o.id());
        } else {
            storage.updateLeft(o.id(), o.left());
        }
        tellDeal(o, taker, qty, cost, fee);
        plugin.refreshOpenMenus();
        return Result.OK;
    }

    private void tellDeal(Order o, Player taker, int qty, long cost, long fee) {
        String pieces = Text.slices(qty);
        if (o.type() == OrderType.SELL) {
            plugin.send(taker, "<#5FD08A>Куплено " + pieces + " за " + Text.coins(cost) + ". Приятных трат!");
            String owner = "<#FFC46B>" + taker.getName() + "</#FFC46B> купил у тебя " + pieces + ": +" + Text.coins(cost - fee)
                    + (fee > 0 ? " <#7C6C90>(комиссия " + Text.num(fee) + ")" : "")
                    + (o.left() > 0 ? " <#B8A6CC>В заявке осталось " + Text.slices(o.left()) + "." : " <#B8A6CC>Заявка продана целиком!");
            ownerNote(o, owner);
        } else {
            plugin.send(taker, "<#5FD08A>Продано " + pieces + " за " + Text.coins(cost - fee)
                    + (fee > 0 ? " <#7C6C90>(комиссия " + Text.num(fee) + ")" : "") + ".");
            String owner = "<#FFC46B>" + taker.getName() + "</#FFC46B> продал тебе " + pieces + " за " + Text.coins(cost) + "."
                    + (o.left() > 0 ? " <#B8A6CC>Ещё нужно " + Text.slices(o.left()) + "." : " <#B8A6CC>Заявка выполнена!");
            ownerNote(o, owner);
        }
        plugin.sound(taker, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
    }

    private void ownerNote(Order o, String text) {
        Player owner = Bukkit.getPlayer(o.owner());
        if (owner != null) {
            plugin.send(owner, text);
            plugin.sound(owner, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
        } else {
            storage.notice(o.owner(), text);
        }
    }

    // ---------- снятие и истечение ----------

    /** Снять свою заявку (или любую — админом): всё, что лежит в заявке, возвращается автору. */
    public boolean cancel(Player who, long id, boolean admin) {
        Order o = orders.get(id);
        if (o == null || (!admin && !o.owner().equals(who.getUniqueId()))) {
            return false;
        }
        refund(o);
        if (admin && !o.owner().equals(who.getUniqueId())) {
            ownerNote(o, "<#FFC46B>Администратор снял твою заявку на бирже. Всё вернулось: " + refundText(o) + ".");
        }
        plugin.send(who, "<#5FD08A>Заявка снята, вернулось " + refundText(o) + ".");
        o.left(0);
        plugin.refreshOpenMenus();
        return true;
    }

    /** Раз в 20 секунд: заявки, которые провисели срок, закрываются и всё возвращается автору. */
    public void expireTick() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        Iterator<Order> it = orders.values().iterator();
        List<Order> expired = new ArrayList<>();
        while (it.hasNext()) {
            Order o = it.next();
            if (o.expired(now) && o.left() > 0) {
                expired.add(o);
            }
        }
        for (Order o : expired) {
            String what = refundText(o);
            refund(o);
            ownerNote(o, "<#FFC46B>Заявка на бирже провисела " + hours() + " и закрылась. Вернулось " + what + ".");
            changed = true;
        }
        if (changed) {
            plugin.refreshOpenMenus();
        }
    }

    private void refund(Order o) {
        OfflinePlayer owner = Bukkit.getOfflinePlayer(o.owner());
        boolean ok = o.type() == OrderType.SELL
                ? plugin.slices().give(o.owner(), o.left())
                : plugin.economy().deposit(owner, o.cost(o.left()));
        if (!ok) {
            plugin.getLogger().severe("Биржа: не удалось вернуть " + refundText(o) + " игроку " + o.ownerName()
                    + " (заявка #" + o.id() + ") — верните вручную!");
        }
        orders.remove(o.id());
        storage.delete(o.id());
    }

    private String refundText(Order o) {
        return o.type() == OrderType.SELL ? Text.slices(o.left()) : Text.coins(o.cost(o.left()));
    }

    public String hours() {
        long h = Math.round(s().durationMillis() / 3_600_000.0);
        return h + " " + Text.plural(h, "час", "часа", "часов");
    }

    /** При выключении сервера заявки остаются в базе и продолжают жить после запуска. */
    public void shutdown() {
        // всё уже записано по ходу дела
    }
}
