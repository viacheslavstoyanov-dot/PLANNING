package ua.planning.tasks;
import android.content.*;
import android.widget.Toast;
public final class WidgetAction extends BroadcastReceiver {
    static final String COMPLETE = "ua.planning.tasks.COMPLETE";
    @Override public void onReceive(Context c,Intent i) {
        if(!COMPLETE.equals(i.getAction())) return;
        String id = i.getStringExtra(Reminder.EXTRA_ID);
        if(id != null) { Store.complete(c,id); Toast.makeText(c,"Виконано",Toast.LENGTH_SHORT).show(); }
    }
}
