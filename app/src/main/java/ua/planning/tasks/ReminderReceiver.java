package ua.planning.tasks;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        if(Reminder.TICK.equals(i.getAction())) {
            Reminder.scheduleAll(c); PlanningWidget.refresh(c); return;
        }
        if(!Reminder.FIRE.equals(i.getAction())) return;
        Task t = Store.get(c,i.getStringExtra(Reminder.EXTRA_ID));
        if(t == null || t.done || !t.remind || !t.hasTime) return;
        // Guard against stale pending intents following edits.
        if(t.dueMillis() > System.currentTimeMillis()+10000) { Reminder.schedule(c,t); return; }
        Reminder.channel(c);
        if(Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        Notification n = new Notification.Builder(c,Reminder.CHANNEL)
                .setSmallIcon(R.drawable.ic_notification).setContentTitle(t.title)
                .setContentText(t.note.isEmpty() ? "Час виконати завдання" : t.note)
                .setStyle(new Notification.BigTextStyle().bigText(t.note.isEmpty() ? "Час виконати завдання" : t.note))
                .setContentIntent(Reminder.open(c,MainActivity.EDIT,t.id))
                .addAction(new Notification.Action.Builder(R.drawable.ic_notification,"Виконано",Reminder.done(c,t.id)).build())
                .setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER).setShowWhen(true).build();
        c.getSystemService(NotificationManager.class).notify(t.id,1,n);
        PlanningWidget.refresh(c);
    }
}
