package fun.arbuzikland.exchange.model;

import java.util.UUID;

/** Завершённая сделка — для истории курса. {@code side} — сторона заявки, по которой прошла сделка. */
public record Trade(long orderId, Side side, UUID maker, String makerName, UUID taker, String takerName,
                    int amount, long rate, long fee, long at) {

    public long total() {
        return rate * amount;
    }
}
