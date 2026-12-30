package ua.planning.tasks;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** A deterministic Ukrainian phrase parser. Uncertain input is always editable. */
final class VoiceParser {
    enum Command { ADD, COMPLETE, MOVE, EDIT }
    static final class Result {
        final Task task = new Task();
        Command command = Command.ADD;
        boolean dateSpecified, timeSpecified, prioritySpecified, repeatSpecified;
        String spoken = "";
    }
    static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    static Pattern p(String expr) { return Pattern.compile(expr, FLAGS); }
    static String normalize(String str) {
        return str == null ? "" : str.replace('’','\'').replace('ʼ','\'').replace('‘','\'').trim().replaceAll("\\s+"," ");
    }
    private static String cut(String s,Matcher m) {
        return (s.substring(0,m.start())+" "+s.substring(m.end())).replaceAll("\\s+"," ").trim();
    }
    private static String[] HOURS = {
        "нульовій|нуль|опівночі", "першій|одній|одна|один", "другій|дві|два", "третій|три",
        "четвертій|чотири", "п'ятій|п'ять", "шостій|шість", "сьомій|сім", "восьмій|вісім",
        "дев'ятій|дев'ять", "десятій|десять", "одинадцятій|одинадцять", "дванадцятій|дванадцять",
        "тринадцятій|тринадцять", "чотирнадцятій|чотирнадцять", "п'ятнадцятій|п'ятнадцять",
        "шістнадцятій|шістнадцять", "сімнадцятій|сімнадцять", "вісімнадцятій|вісімнадцять",
        "дев'ятнадцятій|дев'ятнадцять", "двадцятій|двадцять", "двадцять першій|двадцять одна|двадцять один",
        "двадцять другій|двадцять дві|двадцять два", "двадцять третій|двадцять три"
    };
    private static String hourRegex() {
        List<String> forms=new ArrayList<>();
        for(String v:HOURS) forms.addAll(Arrays.asList(v.split("\\|")));
        forms.sort(Comparator.comparingInt(String::length).reversed());
        return String.join("|",forms);
    }
    private static final String HOUR = hourRegex();
    private static int number(String n) {
        if(n==null) return -1;
        n = n.toLowerCase(Task.UK).trim();
        try { return Integer.parseInt(n); } catch(Exception ignored) {}
        for(int i=0;i<HOURS.length;i++) if(p("^(?:"+HOURS[i]+")$").matcher(n).matches()) return i;
        String[] tens={"тридцять","сорок","п'ятдесят"};
        for(int i=0;i<tens.length;i++) {
            int base=30+i*10;
            if(n.equals(tens[i])) return base;
            if(n.startsWith(tens[i]+" ")) {
                int rest=number(n.substring(tens[i].length()+1));
                if(rest>=1 && rest<=9) return base+rest;
            }
        }
        if(n.startsWith("двадцять ")) {
            int rest=number(n.substring(9));
            if(rest>=1 && rest<=9) return 20+rest;
        }
        if(n.equals("пів")) return 30;
        return -1;
    }
    private static final String NUM = "(?:\\d{1,3}|(?:п'ятдесят|сорок|тридцять|двадцять)(?: (?:один|одна|дві|два|три|чотири|п'ять|шість|сім|вісім|дев'ять))?|"+HOUR+")";
    static Result parse(String speech) { return parse(speech,LocalDateTime.now()); }
    static Result parse(String speech,LocalDateTime now) {
        Result r = new Result();
        r.spoken = normalize(speech);
        r.task.date=now.toLocalDate();
        String s = r.spoken;
        Matcher m = p("^(?:відмітити|відміть|позначити|познач|виконано|завершити|заверши)\\s+").matcher(s);
        if(m.find()) {
            r.command=Command.COMPLETE; s=cut(s,m);
            s=s.replaceFirst("(?iu)\\s+(?:як\\s+)?виконан(?:е|у|им|ою|ий|им завданням)\\s*[.!]?$","");
            r.task.title=clean(s); return r;
        }
        m=p("^(?:перенеси|перенести|відклади|відкласти)\\s+").matcher(s);
        if(m.find()) { r.command=Command.MOVE; s=cut(s,m); }
        else {
            m=p("^(?:редагуй|редагувати|зміни|змінити)\\s+").matcher(s);
            if(m.find()) { r.command=Command.EDIT; s=cut(s,m); }
        }
        m=p("(?<![\\p{L}])(?:терміново|терміновий пріоритет|критичний пріоритет)(?![\\p{L}])").matcher(s);
        if(m.find()) { r.task.priority=Task.URGENT; r.prioritySpecified=true; s=cut(s,m); }
        else {
            m=p("(?<![\\p{L}])(?:високий пріоритет|важливе завдання|важливо)(?![\\p{L}])").matcher(s);
            if(m.find()) { r.task.priority=Task.HIGH; r.prioritySpecified=true; s=cut(s,m); }
        }
        String[] weekdays={"понеділ(?:ок|ка)","вівтор(?:ок|ка)","серед(?:у|а|и)","четвер(?:га)?","п'ятниц(?:ю|я|і)","субот(?:у|а|и)","неділ(?:ю|я|і)"};
        String[] repetitions={"(?:щодня|кожного дня|кожен день|щоденно)","(?:щотижня|кожного тижня|кожен тиждень)","(?:щомісяця|кожного місяця|кожен місяць)"};
        String[] repeatValues={Task.DAILY,Task.WEEKLY,Task.MONTHLY};
        for(int i=0;i<repetitions.length;i++) {
            m=p("(?<![\\p{L}])"+repetitions[i]+"(?![\\p{L}])").matcher(s);
            if(m.find()) { r.task.repeat=repeatValues[i]; r.repeatSpecified=true; s=cut(s,m); break; }
        }
        for(int i=0;i<weekdays.length;i++) {
            m=p("(?<![\\p{L}])(?:що\\s*|кожн(?:ого|у|ої)\\s+)"+weekdays[i]+"(?![\\p{L}])").matcher(s);
            if(m.find()) {
                r.task.repeat=Task.WEEKLY; r.repeatSpecified=true;
                int diff=(i+1-now.getDayOfWeek().getValue()+7)%7;
                r.task.date=now.toLocalDate().plusDays(diff); r.dateSpecified=true;
                s=cut(s,m); break;
            }
        }
        m=p("(?<![\\p{L}])через\\s+("+NUM+")\\s*(хвилин(?:у|и)?|хв|годин(?:у|и)?|год|дн(?:і|ів)|день|тиж(?:день|ні|нів))(?![\\p{L}])").matcher(s);
        if(m.find()) {
            int n=number(m.group(1));
            if(n>=0 && n<=999) {
                String unit=m.group(2).toLowerCase(Task.UK);
                LocalDateTime due=unit.startsWith("хв")?now.plusMinutes(n):unit.startsWith("год")?now.plusHours(n):unit.startsWith("тиж")?now.plusWeeks(n):now.plusDays(n);
                r.task.date=due.toLocalDate(); r.dateSpecified=true;
                r.task.time=due.toLocalTime().withSecond(0).withNano(0); r.timeSpecified=true;
                r.task.hasTime=true; r.task.remind=true;
                s=cut(s,m);
            }
        }
        if(!r.dateSpecified) {
            m=p("(?<![\\p{L}])(?:(?:на|до)\\s+)?(післязавтра|завтра|сьогодні)(?![\\p{L}])").matcher(s);
            if(m.find()) {
                String day=m.group(1).toLowerCase(Task.UK);
                r.task.date=now.toLocalDate().plusDays(day.equals("сьогодні")?0:day.equals("завтра")?1:2);
                r.dateSpecified=true; s=cut(s,m);
            } else {
                m=p("(?<![\\d.])(?:(?:на|до)\\s+)?(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{4}|\\d{2}))?(?![\\d.])").matcher(s);
                if(m.find() && !p("(?:^|\\s)(?:о|об)\\s*$").matcher(s.substring(0,m.start())).find()) {
                    try {
                        int y=m.group(3)==null?now.getYear():Integer.parseInt(m.group(3));
                        if(y<100)y+=2000;
                        LocalDate d=LocalDate.of(y,Integer.parseInt(m.group(2)),Integer.parseInt(m.group(1)));
                        if(m.group(3)==null && d.isBefore(now.toLocalDate())) d=d.plusYears(1);
                        r.task.date=d; r.dateSpecified=true; s=cut(s,m);
                    } catch(Exception ignored) {}
                }
            }
        }
        if(!r.dateSpecified) {
            String[] months={"січня","лютого","березня","квітня","травня","червня","липня","серпня","вересня","жовтня","листопада","грудня"};
            m=p("(?<![\\d\\p{L}])(?:(?:на|до)\\s+)?(\\d{1,2})\\s+("+String.join("|",months)+")(?:\\s+(\\d{4})(?:\\s+року)?)?(?![\\p{L}])").matcher(s);
            if(m.find()) try {
                int month=Arrays.asList(months).indexOf(m.group(2).toLowerCase(Task.UK))+1;
                int year=m.group(3)==null?now.getYear():Integer.parseInt(m.group(3));
                LocalDate d=LocalDate.of(year,month,Integer.parseInt(m.group(1)));
                if(m.group(3)==null && d.isBefore(now.toLocalDate())) d=d.plusYears(1);
                r.task.date=d;r.dateSpecified=true;s=cut(s,m);
            } catch(Exception ignored) {}
        }
        if(!r.dateSpecified) {
            for(int i=0;i<weekdays.length;i++) {
                m=p("(?<![\\p{L}])(?:(?:у|в|на)\\s+)?(?:(наступн(?:ий|у|ого|ої))\\s+)?"+weekdays[i]+"(?![\\p{L}])").matcher(s);
                if(m.find()) {
                    int diff=(i+1-now.getDayOfWeek().getValue()+7)%7;
                    if(m.group(1)!=null && diff==0)diff=7;
                    r.task.date=now.toLocalDate().plusDays(diff); r.dateSpecified=true; s=cut(s,m); break;
                }
            }
        }
        if(!r.timeSpecified) {
            m=p("(?<![\\p{L}\\d])(?:(?:о|об|на)\\s+)?(\\d{1,2})[:.](\\d{2})(?:\\s*(ранку|вечора|дня|ночі))?(?![\\d])").matcher(s);
            if(m.find()) {
                int h=Integer.parseInt(m.group(1)), min=Integer.parseInt(m.group(2));
                if(setTime(r,h,min,m.group(3))) s=cut(s,m);
            }
        }
        if(!r.timeSpecified) {
            m=p("(?<![\\p{L}])(?:о|об)\\s+(\\d{1,2}|"+HOUR+")(?:\\s+("+NUM+"))?(?:\\s+(ранку|вечора|дня|ночі))?(?![\\p{L}\\d])").matcher(s);
            if(m.find()) {
                int h=number(m.group(1)), min=m.group(2)==null?0:number(m.group(2));
                if(setTime(r,h,min,m.group(3))) s=cut(s,m);
            }
        }
        if(!r.timeSpecified) {
            m=p("(?<![\\p{L}])(?:опівдні|опівночі)(?![\\p{L}])").matcher(s);
            if(m.find()) { setTime(r,m.group().equalsIgnoreCase("опівдні")?12:0,0,null); s=cut(s,m); }
        }
        if(r.timeSpecified && !r.dateSpecified && r.task.dueMillis() < now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            r.task.date=now.toLocalDate().plusDays(1);
        if(r.command==Command.ADD) {
            s=s.replaceFirst("(?iu)^(?:додай завдання|додати завдання|створи завдання|створити завдання|запиши|нагадати мені|нагадай мені|нагадати|нагадай)\\s*[:,-]?\\s*", "");
        }
        r.task.title=clean(s);
        return r;
    }
    private static boolean setTime(Result r,int h,int min,String period) {
        if(period!=null) {
            String x=period.toLowerCase(Task.UK);
            if((x.equals("вечора")||x.equals("дня"))&&h<12)h+=12;
            if((x.equals("ночі")||x.equals("ранку"))&&h==12)h=0;
        }
        if(h<0||h>23||min<0||min>59)return false;
        r.task.time=LocalTime.of(h,min);r.task.hasTime=true;r.task.remind=true;r.timeSpecified=true;return true;
    }
    private static String clean(String str) {
        String s = str.replaceAll("^[\\s,.:;–—-]+|[\\s,.:;!?–—-]+$","").replaceAll("\\s+"," ").trim();
        s=s.replaceFirst("(?iu)^(?:нагадати|нагадай)\\s+", "");
        s=s.replaceFirst("(?iu)\\s+(?:на|о|об|у|в|до)$", "");
        if(!s.isEmpty()) s=s.substring(0,1).toUpperCase(Task.UK)+s.substring(1);
        return s;
    }
}
