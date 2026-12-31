package ua.planning.tasks;

import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class PlanningWidget extends AppWidgetProvider {
    private static final int[] ROW = {R.id.row_0,R.id.row_1,R.id.row_2,R.id.row_3,R.id.row_4};
    private static final int[] CHECK = {R.id.check_0,R.id.check_1,R.id.check_2,R.id.check_3,R.id.check_4};
    private static final int[] ITEM = {R.id.item_0,R.id.item_1,R.id.item_2,R.id.item_3,R.id.item_4};
    private static final int[] TITLE = {R.id.title_0,R.id.title_1,R.id.title_2,R.id.title_3,R.id.title_4};
    private static final int[] META = {R.id.meta_0,R.id.meta_1,R.id.meta_2,R.id.meta_3,R.id.meta_4};

    @Override public void onEnabled(Context c) { Reminder.scheduleAll(c); }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Store.carry(c); for(int id:ids) update(c,m,id);
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options) { update(c,m,id); }
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c,PlanningWidget.class))) update(c,m,id);
    }
    private static void update(Context c,AppWidgetManager m,int widgetId) {
        LocalDate today = LocalDate.now();
        List<Task> all = Store.all(c);
        List<Task> visible = new ArrayList<>();
        int done=0, count=0;
        for(Task t:all) {
            if(t.date.equals(today) || (!t.done && t.date.isBefore(today))) {
                count++; if(t.done) done++;
            }
            if(!t.done) visible.add(t);
        }
        visible.sort(Store.AGENDA);
        Bundle opts = m.getAppWidgetOptions(widgetId);
        int height = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,250);
        int limit = Math.min(5, Math.max(1,(height-105)/35));
        RemoteViews v = new RemoteViews(c.getPackageName(),R.layout.widget_planning);
        v.setTextViewText(R.id.widget_date,today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Task.UK)));
        v.setTextViewText(R.id.widget_count,done+"/"+count);
        v.setProgressBar(R.id.progress,100,count==0?0:Math.round(done*100f/count),false);
        v.setOnClickPendingIntent(R.id.header,Reminder.open(c,MainActivity.OPEN,null));
        v.setOnClickPendingIntent(R.id.open,Reminder.open(c,MainActivity.OPEN,null));
        v.setOnClickPendingIntent(R.id.add,Reminder.open(c,MainActivity.ADD,null));
        v.setOnClickPendingIntent(R.id.voice,Reminder.open(c,MainActivity.VOICE,null));
        v.setViewVisibility(R.id.empty,visible.isEmpty()?View.VISIBLE:View.GONE);
        for(int j=0;j<ROW.length;j++) {
            if(j >= visible.size() || j >= limit) { v.setViewVisibility(ROW[j],View.GONE); continue; }
            Task t=visible.get(j);
            v.setViewVisibility(ROW[j],View.VISIBLE);
            v.setTextViewText(TITLE[j],t.title);
            v.setTextViewText(META[j],t.compactMeta());
            // Priority remains explicit in compactMeta; keep every state in the monochrome palette.
            v.setTextColor(META[j], t.priority==Task.URGENT ? Color.WHITE : t.priority==Task.HIGH ? Color.rgb(238,238,238) : Color.rgb(220,220,220));
            v.setContentDescription(CHECK[j],"Виконати: "+t.title);
            v.setOnClickPendingIntent(CHECK[j],Reminder.done(c,t.id));
            v.setOnClickPendingIntent(ITEM[j],Reminder.open(c,MainActivity.EDIT,t.id));
        }
        m.updateAppWidget(widgetId,v);
    }
}
