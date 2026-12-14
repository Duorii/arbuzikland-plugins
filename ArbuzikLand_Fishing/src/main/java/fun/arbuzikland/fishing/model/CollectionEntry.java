package fun.arbuzikland.fishing.model;

/** Сколько раз игрок поймал вид и его лучшая особь. */
public final class CollectionEntry {
    public int count;
    public double bestLength;
    public double bestWeight;
    public long firstAt;

    public CollectionEntry(int count, double bestLength, double bestWeight, long firstAt) {
        this.count = count;
        this.bestLength = bestLength;
        this.bestWeight = bestWeight;
        this.firstAt = firstAt;
    }
}
