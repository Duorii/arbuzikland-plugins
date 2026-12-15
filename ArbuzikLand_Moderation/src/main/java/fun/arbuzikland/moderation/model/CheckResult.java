package fun.arbuzikland.moderation.model;

/** Чем закончилась проверка. */
public enum CheckResult {
    RUNNING("идёт"),
    CLEAN("чисто"),
    CONFESSED("признался"),
    BANNED("забанен"),
    TIMEOUT("время вышло"),
    LEFT("вышел с сервера"),
    CANCELLED("отменена");

    private final String title;

    CheckResult(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
