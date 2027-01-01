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
 int reminderTab=-1;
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
   if(key.equals("life"))try{Reminders.update(this,false);widget(this);}catch(Exception e){toast("Saved. Check reminders.");}
   cloud.changed();return true;
  }
 }
 protected void onResume(){super.onResume();Reminders.update(this,false);if(cloud!=null)cloud.refresh();}
 @JavascriptInterface public void permission(){runOnUiThread(()->{
  if(!Reminders.allowed(this)&&!Reminders.prefs(this).getBoolean("asked",false)){
   Reminders.prefs(this).edit().putBoolean("asked",true).apply();
   if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);
  }
 });}
 @JavascriptInterface public String reminderStatus(){
  return (Reminders.allowed(this)?"Notifications allowed":"Notifications blocked")+" · "+(Reminders.exact(this)?"Precise timing":"Approximate timing");
 }
 @JavascriptInterface public void notificationSettings(){runOnUiThread(()->{
  Reminders.channels(this);
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!Reminders.prefs(this).getBoolean("asked",false)){
   Reminders.prefs(this).edit().putBoolean("asked",true).apply();
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);
  }else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
 });}
 @JavascriptInterface public void exactSettings(){runOnUiThread(()->{
  if(android.os.Build.VERSION.SDK_INT>=31)try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:"+getPackageName())));}
  catch(ActivityNotFoundException e){toast("Precise alarm settings unavailable on this device.");}
  else toast("Precise alarm timing is already available.");
 });}
 @JavascriptInterface public void testNotification(){runOnUiThread(()->{
  if(Reminders.allowed(this))Reminders.test(this);else {toast("Allow notifications in Android Settings, then try again.");notificationSettings();}
 });}
 public void onRequestPermissionsResult(int i,String[] p,int[] r){super.onRequestPermissionsResult(i,p,r);if(i==8){if(r.length==0||r[0]!=0)toast("Notifications disabled. Tasks will still appear in LifeOS.");Reminders.update(this,true);}}
 static PendingIntent open(Context c){return PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE);}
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
  public void onReceive(Context c,Intent intent){try{widget(c);}catch(Exception e){android.util.Log.e("LifeOS","Widget",e);}}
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
 w.setWebViewClient(new WebViewClient(){
  public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){return true;}
  public void onPageFinished(WebView v,String url){
   if(reminderTab>=0&&url.endsWith("index.html")){
    int tab=reminderTab;reminderTab=-1;v.evaluateJavascript("go("+tab+")",null);
   }
  }
 });
 cloud=new Cloud(this);
 try{Cloud.initialize(this);}catch(Exception e){toast("Wallet migration failed. Check storage.");}
 w.addJavascriptInterface(cloud,"Cloud");
 w.addJavascriptInterface(this,"Pocket");
 reminderTab=tabFrom(getIntent());
 w.loadUrl("file:///android_asset/index.html");
 }
 static int tabFrom(Intent i){int t=i.getIntExtra("reminderTab",-1);return t==0||t==1||t==2||t==7||t==8||t==9?t:-1;}
 protected void onNewIntent(Intent i){
  super.onNewIntent(i);setIntent(i);
  reminderTab=tabFrom(i);if(reminderTab>=0)w.loadUrl("file:///android_asset/index.html");
 }
 public void onBackPressed(){w.evaluateJavascript("closeSheet()",new ValueCallback<String>(){public void onReceiveValue(String s){if(!"true".equals(s)){if(w.getUrl().endsWith("money.html"))page(false);else moveTaskToBack(true);}}});}
}