package com.lifeos.daily;

import java.time.*;
import java.util.*;

// Pure scheduling policy, independent of Android and suitable for JVM tests.
final class ReminderPlan {
 static final class Entry {
  long id, at, completedAt;
  int type;
  String title="", date="", time="", habitTime="";
  boolean done;
  double value, target;
  Set<String> days=new HashSet<>();
 }
 static final class Options {
  boolean tasks=true, habits=true, goals=true, focus=true, journal=false;
  String taskTime="09:00", habitTime="20:00", journalTime="21:00";
 }
 static final class Event {
  final String key, channel, title, body;
  final long at;
  final int tab;
  Event(String key,long at,String channel,String title,String body,int tab){
   this.key=key;this.at=at;this.channel=channel;this.title=title;this.body=body;this.tab=tab;
  }
 }
 static LocalTime time(String value,String fallback){
  try{return LocalTime.parse(value);}catch(Exception e){return LocalTime.parse(fallback);}
 }
 static long timestamp(LocalDate date,LocalTime time,ZoneId zone){
  return date.atTime(time).atZone(zone).toInstant().toEpochMilli();
 }
 static String dateOf(long at,ZoneId zone){return Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString();}
 static String description(List<Entry> list){
  StringJoiner names=new StringJoiner(", ");
  for(int i=0;i<Math.min(3,list.size());i++)names.add(list.get(i).title);
  return names.toString()+(list.size()>3?" + "+(list.size()-3)+" more":"");
 }
 static void digest(List<Event> events,List<Entry> entries,LocalDate date,LocalTime time,ZoneId zone,String kind,String title,String channel,int tab){
  if(entries.isEmpty())return;
  entries.sort(Comparator.comparingLong(e->e.id));
  events.add(new Event(date+"/"+kind+"/"+time,timestamp(date,time,zone),channel,
    entries.size()+" "+(entries.size()==1?title.replaceFirst("s "," "):title),description(entries),tab));
 }
 static List<Event> build(List<Entry> entries,Options options,long now,ZoneId zone){
  LocalDate today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
  String todayKey=today.toString();
  List<Event> events=new ArrayList<>();
  for(Entry e:entries){
   if(e.type==1&&options.tasks&&!e.done&&e.at>0){
    // Task dates and times are local wall-clock values, not an old device's timezone.
    long at=e.at;
    try{at=timestamp(LocalDate.parse(e.date),LocalTime.parse(e.time),zone);}catch(Exception ignored){}
    String date=dateOf(at,zone);
    if(date.compareTo(todayKey)>=0)events.add(new Event(date+"/task/"+e.id+"/"+at,at,"plans","Task reminder",e.title,1));
   }
   if(options.focus&&(e.type==10||e.type==7)){
    long at=e.type==10?e.at:e.completedAt;
    if(at>0&&dateOf(at,zone).compareTo(todayKey)>=0)
     events.add(new Event(dateOf(at,zone)+"/focus/"+e.id+"/"+at,at,"focus","Focus session complete","Time for a well-earned break.",7));
   }
  }
  // Tomorrow's candidates ensure daily reminders continue even if everything is done today.
  for(int offset=0;offset<=1;offset++){
   LocalDate date=today.plusDays(offset);String key=date.toString();
   List<Entry> tasks=new ArrayList<>(),goals=new ArrayList<>();
   Map<LocalTime,List<Entry>> habits=new TreeMap<>();
   boolean journaled=false;
   for(Entry e:entries){
    if(e.type==1&&!e.done&&!e.date.isEmpty()&&e.date.compareTo(key)<=0&&(e.at<=0||e.date.compareTo(key)<0))tasks.add(e);
    if(e.type==9&&e.value<e.target&&!e.date.isEmpty()&&e.date.compareTo(key)<=0)goals.add(e);
    if(e.type==2&&!e.days.contains(key)){
     LocalTime t=time(e.habitTime,time(options.habitTime,"20:00").toString());
     habits.computeIfAbsent(t,k->new ArrayList<>()).add(e);
    }
    if(e.type==8&&key.equals(e.date))journaled=true;
   }
   LocalTime due=time(options.taskTime,"09:00");
   if(options.tasks)digest(events,tasks,date,due,zone,"tasks","tasks due or overdue","plans",1);
   if(options.goals)digest(events,goals,date,due,zone,"goals","goals due or overdue","daily",9);
   if(options.habits)for(Map.Entry<LocalTime,List<Entry>> group:habits.entrySet())
    digest(events,group.getValue(),date,group.getKey(),zone,"habits","habits left today","habits",2);
   if(options.journal&&!journaled){
    LocalTime t=time(options.journalTime,"21:00");
    events.add(new Event(key+"/journal/"+t,timestamp(date,t,zone),"daily","Daily journal check-in","Take a moment to reflect on your day.",8));
   }
  }
  events.sort(Comparator.comparingLong(e->e.at));
  return events;
 }
}
