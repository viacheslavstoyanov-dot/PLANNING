package ua.planning.tasks;
import android.content.*;
public final class RescheduleReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Reminder.scheduleAll(c); PlanningWidget.refresh(c); }
}
