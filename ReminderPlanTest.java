package com.lifeos.daily;
import java.time.*;
import java.util.*;

public class ReminderPlanTest {
 public static void main(String[] args){
  ZoneId zone=ZoneId.of("Asia/Kolkata");
  long now=Instant.parse("2027-01-01T02:00:00Z").toEpochMilli();
  ReminderPlan.Options o=new ReminderPlan.Options();
  ReminderPlan.Entry h=new ReminderPlan.Entry(), task=new ReminderPlan.Entry();
  h.type=2;h.habitTime="08:15";task.type=1;task.date="2026-12-31";
  List<ReminderPlan.Entry> rows=Arrays.asList(h,task);
  List<ReminderPlan.Event> events=ReminderPlan.build(rows,o,now,zone);
  assert events.size()==4;
  assert events.get(0).at==Instant.parse("2027-01-01T02:45:00Z").toEpochMilli();
  assert events.get(1).tab==1;
  h.days.add("2027-01-01");task.done=true;
  events=ReminderPlan.build(rows,o,now,zone);
  assert events.size()==1&&events.get(0).key.startsWith("2027-01-02/");
  o.habits=false;
  assert ReminderPlan.build(rows,o,now,zone).isEmpty();
  task.done=false;task.date="2027-01-01";task.time="11:00";task.at=1;
  events=ReminderPlan.build(rows,o,now,zone);
  assert events.size()==2&&events.get(0).at==Instant.parse("2027-01-01T05:30:00Z").toEpochMilli();
  System.out.println("Reminder scheduling passed");
 }
}
