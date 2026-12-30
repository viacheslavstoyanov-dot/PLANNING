package ua.planning.tasks;

import android.Manifest;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class MainActivity extends Activity {
    static final String OPEN="ua.planning.tasks.OPEN", ADD="ua.planning.tasks.ADD", VOICE="ua.planning.tasks.VOICE", EDIT="ua.planning.tasks.EDIT";
    private static final int SPEECH=70, PERMISSIONS=71;
    private static final int BG=0xfff6f6f1, INK=0xff172f28, GREEN=0xff173d32, GREEN2=0xff29765c, MINT=0xffd8ecce, MUTED=0xff63746c, LINE=0xffdce4db, WHITE=0xffffffff, RED=0xffad4135, AMBER=0xff955e09;
    private static final int TODAY=0, UPCOMING=1, ALL=2, ARCHIVE=3, DATE=4;
    private int filter=TODAY;
    private LocalDate selectedDate=LocalDate.now();
    private LinearLayout root;
    private boolean recognizing;
    private AlertDialog editorDialog;
    private static final DateTimeFormatter DATE_FMT=DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",Task.UK);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Reminder.scheduleAll(this);
        if(state != null) {
            filter=state.getInt("filter",TODAY); recognizing=state.getBoolean("recognizing",false);
            try {selectedDate=LocalDate.parse(state.getString("selectedDate"));} catch(Exception ignored){}
        }
        render();
        if(state==null) handle(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); out.putInt("filter",filter); out.putString("selectedDate",selectedDate.toString()); out.putBoolean("recognizing",recognizing);
    }
    @Override protected void onResume() {
        super.onResume();
        Reminder.scheduleAll(this);
        PlanningWidget.refresh(this);
        render();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent); handle(intent);
    }
    private void handle(Intent i) {
        if(i==null)return;
        String a=i.getAction();
        String id=i.getStringExtra(Reminder.EXTRA_ID);
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        if(VOICE.equals(a)) handler.post(this::voice);
        else if(ADD.equals(a)) handler.post(()->edit(new Task(),null));
        else if(EDIT.equals(a) && id!=null) {
            handler.post(()->{Task t=Store.get(this,id); if(t!=null) edit(t,null);});
        }
        // Prevent accidental replay on lifecycle changes.
        i.setAction(OPEN); i.removeExtra(Reminder.EXTRA_ID);
    }

    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private GradientDrawable outlined(int color,int radius,int stroke) {
        GradientDrawable g=shape(color,radius);g.setStroke(dp(1),stroke);return g;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView label(String text,float sp,int color,boolean bold) {
        TextView v=new TextView(this);v.setText(text);v.setTextSize(sp);v.setTextColor(color);v.setFontFeatureSettings("kern");
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        v.setIncludeFontPadding(true);return v;
    }
    private void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    private void addSpace(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void gap(LinearLayout l,int w){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(dp(w),1));}
    private TextView action(String text,int bg,int fg,int radius,View.OnClickListener click) {
        TextView t=label(text,15,fg,true); t.setGravity(Gravity.CENTER);t.setBackground(shape(bg,radius)); pad(t,12,10);
        t.setMinHeight(dp(48));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(click);return t;
    }
    private void render(){
        root=column();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(dp(18)+in.getSystemWindowInsetLeft(),dp(10)+in.getSystemWindowInsetTop(),dp(18)+in.getSystemWindowInsetRight(),dp(12)+in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(root);root.requestApplyInsets();
        if(Build.VERSION.SDK_INT<35) root.setPadding(dp(18),dp(10),dp(18),dp(12));

        LinearLayout top=row();
        LinearLayout brand=column();
        TextView appTitle=label("PLANNING",27,INK,true); brand.addView(appTitle);
        brand.addView(label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Task.UK)),13,MUTED,false));
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView calendar=action("Дати",WHITE,GREEN,14,v->chooseDay());calendar.setContentDescription("Календар і вибір дати");top.addView(calendar);
        gap(top,6);
        TextView settings=action("⚙",WHITE,GREEN,14,v->settings());settings.setTextSize(21);settings.setContentDescription("Налаштування");top.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top);addSpace(root,14);

        List<Task> all=Store.all(this);
        int total=0,done=0,overdue=0;
        LocalDate today=LocalDate.now();
        for(Task t:all) {
            if(t.date.equals(today)||(!t.done&&t.date.isBefore(today))) {total++;if(t.done)done++;}
            if(t.overdue())overdue++;
        }
        LinearLayout dashboard=column();dashboard.setBackground(shape(GREEN,22));pad(dashboard,18,14);
        LinearLayout overview=row();
        LinearLayout progressText=column(); progressText.addView(label("Сьогодні",15,0xffbcd6ca,false));progressText.addView(label(done+" із "+total+" виконано",23,WHITE,true));
        overview.addView(progressText,new LinearLayout.LayoutParams(0,-2,1));
        overview.addView(label(total==0?"0%":Math.round(done*100f/total)+"%",26,MINT,true));
        dashboard.addView(overview);addSpace(dashboard,10);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(total==0?0:Math.round(done*100f/total));
        bar.setProgressTintList(ColorStateList.valueOf(0xffc2e489));bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xff477063));dashboard.addView(bar,new LinearLayout.LayoutParams(-1,dp(7)));
        if(overdue>0){addSpace(dashboard,8);dashboard.addView(label("Прострочені завдання: "+overdue,13,0xffffd5a3,false));}
        root.addView(dashboard);addSpace(root,12);

        HorizontalScrollView tabs=new HorizontalScrollView(this);tabs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow=row();
        String[] tabNames={"Сьогодні","Майбутні","Усі","Архів"};
        for(int i=0;i<tabNames.length;i++) {
            final int f=i;
            TextView tab=action(tabNames[i],filter==i?MINT:BG,filter==i?GREEN: MUTED,20,v->{filter=f;render();});
            tab.setTextSize(13);pad(tab,13,7);tab.setMinHeight(dp(42));tabRow.addView(tab);gap(tabRow,3);
        }
        if(filter==DATE) {
            TextView tab=action(selectedDate.format(DateTimeFormatter.ofPattern("dd.MM",Task.UK)),MINT,GREEN,20,v->chooseDay());tab.setTextSize(13);tabRow.addView(tab);
        }
        tabs.addView(tabRow);root.addView(tabs);addSpace(root,8);

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout list=column();scroll.addView(list);
        ArrayList<Task> tasks=new ArrayList<>();
        for(Task t:all){
            boolean include=false;
            switch(filter) {
                case TODAY: include=!t.done&&!t.date.isAfter(today);break;
                case UPCOMING: include=!t.done&&t.date.isAfter(today);break;
                case ALL: include=!t.done;break;
                case ARCHIVE: include=t.done;break;
                case DATE: include=t.date.equals(selectedDate);break;
            }
            if(include)tasks.add(t);
        }
        if(filter==ARCHIVE) tasks.sort(Comparator.comparingLong((Task t)->t.completedAt).reversed());else tasks.sort(Store.AGENDA);
        String section=filter==TODAY?"На сьогодні":filter==UPCOMING?"Майбутні завдання":filter==ARCHIVE?"Виконані":filter==DATE?selectedDate.format(DATE_FMT):"Усі активні";
        TextView listTitle=label(section+"  ·  "+tasks.size(),15,INK,true);list.addView(listTitle);addSpace(list,9);
        if(tasks.isEmpty()){
            LinearLayout empty=column();empty.setGravity(Gravity.CENTER);pad(empty,22,30);
            TextView mark=label(filter==ARCHIVE?"✓":"＋",42,GREEN2,true);mark.setGravity(Gravity.CENTER);empty.addView(mark);
            TextView msg=label(filter==ARCHIVE?"Архів поки порожній":"Немає завдань",20,INK,true);msg.setGravity(Gravity.CENTER);empty.addView(msg);addSpace(empty,6);
            TextView hint=label(filter==ARCHIVE?"Виконані завдання з’являться тут.":"Додайте нове завдання вручну або голосом.",14,MUTED,false);hint.setGravity(Gravity.CENTER);empty.addView(hint);list.addView(empty);
        } else for(Task t:tasks) {list.addView(card(t));addSpace(list,8);}
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        addSpace(root,8);
        LinearLayout bottom=row();
        LinearLayout mic=row();mic.setGravity(Gravity.CENTER);mic.setBackground(shape(GREEN,18));pad(mic,14,12);
        ImageView micIcon=new ImageView(this);micIcon.setImageResource(R.drawable.ic_mic);micIcon.setColorFilter(MINT);
        mic.addView(micIcon,new LinearLayout.LayoutParams(dp(24),dp(24)));gap(mic,8);
        mic.addView(label("Голосом",16,WHITE,true));mic.setContentDescription("Додати завдання голосом");mic.setClickable(true);mic.setFocusable(true);mic.setOnClickListener(v->voice());mic.setOnLongClickListener(v->{typedVoice();return true;});
        bottom.addView(mic,new LinearLayout.LayoutParams(0,dp(58),1));
        gap(bottom,9);TextView add=action("+  Додати",MINT,GREEN,18,v->{Task t=new Task();if(filter==DATE)t.date=selectedDate;edit(t,null);});
        bottom.addView(add,new LinearLayout.LayoutParams(0,dp(58),1));root.addView(bottom);
    }
    private View card(Task t){
        LinearLayout outer=row();outer.setBackground(outlined(WHITE,17,LINE));pad(outer,9,8);
        View stripe=new View(this);stripe.setBackground(shape(t.priority==Task.URGENT?RED:t.priority==Task.HIGH?0xffdca348:GREEN2,4));
        outer.addView(stripe,new LinearLayout.LayoutParams(dp(4),dp(46)));gap(outer,5);
        TextView check=action(t.done?"✓":"□",t.done?MINT:WHITE,GREEN2,14,v->{
            if(t.done)Store.restore(this,t.id);else Store.complete(this,t.id);
            render();
        });
        check.setTextSize(25);check.setContentDescription(t.done?"Відновити завдання":"Позначити виконаним");pad(check,1,3);
        outer.addView(check,new LinearLayout.LayoutParams(dp(44),dp(48)));
        LinearLayout content=column();content.setGravity(Gravity.CENTER_VERTICAL);pad(content,3,2);
        TextView title=label(t.title,16,INK,true);
        if(t.done)title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        content.addView(title);content.addView(label(t.compactMeta(),12,t.overdue()?RED:t.priority==Task.HIGH?AMBER:MUTED,false));
        if(!t.note.isEmpty()){TextView note=label(t.note,12,MUTED,false);note.setMaxLines(2);note.setEllipsize(android.text.TextUtils.TruncateAt.END);content.addView(note);}
        if(!t.repeat.equals(Task.NONE))content.addView(label("↻ "+t.repeatName(),11,GREEN2,false));
        content.setClickable(true);content.setOnClickListener(v->edit(t,null));outer.addView(content,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=action("⋯",WHITE,MUTED,12,v->taskMenu(t));more.setTextSize(22);more.setContentDescription("Дії завдання");pad(more,1,3);outer.addView(more,new LinearLayout.LayoutParams(dp(37),dp(48)));
        return outer;
    }
    private void taskMenu(Task t){
        String[] items=t.done?new String[]{"Редагувати","Відновити","Видалити"}:new String[]{"Редагувати","Перенести на завтра","Позначити виконаним","Видалити"};
        new AlertDialog.Builder(this).setTitle(t.title).setItems(items,(d,i)->{
            if(i==0)edit(t,null);
            else if(i==items.length-1)confirmDelete(t);
            else if(t.done){Store.restore(this,t.id);render();}
            else if(i==1){Task n=t.copy();n.date=LocalDate.now().plusDays(1);Store.upsert(this,n);render();}
            else {Store.complete(this,t.id);render();}
        }).show();
    }
    private void confirmDelete(Task t){
        new AlertDialog.Builder(this).setTitle("Видалити завдання?").setMessage(t.title).setNegativeButton("Скасувати",null)
                .setPositiveButton("Видалити",(d,w)->{Store.delete(this,t.id);render();}).show();
    }
    private void chooseDay(){
        LocalDate d=filter==DATE?selectedDate:LocalDate.now();
        new DatePickerDialog(this,(v,y,m,day)->{selectedDate=LocalDate.of(y,m+1,day);filter=DATE;render();},d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();
    }
    private EditText input(String initial,String hint,boolean multi){
        EditText e=new EditText(this);e.setText(initial);e.setHint(hint);e.setTextSize(16);e.setTextColor(INK);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        if(!multi)e.setSingleLine(true);else e.setMinLines(2);
        return e;
    }
    private void field(LinearLayout l,String text,View v){
        addSpace(l,9);l.addView(label(text,12,MUTED,true));l.addView(v,new LinearLayout.LayoutParams(-1,-2));
    }
    private Spinner picker(String[] options,int selected){
        Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(selected);s.setMinimumHeight(dp(45));return s;
    }
    private void edit(Task original,String spoken){
        if(isFinishing())return;
        if(editorDialog!=null&&editorDialog.isShowing())editorDialog.dismiss();
        Task t=original.copy();
        ScrollView scroll=new ScrollView(this);LinearLayout l=column();pad(l,20,10);scroll.addView(l);
        if(spoken!=null){TextView captured=label("Розпізнано: "+spoken,14,GREEN,true);pad(captured,10,10);captured.setBackground(shape(MINT,12));l.addView(captured);}
        EditText title=input(t.title,"Наприклад: підготувати документи",false);field(l,"Назва завдання",title);
        EditText note=input(t.note,"Додаткові деталі",true);field(l,"Нотатка",note);
        TextView date=action(t.date.format(DATE_FMT),MINT,GREEN,12,v->{});
        date.setOnClickListener(v->new DatePickerDialog(this,(p,y,m,d)->{t.date=LocalDate.of(y,m+1,d);date.setText(t.date.format(DATE_FMT));},t.date.getYear(),t.date.getMonthValue()-1,t.date.getDayOfMonth()).show());
        field(l,"Дата виконання",date);
        LinearLayout times=row();
        TextView time=action(timeLabel(t),MINT,GREEN,12,v->{});
        times.addView(time,new LinearLayout.LayoutParams(0,-2,1));gap(times,7);
        TextView noTime=action("Без часу",BG,MUTED,12,v->{});
        times.addView(noTime,new LinearLayout.LayoutParams(-2,-2));field(l,"Час",times);
        Switch reminder=new Switch(this);reminder.setText("Звукове нагадування");reminder.setTextColor(INK);reminder.setChecked(t.remind&&t.hasTime);
        time.setOnClickListener(v->new TimePickerDialog(this,(p,h,m)->{t.time=LocalTime.of(h,m);t.hasTime=true;time.setText(timeLabel(t));reminder.setChecked(true);},t.time.getHour(),t.time.getMinute(),true).show());
        noTime.setOnClickListener(v->{t.hasTime=false;reminder.setChecked(false);time.setText(timeLabel(t));});
        reminder.setOnCheckedChangeListener((b,on)->{t.remind=on;if(on&&!t.hasTime){t.hasTime=true;time.setText(timeLabel(t));}});
        addSpace(l,9);l.addView(reminder);
        Spinner priority=picker(new String[]{"Звичайний","Високий","Терміново"},t.priority);field(l,"Пріоритет",priority);
        String[] reps={Task.NONE,Task.DAILY,Task.WEEKLY,Task.MONTHLY};
        Spinner repeat=picker(new String[]{"Не повторювати","Щодня","Щотижня","Щомісяця"},Math.max(0,Arrays.asList(reps).indexOf(t.repeat)));field(l,"Повторення",repeat);
        if(t.done){addSpace(l,8);l.addView(label("Завдання в архіві. Щоб активувати, відновіть його.",12,MUTED,false));}
        addSpace(l,10);
        boolean existing=Store.get(this,t.id)!=null;
        editorDialog=new AlertDialog.Builder(this).setTitle(spoken!=null?"Перевірте голосове введення":existing?"Редагувати завдання":"Нове завдання")
                .setView(scroll).setNegativeButton("Скасувати",null).setPositiveButton("Зберегти",null).create();
        editorDialog.setOnShowListener(d->editorDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=title.getText().toString().trim();
            if(value.isEmpty()){title.setError("Введіть назву");return;}
            t.title=value;t.note=note.getText().toString().trim();t.priority=priority.getSelectedItemPosition();t.repeat=reps[repeat.getSelectedItemPosition()];
            t.remind=reminder.isChecked()&&t.hasTime;
            if(!t.done&&t.remind&&t.dueMillis()<=System.currentTimeMillis()){
                new AlertDialog.Builder(this).setTitle("Час уже минув").setMessage("Зберегти завдання можна, але нагадування на минулий час не спрацює.")
                        .setNegativeButton("Змінити час",null).setPositiveButton("Зберегти",(a,b)->saveTask(t)).show();
            } else saveTask(t);
        }));
        editorDialog.show();
        if(editorDialog.getWindow()!=null) editorDialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    private String timeLabel(Task t){return t.hasTime?t.time.format(DateTimeFormatter.ofPattern("HH:mm")):"Обрати час";}
    private void saveTask(Task t){
        try{
            Store.upsert(this,t);
            if(editorDialog!=null)editorDialog.dismiss();
            if(!t.done)filter=t.date.isAfter(LocalDate.now())?UPCOMING:TODAY;
            render();Toast.makeText(this,"Завдання збережено",Toast.LENGTH_SHORT).show();
            if(t.remind&&!t.done)requestNotifications();
        }catch(Exception e){Toast.makeText(this,"Не вдалося зберегти: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }

    private void voice(){
        if(recognizing)return;
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"uk-UA");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"uk-UA");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,"Скажіть завдання українською");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,getPreferences(0).getBoolean("offline_speech",false));
        try {
            recognizing=true;startActivityForResult(i,SPEECH);
        }catch(ActivityNotFoundException|SecurityException e) {
            recognizing=false;
            new AlertDialog.Builder(this).setTitle("Голосове введення недоступне")
                    .setMessage("Увімкніть або встановіть системний сервіс розпізнавання мовлення з українською мовою. Поки що можна ввести фразу текстом.")
                    .setPositiveButton("Ввести фразу",(d,w)->typedVoice()).setNegativeButton("Скасувати",null).show();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=SPEECH)return;
        recognizing=false;
        if(result!=RESULT_OK || data==null)return;
        ArrayList<String> phrases=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(phrases==null||phrases.isEmpty()||phrases.get(0).trim().isEmpty()){
            Toast.makeText(this,"Не вдалося розпізнати фразу. Спробуйте знову.",Toast.LENGTH_LONG).show();return;
        }
        handlePhrase(phrases.get(0));
    }
    private void typedVoice(){
        EditText field=input("","Завтра о дев'ятій підготувати наказ",true);
        LinearLayout l=column();pad(l,18,8);l.addView(field);
        new AlertDialog.Builder(this).setTitle("Введіть фразу").setView(l).setNegativeButton("Скасувати",null)
                .setPositiveButton("Розпізнати",(d,w)->handlePhrase(field.getText().toString())).show();
    }
    private void handlePhrase(String phrase){
        VoiceParser.Result r=VoiceParser.parse(phrase);
        if(r.command==VoiceParser.Command.ADD){edit(r.task,r.spoken);return;}
        chooseVoiceTask(r);
    }
    private void chooseVoiceTask(VoiceParser.Result r){
        ArrayList<Task> active=new ArrayList<>();
        for(Task t:Store.all(this))if(!t.done)active.add(t);
        if(active.isEmpty()){new AlertDialog.Builder(this).setTitle("Немає активних завдань").setMessage("Розпізнано: "+r.spoken).setPositiveButton("Добре",null).show();return;}
        String q=r.task.title.toLowerCase(Task.UK);
        ArrayList<Task> exact=new ArrayList<>(),partial=new ArrayList<>();
        for(Task t:active){String text=t.title.toLowerCase(Task.UK);if(text.equals(q))exact.add(t);else if(!q.isEmpty()&&(text.contains(q)||q.contains(text)))partial.add(t);}
        if(exact.size()==1){voiceAction(r,exact.get(0));return;}
        ArrayList<Task> candidates=!exact.isEmpty()?exact:!partial.isEmpty()?partial:active;
        candidates.sort(Store.AGENDA);
        String[] names=new String[candidates.size()];for(int i=0;i<names.length;i++)names[i]=candidates.get(i).title+" · "+candidates.get(i).compactMeta();
        new AlertDialog.Builder(this).setTitle("Оберіть потрібне завдання").setItems(names,(d,i)->voiceAction(r,candidates.get(i))).setNegativeButton("Скасувати",null).show();
    }
    private void voiceAction(VoiceParser.Result r,Task original){
        if(r.command==VoiceParser.Command.COMPLETE){
            new AlertDialog.Builder(this).setTitle("Позначити виконаним?").setMessage(original.title+"\n\nРозпізнано: "+r.spoken)
                    .setNegativeButton("Скасувати",null).setPositiveButton("Виконано",(d,w)->{Store.complete(this,original.id);render();}).show();
            return;
        }
        Task t=original.copy();
        if(r.dateSpecified)t.date=r.task.date;
        if(r.timeSpecified){
            t.time=r.task.time;t.hasTime=true;t.remind=true;
            if(!r.dateSpecified&&t.date.isBefore(LocalDate.now())) t.date=r.task.date;
        }
        if(r.prioritySpecified)t.priority=r.task.priority;
        if(r.repeatSpecified)t.repeat=r.task.repeat;
        edit(t,r.spoken);
    }
    private void requestNotifications(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSIONS);
        else if(!Reminder.exact(this)) Toast.makeText(this,"Для точного часу дозвольте будильники в налаштуваннях PLANNING.",Toast.LENGTH_LONG).show();
    }
    @Override public void onRequestPermissionsResult(int request,String[] perms,int[] results){
        super.onRequestPermissionsResult(request,perms,results);
        if(request==PERMISSIONS){
            Reminder.scheduleAll(this);
            if(results.length==0||results[0]!=PackageManager.PERMISSION_GRANTED)Toast.makeText(this,"Без дозволу сповіщення не відображатимуться.",Toast.LENGTH_LONG).show();
        }
    }
    private void settings(){
        LinearLayout l=column();pad(l,20,8);
        boolean enabled=getSystemService(NotificationManager.class).areNotificationsEnabled();
        l.addView(label("Сповіщення: "+(enabled?"дозволено":"вимкнено"),14,INK,true));
        l.addView(action("Налаштувати сповіщення",MINT,GREEN,12,v->{
            Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);
        }));
        addSpace(l,12);
        l.addView(label("Точні нагадування: "+(Reminder.exact(this)?"дозволено":"можлива затримка"),14,INK,true));
        if(Build.VERSION.SDK_INT>=31&&!Reminder.exact(this)) l.addView(action("Дозволити точні нагадування",MINT,GREEN,12,v->{
            try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"Дозвольте «Будильники й нагадування» у системних налаштуваннях.",Toast.LENGTH_LONG).show();}
        }));
        addSpace(l,12);
        Switch carry=new Switch(this);carry.setText("Переносити невиконані на сьогодні");carry.setChecked(Store.autoCarry(this));
        carry.setOnCheckedChangeListener((b,on)->{Store.setAutoCarry(this,on);PlanningWidget.refresh(this);render();});l.addView(carry);
        l.addView(label("Якщо увімкнено, прострочені дати стають сьогоднішніми. Час завдання не змінюється.",12,MUTED,false));
        addSpace(l,12);
        Switch offline=new Switch(this);offline.setText("Надавати перевагу офлайн-розпізнаванню");offline.setChecked(getPreferences(0).getBoolean("offline_speech",false));
        offline.setOnCheckedChangeListener((b,on)->getPreferences(0).edit().putBoolean("offline_speech",on).apply());l.addView(offline);
        addSpace(l,14);
        l.addView(action("Додати віджет на головний екран",GREEN,WHITE,12,v->{
            AppWidgetManager m=AppWidgetManager.getInstance(this);
            if(m.isRequestPinAppWidgetSupported()) m.requestPinAppWidget(new ComponentName(this,PlanningWidget.class),null,null);
            else Toast.makeText(this,"Утримуйте головний екран → Віджети → PLANNING.",Toast.LENGTH_LONG).show();
        }));
        addSpace(l,8);
        l.addView(action("Розпізнати фразу з тексту",MINT,GREEN,12,v->typedVoice()));
        addSpace(l,10);l.addView(label("Завдання зберігаються локально. Для голосового введення використовується системне розпізнавання мовлення; воно може надсилати мовлення до постачальника сервісу. Можливість роботи без інтернету залежить від установлених мовних пакетів.",12,MUTED,false));
        new AlertDialog.Builder(this).setTitle("Налаштування").setView(l).setPositiveButton("Готово",(d,w)->render()).show();
    }
}
