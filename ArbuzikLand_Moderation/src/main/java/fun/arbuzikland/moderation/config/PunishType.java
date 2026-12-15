package fun.arbuzikland.moderation.config;

/** Вид наказания. */
public enum PunishType {
    BAN("Бан", "бан", "забанен"),
    MUTE("Мут", "мут", "замучен"),
    KICK("Кик", "кик", "кикнут");

    private final String title;
    private final String word;
    private final String done;

    PunishType(String title, String word, String done) {
        this.title = title;
        this.word = word;
        this.done = done;
    }

    /** «Бан» — для заголовков. */
    public String title() { return title; }
    /** «бан» — в середине фразы. */
    public String word() { return word; }
    /** «забанен» — «Ник забанен на 7 дней». */
    public String done() { return done; }
}
