package ua.planning.tasks;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDate;
import java.util.*;

final class Store {
    private static final String PREF = "planning_private";
    static final Comparator<Task> AGENDA = Comparator.comparing((Task t) -> t.date)
            .thenComparing(t -> t.hasTime ? t.time : java.time.LocalTime.MAX)
            .thenComparing((Task t) -> -t.priority).thenComparing(t -> t.title, String.CASE_INSENSITIVE_ORDER);
    static synchronized ArrayList<Task> all(Context c) {
        ArrayList<Task> out = new ArrayList<>();
        String raw = c.getSharedPreferences(PREF, 0).getString("tasks", "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject obj = a.optJSONObject(i);
                if (obj != null) out.add(Task.fromJson(obj));
            }
        } catch (Exception ignored) {}
        return out;
    }
    private static void save(Context c, List<Task> items) {
        JSONArray a = new JSONArray();
        for (Task t : items) a.put(t.toJson());
        if (!c.getSharedPreferences(PREF, 0).edit().putString("tasks", a.toString()).commit())
            throw new IllegalStateException("Не вдалося зберегти завдання");
    }
    static Task get(Context c, String id) {
        for (Task t : all(c)) if (t.id.equals(id)) return t;
        return null;
    }
    static synchronized void upsert(Context c, Task task) {
        ArrayList<Task> list = all(c);
        list.removeIf(t -> t.id.equals(task.id)); list.add(task);
        save(c, list);
        Reminder.cancel(c, task.id);
        Reminder.schedule(c, task);
        PlanningWidget.refresh(c);
    }
    static synchronized void delete(Context c, String id) {
        ArrayList<Task> list = all(c); list.removeIf(t -> t.id.equals(id));
        save(c, list);
        Reminder.cancel(c, id);
        PlanningWidget.refresh(c);
    }
    static synchronized void complete(Context c, String id) {
        ArrayList<Task> list = all(c);
        Task t = null;
        for(Task x : list) if(x.id.equals(id)) { t = x; break; }
        if(t == null || t.done) return;
        t.done = true; t.completedAt = System.currentTimeMillis();
        Task next = null;
        if(!t.repeat.equals(Task.NONE)) {
            boolean already = false;
            for (Task x : list) if(x.generatedFrom.equals(id)) already = true;
            if (!already) { next = t.nextOccurrence(); if(next != null) list.add(next); }
        }
        save(c,list);
        Reminder.cancel(c,id);
        if(next != null) Reminder.schedule(c,next);
        PlanningWidget.refresh(c);
    }
    static synchronized void restore(Context c, String id) {
        Task t = get(c,id);
        if(t != null && t.done) {
            t.done = false; t.completedAt = 0; upsert(c,t);
        }
    }
    static boolean autoCarry(Context c) {
        return c.getSharedPreferences(PREF,0).getBoolean("auto_carry",false);
    }
    static void setAutoCarry(Context c, boolean enabled) {
        c.getSharedPreferences(PREF,0).edit().putBoolean("auto_carry",enabled).apply();
        carry(c);
    }
    static synchronized void carry(Context c) {
        if(!autoCarry(c)) return;
        LocalDate today = LocalDate.now();
        ArrayList<Task> list = all(c);
        ArrayList<Task> changed = new ArrayList<>();
        for (Task t : list) if(!t.done && t.date.isBefore(today)) {
            t.date = today; changed.add(t);
        }
        if(changed.isEmpty()) return;
        save(c,list);
        for(Task t : changed) { Reminder.cancel(c,t.id); Reminder.schedule(c,t); }
    }
}
