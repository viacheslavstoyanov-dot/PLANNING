package ua.planning.tasks;
import java.time.*;
class ParserTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
  LocalDateTime now=LocalDateTime.of(2026,12,30,14,15);
  String[] samples={"Завтра о дев’ятій підготувати наказ","Через 30 хвилин нагадати зателефонувати","Щопонеділка о восьмій перевіряти реєстр","У п'ятницю підготувати звіт, високий пріоритет","Відмітити підготовку наказу як виконану","Перенеси перевірку реєстру на завтра о 15:30","Нагадати 15 січня о 11:00 перевірити документи","Щодня о восьмій ранку перевірити пошту","О дев'ятій тридцять підготувати документи","Через п'ятдесят п'ять хвилин почати роботу"};
  for(String s:samples){VoiceParser.Result r=VoiceParser.parse(s,now);System.out.printf("%s | %s | %s %s | %s | %s | p%d%n",s,r.task.title,r.task.date,r.task.hasTime?r.task.time:"—",r.task.repeat,r.command,r.task.priority);}
  var a=VoiceParser.parse(samples[0],now);check(a.task.title.equals("Підготувати наказ")&&a.task.date.equals(now.toLocalDate().plusDays(1))&&a.task.time.equals(LocalTime.of(9,0)),"tomorrow word hour");
  var b=VoiceParser.parse(samples[1],now);check(b.task.title.equals("Зателефонувати")&&b.task.time.equals(LocalTime.of(14,45)),"relative time");
  var c=VoiceParser.parse(samples[2],now);check(c.task.repeat.equals(Task.WEEKLY)&&c.task.date.getDayOfWeek().equals(DayOfWeek.MONDAY)&&c.task.time.equals(LocalTime.of(8,0)),"weekly");
  var d=VoiceParser.parse(samples[3],now);check(d.task.priority==Task.HIGH&&d.task.date.getDayOfWeek()==DayOfWeek.FRIDAY,"weekday priority");
  check(VoiceParser.parse(samples[4],now).command==VoiceParser.Command.COMPLETE,"complete");
  var e=VoiceParser.parse(samples[5],now);check(e.command==VoiceParser.Command.MOVE&&e.task.title.equals("Перевірку реєстру")&&e.task.time.equals(LocalTime.of(15,30)),"move");
  check(VoiceParser.parse(samples[6],now).task.date.equals(LocalDate.of(2027,1,15)),"month");
  check(VoiceParser.parse(samples[8],now).task.time.equals(LocalTime.of(9,30)),"word minutes");
  check(VoiceParser.parse(samples[9],now).task.time.equals(LocalTime.of(15,10)),"word relative minutes");
  System.out.println("Parser assertions passed");
 }
}
