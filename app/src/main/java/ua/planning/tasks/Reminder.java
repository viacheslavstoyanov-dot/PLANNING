package ua.planning.tasks;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import java.time.*;
import java.util.List;

final class Reminder {
    static final String CHANNEL = "planning_reminders";
    static final String EXTRA_ID = "task_id";
    static final String FIRE = "ua.planning.tasks.REMINDER";
    static final String TICK = "ua.planning.tasks.DAY_CHANGE";
    static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    static void channel(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL,"Нагадування про завдання",NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Звукові сповіщення про заплановані завдання");
        channel.enableVibration(true);
        nm.createNotificationChannel(channel);
    }
    private static PendingIntent alarm(Context c, String id) {
        return PendingIntent.getBroadcast(c,0,new Intent(c,ReminderReceiver.class).setAction(FIRE)
                .setData(Uri.parse("planning://alarm/" + id)).putExtra(EXTRA_ID,id),FLAGS);
    }
    static boolean exact(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }
    static void schedule(Context c,Task t) {
        if(t.done || !t.remind || !t.hasTime || t.dueMillis() <= System.currentTimeMillis()) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            if(exact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.dueMillis(),alarm(c,t.id));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.dueMillis(),alarm(c,t.id));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.dueMillis(),alarm(c,t.id));
        }
    }
    static void cancel(Context c,String id) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c,id));
        c.getSystemService(NotificationManager.class).cancel(id,1);
    }
    static void scheduleAll(Context c) {
        channel(c);
        Store.carry(c);
        for(Task t : Store.all(c)) schedule(c,t);
        midnight(c);
    }
    static void midnight(Context c) {
        long at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        PendingIntent pi = PendingIntent.getBroadcast(c,0,new Intent(c,ReminderReceiver.class).setAction(TICK),FLAGS);
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
    }
    static Intent activity(Context c,String action,String id) {
        Intent i = new Intent(c,MainActivity.class).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if(id != null) i.setData(Uri.parse("planning://task/" + id)).putExtra(EXTRA_ID,id);
        return i;
    }
    static PendingIntent open(Context c,String action,String id) {
        return PendingIntent.getActivity(c,0,activity(c,action,id),FLAGS);
    }
    static PendingIntent done(Context c,String id) {
        return PendingIntent.getBroadcast(c,0,new Intent(c,WidgetAction.class).setAction(WidgetAction.COMPLETE)
                .setData(Uri.parse("planning://complete/" + id)).putExtra(EXTRA_ID,id),FLAGS);
    }
}
