package fun.arbuzikland.exchange.service;

import fun.arbuzikland.exchange.util.CoreLink;
import fun.arbuzikland.exchange.ArbuzikExchange;
import fun.arbuzikland.exchange.model.Filter;
import fun.arbuzikland.exchange.model.Order;
import fun.arbuzikland.exchange.model.Payout;
import fun.arbuzikland.exchange.model.Side;
import fun.arbuzikland.exchange.model.SortMode;
import fun.arbuzikland.exchange.model.Trade;
import fun.arbuzikland.exchange.storage.ExchangeStorage;
import fun.arbuzikland.exchange.util.Economy;
import fun.arbuzikland.exchange.util.Settings;
import fun.arbuzikland.exchange.util.Slices;
import fun.arbuzikland.exchange.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Сердце биржи. Всё — только из главного потока: так две сделки по одной заявке не могут
 * пройти одновременно, и ломтик нельзя продать дважды.
 *
 * <p>Деньги заявки лежат у биржи (эскроу): при создании у владельца сразу списываются ломтики
 * (заявка «продаю») или монеты по курсу × количество (заявка «покупаю»). Сделка лишь отдаёт
 * их второй стороне. Снятие и истечение срока возвращают остаток. Комиссия берётся с монет,
 * которые получает продавец ломтиков, и сгорает.</p>
 *
 * <p>Тем, кто не в сети, выплаты не проводятся сразу, а ложатся в «ждущие выплаты» (таблица
 * payouts) и выдаются при входе. Так PlayerPoints и Vault никогда не ходят в диск за офлайн-игроком
 * в главном потоке, и ничего не теряется при сбое выплаты.</p>
 */
public final class ExchangeService {

    public enum Result {
        OK, GONE, OWN, NOT_ENOUGH_LEFT, NO_COINS, NO_SLICES, NOT_READY, LIMIT, BAD_RATE, BAD_AMOUNT, ERROR
    }

    /** Сводка для кнопки «Курс ломтика». */
    public record Stats(Long bestSell, Long bestBuy, Long lastRate, Long avg24h, long volume24h, int trades24h,
                        List<Trade> recent) {}

    private final ArbuzikExchange plugin;
    private final ExchangeStorage storage;
    private final Map<Long, Order> orders = new LinkedHashMap<>();
    private final Map<UUID, List<Payout>> payouts = new HashMap<>();
    private final Deque<Trade> recent = new ArrayDeque<>();
    private long nextOrderId;
    private long nextPayoutId;

    public ExchangeService(ArbuzikExchange plugin, ExchangeStorage storage, ExchangeStorage.Loaded loaded) {
        this.plugin = plugin;
        this.storage = storage;
        for (Order o : loaded.orders()) {
            orders.put(o.id(), o);
        }
        for (Payout p : loaded.payouts()) {
            payouts.computeIfAbsent(p.owner(), k -> new ArrayList<>()).add(p);
        }
        recent.addAll(loaded.recentTrades()); // уже от новых к старым
        nextOrderId = loaded.maxOrderId() + 1;
        nextPayoutId = loaded.maxPayoutId() + 1;
    }

    private Settings s() { return plugin.settings(); }
    private Economy coins() { return plugin.economy(); }
    private Slices slices() { return plugin.slices(); }

    // ---------- чтение ----------

    public int totalOrders() {
        return orders.size();
    }

    public Order order(long id) {
        Order o = orders.get(id);
        return o == null || o.expired(System.currentTimeMillis()) ? null : o;
    }

    public List<Order> browse(Filter filter, SortMode sort) {
        long now = System.currentTimeMillis();
        List<Order> out = new ArrayList<>();
        for (Order o : orders.values()) {
            if (!o.expired(now) && filter.test(o)) {
                out.add(o);
            }
        }
        out.sort(sort.comparator());
        return out;
    }

    public List<Order> mine(UUID owner) {
        List<Order> out = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.owner().equals(owner)) {
                out.add(o);
            }
        }
        // сначала заявки с ломтиками, потом с монетами — не вперемешку
        out.sort(java.util.Comparator.comparing(Order::side).thenComparing(SortMode.NEWEST.comparator()));
        return out;
    }

    public int activeCount(UUID owner) {
        int n = 0;
        for (Order o : orders.values()) {
            if (o.owner().equals(owner)) {
                n++;
            }
        }
        return n;
    }

    public int count(Side side) {
        long now = System.currentTimeMillis();
        int n = 0;
        for (Order o : orders.values()) {
            if (o.side() == side && !o.expired(now)) {
                n++;
            }
        }
        return n;
    }

    /** Самый выгодный чужой курс: для «продают» — самый дешёвый, для «покупают» — самый дорогой. */
    public Long bestRate(Side side, UUID except) {
        long now = System.currentTimeMillis();
        Long best = null;
        for (Order o : orders.values()) {
            if (o.side() != side || o.expired(now) || o.owner().equals(except)) {
                continue;
            }
            if (best == null || (side == Side.SELL ? o.rate() < best : o.rate() > best)) {
                best = o.rate();
            }
        }
        return best;
    }

    /** Сколько ломтиков игрок может взять/отдать по заявке прямо сейчас. */
    public int maxFill(Player p, Order o) {
        long can = o.side() == Side.SELL
                ? (long) Math.floor(coins().balance(p) / o.rate())
                : slices().balance(p.getUniqueId());
        return (int) Math.max(0, Math.min(o.remaining(), can));
    }

    public Stats stats(UUID viewer) {
        long dayAgo = System.currentTimeMillis() - 86_400_000L;
        long volume = 0;
        long sum = 0;
        int n = 0;
        for (Trade t : recent) {
            if (t.at() < dayAgo) {
                break;
            }
            volume += t.amount();
            sum += t.total();
            n++;
        }
        Long avg = volume > 0 ? Math.round((double) sum / volume) : null;
        Long last = recent.isEmpty() ? null : recent.peekFirst().rate();
        List<Trade> top = new ArrayList<>();
        Iterator<Trade> it = recent.iterator();
        while (it.hasNext() && top.size() < 5) {
            top.add(it.next());
        }
        return new Stats(bestRate(Side.SELL, viewer), bestRate(Side.BUY, viewer), last, avg, volume, n, top);
    }

    // ---------- создание заявки ----------

    public Result create(Player p, Side side, long rate, int amount) {
        if (!coins().ready() || !slices().ready()) {
            return Result.NOT_READY;
        }
        if (rate < s().minRate() || rate > s().maxRate()) {
            return Result.BAD_RATE;
        }
        if (amount < 1 || amount > s().maxAmount()) {
            return Result.BAD_AMOUNT;
        }
        if (activeCount(p.getUniqueId()) >= s().maxOrdersPerPlayer()) {
            return Result.LIMIT;
        }
        UUID id = p.getUniqueId();
        long escrowCoins = 0;
        int escrowSlices = 0;
        if (side == Side.SELL) {
            if (slices().balance(id) < amount) {
                return Result.NO_SLICES;
            }
            if (!slices().take(id, amount)) {
                return Result.ERROR;
            }
            escrowSlices = amount;
        } else {
            escrowCoins = rate * amount;
            if (!coins().has(p, escrowCoins)) {
                return Result.NO_COINS;
            }
            if (!coins().withdraw(p, escrowCoins)) {
                return Result.ERROR;
            }
        }
        long now = System.currentTimeMillis();
        Order o = new Order(nextOrderId++, id, p.getName(), side, rate, amount, amount, now, now + s().durationMillis());
        orders.put(o.id(), o);
        storage.insertOrder(o);
        storage.log(id, "create_" + side.name().toLowerCase(), o.id(), -escrowCoins, -escrowSlices);

        plugin.send(p, side == Side.SELL
                ? "<#5FD08A>Заявка выставлена!</#5FD08A> <#B8A6CC>Продаёшь <#FF7A8C>" + Text.slices(amount)
                        + "</#FF7A8C> по <#FFD35A>" + Text.coins(rate) + "</#FFD35A> за штуку. Ломтики ждут покупателя у биржи."
                : "<#5FD08A>Заявка выставлена!</#5FD08A> <#B8A6CC>Покупаешь <#FF7A8C>" + Text.slices(amount)
                        + "</#FF7A8C> по <#FFD35A>" + Text.coins(rate) + "</#FFD35A> за штуку. Отложено <#FFD35A>"
                        + Text.coins(escrowCoins) + "</#FFD35A>.");
        plugin.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        plugin.refreshOpenMenus();
        return Result.OK;
    }

    // ---------- сделка ----------

    public Result fill(Player taker, long orderId, int qty) {
        if (!coins().ready() || !slices().ready()) {
            return Result.NOT_READY;
        }
        Order o = order(orderId);
        if (o == null) {
            return Result.GONE;
        }
        UUID tid = taker.getUniqueId();
        if (o.owner().equals(tid)) {
            return Result.OWN;
        }
        if (qty < 1) {
            return Result.BAD_AMOUNT;
        }
        if (qty > o.remaining()) {
            return Result.NOT_ENOUGH_LEFT;
        }
        long total = o.cost(qty);
        long fee = s().fee(total);
        long now = System.currentTimeMillis();

        if (o.side() == Side.SELL) {
            // покупатель платит монеты и получает ломтики из заявки; продавцу — монеты минус комиссия
            if (!coins().has(taker, total)) {
                return Result.NO_COINS;
            }
            if (!coins().withdraw(taker, total)) {
                return Result.ERROR;
            }
            if (!slices().give(tid, qty)) {
                coins().deposit(taker, total);
                return Result.ERROR;
            }
            storage.log(tid, "buy", o.id(), -total, qty);
            o.filled(qty);
            saveOrder(o);
            credit(o.owner(), total - fee, 0,
                    taker.getName() + " купил у тебя " + Text.slices(qty) + " по " + Text.coins(o.rate())
                            + ": +" + Text.coins(total - fee) + (fee > 0 ? " (комиссия " + Text.num(fee) + ")" : ""),
                    "sold", o.id());
            plugin.send(taker, "<#5FD08A>Готово!</#5FD08A> <#B8A6CC>Ты купил <#FF7A8C>" + Text.slices(qty)
                    + "</#FF7A8C> у <#FFC46B>" + o.ownerName() + "</#FFC46B> за <#FFD35A>" + Text.coins(total) + "</#FFD35A>.");
        } else {
            // продавец отдаёт ломтики владельцу заявки и получает отложенные монеты минус комиссия
            if (slices().balance(tid) < qty) {
                return Result.NO_SLICES;
            }
            if (!slices().take(tid, qty)) {
                return Result.ERROR;
            }
            if (!coins().deposit(taker, total - fee)) {
                slices().give(tid, qty);
                return Result.ERROR;
            }
            storage.log(tid, "sell", o.id(), total - fee, -qty);
            o.filled(qty);
            saveOrder(o);
            credit(o.owner(), 0, qty,
                    taker.getName() + " продал тебе " + Text.slices(qty) + " по " + Text.coins(o.rate()),
                    "bought", o.id());
            plugin.send(taker, "<#5FD08A>Готово!</#5FD08A> <#B8A6CC>Ты продал <#FF7A8C>" + Text.slices(qty)
                    + "</#FF7A8C> игроку <#FFC46B>" + o.ownerName() + "</#FFC46B> и получил <#FFD35A>"
                    + Text.coins(total - fee) + "</#FFD35A>" + (fee > 0 ? " <#7C6C90>(комиссия " + Text.num(fee) + ")" : "") + ".");
        }
        Trade t = new Trade(o.id(), o.side(), o.owner(), o.ownerName(), tid, taker.getName(), qty, o.rate(), fee, now);
        recent.addFirst(t);
        while (recent.size() > ExchangeStorage.RECENT_TRADES) {
            recent.removeLast();
        }
        storage.insertTrade(t);
        CoreLink.stat(tid, "exchange.deals", 1);
        CoreLink.stat(o.owner(), "exchange.deals", 1);
        CoreLink.stat(tid, "exchange.slices", qty);
        CoreLink.stat(o.owner(), "exchange.slices", qty);
        plugin.sound(taker, Sound.ENTITY_PLAYER_LEVELUP, 1.6f);
        plugin.refreshOpenMenus();
        return Result.OK;
    }

    private void saveOrder(Order o) {
        if (o.remaining() <= 0) {
            orders.remove(o.id());
            storage.deleteOrder(o.id());
        } else {
            storage.updateRemaining(o.id(), o.remaining());
        }
    }

    // ---------- снятие и истечение ----------

    /** Снять заявку и вернуть остаток. admin — снять чужую. */
    public boolean cancel(Player by, long orderId, boolean admin) {
        Order o = orders.get(orderId);
        if (o == null) {
            plugin.send(by, "<#FFC46B>Этой заявки уже нет.");
            return false;
        }
        boolean own = o.owner().equals(by.getUniqueId());
        if (!own && !(admin && by.hasPermission("arbuzik.exchange.admin"))) {
            plugin.send(by, "<#FF6B6B>Это не твоя заявка.");
            return false;
        }
        close(o, own ? "Заявка снята" : "Заявку снял администратор", own ? "cancel" : "admin_cancel");
        if (!own) {
            // владелец (сам снявший) уже получил сообщение о возврате из credit()
            plugin.send(by, "<#5FD08A>Заявка #" + o.id() + " игрока " + o.ownerName() + " снята, остаток вернётся владельцу.");
        }
        plugin.sound(by, Sound.ENTITY_ITEM_PICKUP, 0.9f);
        plugin.refreshOpenMenus();
        return true;
    }

    /** Раз в 20 секунд: истёкшие заявки уходят, остаток — владельцу. */
    public void expireTick() {
        long now = System.currentTimeMillis();
        List<Order> gone = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.expired(now)) {
                gone.add(o);
            }
        }
        for (Order o : gone) {
            close(o, "Срок заявки вышел", "expire");
        }
        if (!gone.isEmpty()) {
            plugin.refreshOpenMenus();
        }
    }

    private void close(Order o, String why, String action) {
        orders.remove(o.id());
        storage.deleteOrder(o.id());
        long refundCoins = o.side() == Side.BUY ? o.cost(o.remaining()) : 0;
        int refundSlices = o.side() == Side.SELL ? o.remaining() : 0;
        String what = (o.side() == Side.SELL ? "продажа " : "покупка ") + Text.slices(o.amount()) + " по " + Text.coins(o.rate());
        credit(o.owner(), refundCoins, refundSlices, why + " (" + what + "). Вернули: " + refundText(o), action, o.id());
    }

    private static String refundText(Order o) {
        return o.side() == Side.SELL ? Text.slices(o.remaining()) : Text.coins(o.cost(o.remaining()));
    }

    // ---------- выплаты ----------

    /**
     * Отдать игроку монеты и/или ломтики. Онлайн — сразу и с сообщением; не в сети или выплата
     * не прошла — в «ждущие выплаты», выдадим при входе.
     */
    public void credit(UUID owner, long coinsAmount, int slicesAmount, String note, String action, long orderId) {
        storage.log(owner, action, orderId, coinsAmount, slicesAmount);
        Player online = Bukkit.getPlayer(owner);
        if (online != null && coins().ready() && slices().ready()) {
            boolean coinsOk = coinsAmount <= 0 || coins().deposit(online, coinsAmount);
            boolean slicesOk = slicesAmount <= 0 || slices().give(owner, slicesAmount);
            if (coinsOk && slicesOk) {
                plugin.send(online, "<#FFC46B>" + Text.escape(note));
                plugin.sound(online, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
                return;
            }
            coinsAmount = coinsOk ? 0 : coinsAmount;
            slicesAmount = slicesOk ? 0 : slicesAmount;
        }
        Payout p = new Payout(nextPayoutId++, owner, Math.max(0, coinsAmount), Math.max(0, slicesAmount), note,
                System.currentTimeMillis());
        payouts.computeIfAbsent(owner, k -> new ArrayList<>()).add(p);
        storage.insertPayout(p);
    }

    public boolean hasPayouts(UUID owner) {
        List<Payout> l = payouts.get(owner);
        return l != null && !l.isEmpty();
    }

    /** Выдать ждущие выплаты игроку, который зашёл. Не прошедшие остаются до следующего раза. */
    public void deliver(Player p) {
        List<Payout> list = payouts.get(p.getUniqueId());
        if (list == null || list.isEmpty() || !coins().ready() || !slices().ready()) {
            return;
        }
        List<String> notes = new ArrayList<>();
        long gotCoins = 0;
        long gotSlices = 0;
        Iterator<Payout> it = list.iterator();
        List<Payout> left = new ArrayList<>();
        while (it.hasNext()) {
            Payout po = it.next();
            it.remove();
            storage.deletePayout(po.id());
            boolean coinsOk = po.coins() <= 0 || coins().deposit(p, po.coins());
            boolean slicesOk = po.slices() <= 0 || slices().give(p.getUniqueId(), po.slices());
            if (coinsOk) {
                gotCoins += po.coins();
            }
            if (slicesOk) {
                gotSlices += po.slices();
            }
            if (coinsOk && slicesOk) {
                notes.add(po.note());
            } else {
                left.add(new Payout(nextPayoutId++, po.owner(), coinsOk ? 0 : po.coins(), slicesOk ? 0 : po.slices(),
                        po.note(), po.at()));
            }
        }
        for (Payout po : left) {
            list.add(po);
            storage.insertPayout(po);
        }
        if (list.isEmpty()) {
            payouts.remove(p.getUniqueId());
        }
        if (notes.isEmpty()) {
            if (!left.isEmpty()) {
                plugin.send(p, "<#FF6B6B>Биржа не смогла выдать тебе выплату — попробуем при следующем входе.");
            }
            return;
        }
        plugin.send(p, "<#FFC46B>Пока тебя не было, на бирже:");
        int shown = 0;
        for (String n : notes) {
            if (shown++ >= 8) {
                p.sendMessage(Text.mm("<#7C6C90> • …и ещё " + (notes.size() - 8)));
                break;
            }
            p.sendMessage(Text.mm("<#7C6C90> • </#7C6C90><#B8A6CC>" + Text.escape(n)));
        }
        List<String> parts = new ArrayList<>();
        if (gotCoins > 0) {
            parts.add("<#FFD35A>+" + Text.coins(gotCoins) + "</#FFD35A>");
        }
        if (gotSlices > 0) {
            parts.add("<#FF7A8C>+" + Text.slices(gotSlices) + "</#FF7A8C>");
        }
        if (!parts.isEmpty()) {
            p.sendMessage(Text.mm("<#7C6C90> Итого: " + String.join(" и ", parts)));
        }
        plugin.sound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
    }

    /** Повторить выплаты всем, кто онлайн (раз в минуту — если раньше не прошли). */
    public void retryOnline(Collection<? extends Player> online) {
        for (Player p : online) {
            if (hasPayouts(p.getUniqueId())) {
                deliver(p);
            }
        }
    }
}
