package ua.planning.tasks;

import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

final class Task {
    static final int NORMAL = 0, HIGH = 1, URGENT = 2;
    static final String NONE = "none", DAILY = "daily", WEEKLY = "weekly", MONTHLY = "monthly";
    static final Locale UK = Locale.forLanguageTag("uk-UA");
    String id = UUID.randomUUID().toString(), title = "", note = "";
    LocalDate date = LocalDate.now();
    LocalTime time = LocalTime.of(9, 0);
    boolean hasTime = false, remind = false, done = false;
    int priority = NORMAL;
    String repeat = NONE;
    long completedAt = 0;
    String generatedFrom = "";

    long dueMillis() {
        return ZonedDateTime.of(date, hasTime ? time : LocalTime.of(9, 0), ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
    boolean overdue() {
        return !done && (date.isBefore(LocalDate.now()) || (hasTime && dueMillis() < System.currentTimeMillis()));
    }
    String priorityName() {
        return priority == URGENT ? "Терміново" : priority == HIGH ? "Високий" : "Звичайний";
    }
    String repeatName() {
        switch (repeat) {
            case DAILY: return "Щодня";
            case WEEKLY: return "Щотижня";
            case MONTHLY: return "Щомісяця";
            default: return "Не повторювати";
        }
    }
    String prettyDate() {
        LocalDate today = LocalDate.now();
        if (date.equals(today)) return "Сьогодні";
        if (date.equals(today.plusDays(1))) return "Завтра";
        if (date.equals(today.minusDays(1))) return "Вчора";
        return date.format(DateTimeFormatter.ofPattern(date.getYear() == today.getYear() ? "d MMM" : "dd.MM.yyyy", UK));
    }
    String compactMeta() {
        return prettyDate() + (hasTime ? " · " + time.format(DateTimeFormatter.ofPattern("HH:mm")) : "") +
                (priority == NORMAL ? "" : " · " + priorityName()) + (overdue() ? " · Прострочено" : "");
    }
    Task copy() { return fromJson(toJson()); }
    JSONObject toJson() {
        JSONObject j = new JSONObject();
        try {
            j.put("id", id); j.put("title", title); j.put("note", note); j.put("date", date.toString());
            j.put("time", time.toString()); j.put("hasTime", hasTime); j.put("remind", remind);
            j.put("priority", priority); j.put("repeat", repeat); j.put("done", done);
            j.put("completedAt", completedAt); j.put("generatedFrom", generatedFrom);
        } catch (Exception e) { throw new IllegalStateException(e); }
        return j;
    }
    static Task fromJson(JSONObject j) {
        Task t = new Task();
        t.id = j.optString("id", t.id); t.title = j.optString("title"); t.note = j.optString("note");
        try { t.date = LocalDate.parse(j.optString("date")); } catch (Exception ignored) {}
        try { t.time = LocalTime.parse(j.optString("time")); } catch (Exception ignored) {}
        t.hasTime = j.optBoolean("hasTime"); t.remind = j.optBoolean("remind");
        t.priority = Math.max(0, Math.min(URGENT, j.optInt("priority")));
        t.repeat = j.optString("repeat", NONE);
        if (!t.repeat.equals(DAILY) && !t.repeat.equals(WEEKLY) && !t.repeat.equals(MONTHLY)) t.repeat = NONE;
        t.done = j.optBoolean("done"); t.completedAt = j.optLong("completedAt");
        t.generatedFrom = j.optString("generatedFrom", "");
        return t;
    }
    Task nextOccurrence() {
        Task n = copy();
        n.id = UUID.randomUUID().toString(); n.done = false; n.completedAt = 0; n.generatedFrom = id;
        LocalDate today = LocalDate.now();
        do {
            switch (repeat) {
                case DAILY: n.date = n.date.plusDays(1); break;
                case WEEKLY: n.date = n.date.plusWeeks(1); break;
                case MONTHLY: n.date = n.date.plusMonths(1); break;
                default: return null;
            }
        } while (n.date.isBefore(today) || (n.date.equals(today) && n.hasTime && n.dueMillis() <= System.currentTimeMillis()));
        return n;
    }
}
