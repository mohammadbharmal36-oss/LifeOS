package com.lifeos.daily;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.webkit.*;
import android.widget.*;

import org.json.*;
public class Main extends Activity {
 WebView w;
 static SQLiteDatabase db(Context c){
 SQLiteDatabase d=c.openOrCreateDatabase("life.db",0,null);
 d.execSQL("CREATE TABLE IF NOT EXISTS entries(k TEXT PRIMARY KEY,v TEXT)");
 return d;
 }
 static String get(Context c,String key){
 try(SQLiteDatabase d=db(c);Cursor r=d.rawQuery("SELECT v FROM entries WHERE k=?",new String[]{key})){return r.moveToFirst()?r.getString(0):"[]";}
 }
 synchronized boolean put(String key,String data){
 try(SQLiteDatabase d=db(this)){d.execSQL("INSERT OR REPLACE INTO entries VALUES(?,?)",new Object[]{key,data});return true;}catch(Exception e){return false;}
 }
 @JavascriptInterface public String state(){return get(this,"life");}
 @JavascriptInterface public String read(){return get(this,"ledger");}
 Cloud cloud;
 @JavascriptInterface public boolean save(String before,String data){return edit("ledger",before,data);}
 @JavascriptInterface public boolean write(String before,String data){return edit("life",before,data);}
 boolean edit(String key,String before,String data){
  synchronized(Cloud.LOCK){
   String old=get(this,key);
   try{data=Cloud.overlay(before,data,old,key.equals("ledger"));}catch(Exception e){return false;}
   if(!put(key,data))return false;
   if(key.equals("life"))try{schedule(this,old,true);schedule(this,data,false);widget(this);}catch(Exception e){toast("Saved. Check reminders.");}
   cloud.changed();return true;
  }
 }
 protected void onResume(){super.onResume();if(cloud!=null)cloud.refresh();}
 @JavascriptInterface public void permission(){runOnUiThread(()->{if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);else if(!getSystemService(NotificationManager.class).areNotificationsEnabled())toast("Enable notifications in Settings for reminders");});}
 public void onRequestPermissionsResult(int i,String[] p,int[] r){if(i==8&&(r.length==0||r[0]!=0))toast("Notifications disabled. Tasks will still appear in LifeOS.");}
 static PendingIntent open(Context c){return PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE);}
 static void schedule(Context c,String raw,boolean cancel)throws Exception{
 JSONArray a=new JSONArray(raw);AlarmManager m=c.getSystemService(AlarmManager.class);
 for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);long at=x.optLong("at"),id=x.optLong("id");
 if(at<=0||x.optBoolean("done"))continue;
 PendingIntent p=PendingIntent.getBroadcast(c,0,new Intent(c,Events.class).setAction("life."+id).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 if(cancel&&at>System.currentTimeMillis())m.cancel(p);else if(at>System.currentTimeMillis())m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,p);
 }}
 static void widget(Context c)throws Exception{
 AppWidgetManager m=AppWidgetManager.getInstance(c);ComponentName component=new ComponentName(c,Events.class);
 if(m.getAppWidgetIds(component).length==0)return;
 String mode="Daily progress",date=java.time.LocalDate.now().toString();int[] count=new int[4],done=new int[4];
 JSONArray a=new JSONArray(get(c,"life"));for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);int t=x.optInt("t");
 if(t>3)continue;if(t==0){mode=x.optString("widget",mode);continue;}
 if(t==1&&(x.optString("date").compareTo(date)>0||x.optBoolean("done")&&!date.equals(x.optString("date"))))continue;
 count[t]++;if(t==2?x.optString("days").contains(date):x.optBoolean("done"))done[t]++;}
 String value=mode.equals("Shopping")?(count[3]-done[3])+" left to buy":mode.equals("Habits")?done[2]+" / "+count[2]+" habits":(done[1]+done[2])+" / "+(count[1]+count[2])+" complete";
 RemoteViews v=new RemoteViews(c.getPackageName(),c.getResources().getIdentifier("tile","layout",c.getPackageName()));
 v.setTextViewText(android.R.id.text1,"✦ LifeOS  ·  "+mode+"\n"+value);v.setOnClickPendingIntent(android.R.id.text1,open(c));m.updateAppWidget(component,v);}
 public static class Events extends BroadcastReceiver{
 public void onReceive(Context c,Intent intent){try{
 String raw=get(c,"life");if(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))schedule(c,raw,false);
 long id=intent.getLongExtra("id",-1);
 if(id!=-1){JSONArray a=new JSONArray(raw);for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);
 if(id!=x.optLong("id")||x.optBoolean("done")||x.optLong("at")>System.currentTimeMillis())continue;
 NotificationManager m=c.getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel("plans","Planner reminders",4));
 m.notify((int)id,new Notification.Builder(c,"plans").setContentTitle(x.optString("kind")).setContentText(x.optString("title")).setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(open(c)).setAutoCancel(true).build());}}
 widget(c);}catch(Exception e){android.util.Log.e("LifeOS","Event",e);}}
 }
 void toast(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_LONG).show());}
 @JavascriptInterface public void page(boolean finance){runOnUiThread(()->w.loadUrl("file:///android_asset/"+(finance?"money":"index")+".html"));}
 public void onCreate(android.os.Bundle b){
 super.onCreate(b);
 getWindow().addFlags(8192);
 getWindow().setStatusBarColor(0xff10141e);
 w=new WebView(this);setContentView(w);
 w.getSettings().setJavaScriptEnabled(true);
 w.getSettings().setAllowFileAccess(false);
 w.getSettings().setAllowContentAccess(false);
 w.setWebChromeClient(new WebChromeClient());
 w.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){return true;}});
 cloud=new Cloud(this);
 try{Cloud.initialize(this);}catch(Exception e){toast("Wallet migration failed. Check storage.");}
 w.addJavascriptInterface(cloud,"Cloud");
 w.addJavascriptInterface(this,"Pocket");
 w.loadUrl("file:///android_asset/index.html");
 }
 public void onBackPressed(){w.evaluateJavascript("closeSheet()",new ValueCallback<String>(){public void onReceiveValue(String s){if(!"true".equals(s)){if(w.getUrl().endsWith("money.html"))page(false);else moveTaskToBack(true);}}});}
}