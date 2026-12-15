package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.model.Punishment;
import fun.arbuzikland.moderation.service.PunishService;

import java.util.List;
import java.util.Map;

/** Что модератор выбирает в меню наказания: кого, вид, пункт, срок и заметку. */
public final class PunishDraft {

    public final PunishService.Target target;
    public PunishType type;
    /** сколько раз игрок уже наказан по каждому пункту */
    public final Map<String, Integer> counts;
    /** последние наказания игрока (для подсказки в меню) */
    public final List<Punishment> history;
    public Rule rule;
    public Long term;
    public String note;

    public PunishDraft(PunishService.Target target, PunishType type, Map<String, Integer> counts, List<Punishment> history) {
        this.target = target;
        this.type = type;
        this.counts = counts;
        this.history = history;
    }

    public int count(Rule r) {
        return counts.getOrDefault(r.id(), 0);
    }
}
