package com.lifeos.daily;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import org.json.*;
import java.time.*;
import java.util.*;

/** Local, offline-first Android notification delivery. No server or FCM required. */
public final class Reminders extends BroadcastReceiver {
 static final String PREFIX="lifeos:reminder:";
 static final String ACTION="com.lifeos.daily.REMINDERS";
 static final int NOTIFICATION_ID=1;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("reminder_delivery",0);}
 static PendingIntent alarm(Context c,int flags){
  return PendingIntent.getBroadcast(c,987,new Intent(c,Reminders.class).setAction(ACTION),flags|PendingIntent.FLAG_IMMUTABLE);
 }
 static void channels(Context c){
  NotificationManager m=c.getSystemService(NotificationManager.class);
  m.createNotificationChannel(new NotificationChannel("plans","Tasks and appointments",NotificationManager.IMPORTANCE_HIGH));
  m.createNotificationChannel(new NotificationChannel("habits","Habit reminders",NotificationManager.IMPORTANCE_DEFAULT));
  m.createNotificationChannel(new NotificationChannel("daily","Goals and journal",NotificationManager.IMPORTANCE_DEFAULT));
  m.createNotificationChannel(new NotificationChannel("focus","Focus timer",NotificationManager.IMPORTANCE_HIGH));
 }
 static boolean allowed(Context c){
  return c.getSystemService(NotificationManager.class).areNotificationsEnabled()
    &&(Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==0);
 }
 static boolean exact(Context c){
  return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
 }
 static boolean on(JSONObject x,String k,boolean fallback){return !"Off".equals(x.optString(k,fallback?"On":"Off"));}
 static List<ReminderPlan.Event> plan(Context c,long now,ZoneId zone)throws JSONException{
  JSONArray rows=new JSONArray(Main.get(c,"life"));
  ReminderPlan.Options options=new ReminderPlan.Options();
  List<ReminderPlan.Entry> entries=new ArrayList<>();
  for(int i=0;i<rows.length();i++){
   JSONObject x=rows.optJSONObject(i);if(x==null)continue;
   if(x.optInt("t")==0){
    options.tasks=on(x,"notifyTasks",true);options.habits=on(x,"notifyHabits",true);
    options.goals=on(x,"notifyGoals",true);options.focus=on(x,"notifyFocus",true);options.journal=on(x,"notifyJournal",false);
    options.taskTime=x.optString("taskTime","09:00");options.habitTime=x.optString("habitTime","20:00");options.journalTime=x.optString("journalTime","21:00");
    continue;
   }
   ReminderPlan.Entry e=new ReminderPlan.Entry();
   e.id=x.optLong("id");e.type=x.optInt("t");e.title=x.optString("title");
   e.date=x.optString("date");e.time=x.optString("time");e.habitTime=x.optString("habitTime");
   e.at=x.optLong("at");e.completedAt=x.optLong("completedAt");e.done=x.optBoolean("done");
   e.value=x.optDouble("value",0);e.target=x.optDouble("target",100);
   JSONArray days=x.optJSONArray("days");if(days!=null)for(int j=0;j<days.length();j++)e.days.add(days.optString(j));
   entries.add(e);
  }
  return ReminderPlan.build(entries,options,now,zone);
 }
 static void post(Context c,ReminderPlan.Event e){
  Intent intent=new Intent(c,Main.class).setAction("com.lifeos.daily.OPEN."+e.tab).putExtra("reminderTab",e.tab);
  PendingIntent target=PendingIntent.getActivity(c,e.tab,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  c.getSystemService(NotificationManager.class).notify(PREFIX+e.key,NOTIFICATION_ID,
   new Notification.Builder(c,e.channel).setSmallIcon(android.R.drawable.ic_dialog_info)
    .setContentTitle(e.title).setContentText(e.body).setStyle(new Notification.BigTextStyle().bigText(e.body))
    .setContentIntent(target).setAutoCancel(true).setOnlyAlertOnce(true)
    .setVisibility(Notification.VISIBILITY_PRIVATE).build());
 }
 static void test(Context c){
  channels(c);
  if(allowed(c))post(c,new ReminderPlan.Event("test",System.currentTimeMillis(),"plans","LifeOS reminders are working","You're ready for tasks, habits and more.",0));
 }
 static void update(Context c,boolean force){
  synchronized(Cloud.LOCK){
   try{
    channels(c);
    SharedPreferences p=prefs(c);
    AlarmManager m=c.getSystemService(AlarmManager.class);
    NotificationManager notifications=c.getSystemService(NotificationManager.class);
    long now=System.currentTimeMillis();ZoneId zone=ZoneId.systemDefault();
    String oldest=LocalDate.now(zone).minusDays(2).toString();
    Set<String> sent=new HashSet<>(p.getStringSet("sent",Collections.emptySet()));
    sent.removeIf(k->k.compareTo(oldest)<0);
    List<ReminderPlan.Event> events=plan(c,now,zone);
    Map<String,ReminderPlan.Event> live=new HashMap<>();
    for(ReminderPlan.Event e:events)live.put(PREFIX+e.key,e);
    boolean enabled=allowed(c);
    for(StatusBarNotification n:notifications.getActiveNotifications()){
     String tag=n.getTag();if(tag==null||!tag.startsWith(PREFIX)||tag.equals(PREFIX+"test"))continue;
     ReminderPlan.Event e=live.get(tag);
     if(!enabled||e==null||e.at>now)notifications.cancel(tag,NOTIFICATION_ID);
     else if(!e.body.contentEquals(n.getNotification().extras.getCharSequence(Notification.EXTRA_TEXT,""))
       ||!e.title.contentEquals(n.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE,"")))post(c,e);
    }
    long next=Long.MAX_VALUE;
    if(enabled)for(ReminderPlan.Event e:events){
     if(sent.contains(e.key))continue;
     if(e.at<=now){
      NotificationChannel channel=notifications.getNotificationChannel(e.channel);
      if(channel!=null&&channel.getImportance()!=NotificationManager.IMPORTANCE_NONE){
       post(c,e);sent.add(e.key);
      }
     }else next=Math.min(next,e.at);
    }
    p.edit().putStringSet("sent",sent).commit();
    PendingIntent existing=alarm(c,PendingIntent.FLAG_NO_CREATE);
    if(next==Long.MAX_VALUE){
     if(existing!=null){m.cancel(existing);existing.cancel();}
     p.edit().remove("next").apply();return;
    }
    boolean precise=exact(c);
    if(!force&&existing!=null&&p.getLong("next",-1)==next&&p.getBoolean("precise",false)==precise)return;
    PendingIntent operation=alarm(c,PendingIntent.FLAG_UPDATE_CURRENT);
    if(precise){
     try{m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,operation);}
     catch(SecurityException e){precise=false;m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,operation);}
    }else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,operation);
    p.edit().putLong("next",next).putBoolean("precise",precise).apply();
   }catch(Exception e){Log.e("LifeOS","Unable to refresh reminders",e);}
  }
 }
 public void onReceive(Context c,Intent i){update(c,true);}
}
