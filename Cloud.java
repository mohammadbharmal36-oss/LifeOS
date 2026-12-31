package com.lifeos.daily;

import android.app.job.*;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class Cloud {
 static final String HOST="https://horxqteuctoxqsrhikqi.supabase.co";
 static final String KEY="sb_publishable_xbwtP3NtNDoaq5eyNcdlCQ_j08I8SuS";
 static final ExecutorService queue=Executors.newSingleThreadExecutor();
 static final Handler handler=new Handler(Looper.getMainLooper());
 static final Object LOCK=new Object();
 final Main activity;
 final SharedPreferences prefs;
 Cloud(Main a){activity=a;prefs=preferences(a);}
 static SharedPreferences preferences(Context c){return c.getSharedPreferences("account",0);}
 static boolean signed(SharedPreferences p){return p.contains("refresh");}
 static void message(SharedPreferences p,String msg){p.edit().putString("status",msg).apply();}
 @JavascriptInterface public String status(){
  return (signed(prefs)?prefs.getString("email","")+" · ":"")+prefs.getString("status","Local only");
 }
 @JavascriptInterface public boolean active(){return signed(prefs);}
 @JavascriptInterface public void disconnect(){queue.execute(()->{
  prefs.edit().remove("refresh").remove("access").putString("status","Disconnected. Reconnect with the same account.").commit();
  activity.getSystemService(JobScheduler.class).cancel(217);
 });}
 @JavascriptInterface public void email(String mail,String password,boolean create){
  login(create?"signup":"token?grant_type=password","email",mail.trim(),"password",password);
 }
 void login(String path,String k,String v,String k2,String v2){
  message(prefs,"Signing in…");
  queue.execute(()->{try{
   JSONObject result=post("/auth/v1/"+path,new JSONObject().put(k,v).put(k2,v2),null);
   if(!result.has("access_token")){message(prefs,"Check your email to confirm, then sign in.");return;}
   session(prefs,result);
   JobScheduler jobs=activity.getSystemService(JobScheduler.class);
   jobs.schedule(new JobInfo.Builder(217,new ComponentName(activity,Worker.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(900000).setPersisted(true).build());
   sync(activity);
  }catch(Exception e){message(prefs,e instanceof AccountError?"This phone is linked to another account.":e instanceof HttpError?"Sign-in failed. Check your email, password and confirmation status.":"Connection failed. Try again.");}});
 }
 static class AccountError extends Exception{}
 static class HttpError extends IOException{int code;HttpError(int n){code=n;}}
 static void session(SharedPreferences p,JSONObject s)throws Exception{
  JSONObject user=s.getJSONObject("user");String id=user.getString("id");
  if(!id.equals(p.getString("owner",id)))throw new AccountError();
  if(!p.edit().putString("owner",id).putString("email",user.optString("email")).putString("access",s.getString("access_token"))
    .putString("refresh",s.getString("refresh_token")).putLong("expires",System.currentTimeMillis()+s.optLong("expires_in",3600)*1000L).commit())throw new IOException();
 }
 static JSONObject post(String path,JSONObject body,String jwt)throws Exception{
  HttpURLConnection h=(HttpURLConnection)new URL(HOST+path).openConnection();
  try{
   h.setConnectTimeout(12000);h.setReadTimeout(20000);h.setInstanceFollowRedirects(false);
   h.setRequestMethod("POST");h.setDoOutput(true);h.setRequestProperty("apikey",KEY);
   h.setRequestProperty("Content-Type","application/json");
   if(jwt!=null)h.setRequestProperty("Authorization","Bearer "+jwt);
   try(OutputStream out=h.getOutputStream()){out.write(body.toString().getBytes("UTF-8"));}
   int code=h.getResponseCode();if(code<200||code>=300)throw new HttpError(code);
   StringBuilder b=new StringBuilder();
   try(BufferedReader reader=new BufferedReader(new InputStreamReader(h.getInputStream(),"UTF-8"))){
    String line;while((line=reader.readLine())!=null)b.append(line);
   }
   return new JSONObject(b.toString());
  }finally{h.disconnect();}
 }
 // Compute local changes against the last acknowledged server image.
 static Map<String,JSONObject> index(String raw,boolean wallet)throws Exception{
  Map<String,JSONObject> map=new LinkedHashMap<>();
  JSONArray rows=new JSONArray(raw);
  for(int i=0;i<rows.length();i++){
   JSONObject x=rows.getJSONObject(i);
   String key=wallet?"w"+x.getString("uid"):x.getInt("t")==0?"settings":x.getInt("t")==10?"timer":"l"+x.getLong("id");
   map.put(key,x);
  }
  return map;
 }
 static String overlay(String before,String edited,String latest,boolean money)throws Exception{
  if(before.equals(latest))return edited;
  Map<String,JSONObject> b=index(before,money),e=index(edited,money),m=index(latest,money);
  for(String k:b.keySet())if(!e.containsKey(k))m.remove(k);
  for(String k:e.keySet())if(!e.get(k).toString().equals(String.valueOf(b.get(k))))m.put(k,e.get(k));
  return new JSONArray(m.values()).toString();
 }
 static void put(SQLiteDatabase d,String key,String value){
  d.execSQL("INSERT OR REPLACE INTO entries VALUES(?,?)",new Object[]{key,value});
 }
 static void initialize(Main a)throws Exception{
  synchronized(LOCK){
   JSONArray arr=new JSONArray(a.read());boolean changed=false;
   for(int i=0;i<arr.length();i++){JSONObject row=arr.getJSONObject(i);JSONArray payments=row.optJSONArray("p");
    if(payments!=null)for(int j=0;j<payments.length();j++){
     JSONObject payment=payments.getJSONObject(j);
     if(!payment.has("uid")){payment.put("uid",UUID.randomUUID().toString());changed=true;}
    }
    if(!row.has("uid")){row.put("uid",UUID.randomUUID().toString());changed=true;}}
   if(changed&&!a.put("ledger",arr.toString()))throw new IOException();
  }
 }
 static void sync(Context c){
  SharedPreferences p=preferences(c);if(!signed(p))return;
  message(p,"Syncing…");
  try{
   if(p.getLong("expires",0)<System.currentTimeMillis()+90000)
    session(p,post("/auth/v1/token?grant_type=refresh_token",new JSONObject().put("refresh_token",p.getString("refresh","")),null));
   String life,wallet,base;
   synchronized(LOCK){life=Main.get(c,"life");wallet=Main.get(c,"ledger");base=Main.get(c,"base");}
   JSONObject current=new JSONObject(index(life,false));
   for(Map.Entry<String,JSONObject> e:index(wallet,true).entrySet())current.put(e.getKey(),e.getValue());
   JSONObject remote=post("/rest/v1/rpc/lifeos_sync",new JSONObject().put("previous",base.equals("[]")?new JSONObject():new JSONObject(base)).put("current_data",current),p.getString("access",""));
   JSONArray l=new JSONArray(),w=new JSONArray();
   List<String> keys=new ArrayList<>();remote.keys().forEachRemaining(keys::add);Collections.sort(keys,Collections.reverseOrder());
   for(String key:keys)(key.startsWith("w")?w:l).put(remote.getJSONObject(key));
   synchronized(LOCK){
    String old=Main.get(c,"life"),now=overlay(life,old,l.toString(),false);
    String money=overlay(wallet,Main.get(c,"ledger"),w.toString(),true);
    try(SQLiteDatabase d=Main.db(c)){d.beginTransaction();try{
     put(d,"base",remote.toString());put(d,"life",now);put(d,"ledger",money);d.setTransactionSuccessful();
    }finally{d.endTransaction();}}
    if(!old.equals(now)){Main.schedule(c,old,true);Main.schedule(c,now,false);Main.widget(c);}
    message(p,now.equals(l.toString())&&money.equals(w.toString())?"Synced "+java.text.DateFormat.getTimeInstance().format(new Date()):"Changes queued");
   }
  }catch(HttpError e){if(e.code==401||e.code==400){p.edit().remove("access").remove("refresh").apply();message(p,"Session ended. Sign in again.");}else message(p,"Sync paused · HTTP "+e.code+". Retrying automatically.");}
  catch(Exception e){message(p,"Saved offline · retrying automatically");}
 }
 static final java.util.concurrent.atomic.AtomicBoolean pending=new java.util.concurrent.atomic.AtomicBoolean();
 @JavascriptInterface public void refresh(){
  if(active()&&pending.compareAndSet(false,true))queue.execute(()->{try{sync(activity.getApplicationContext());}finally{pending.set(false);}});
 }
 final Runnable delayed=this::refresh;
 void changed(){if(active()){message(prefs,"Saved locally · pending sync");handler.removeCallbacks(delayed);handler.postDelayed(delayed,1200);}}
 public static class Worker extends JobService{
  public boolean onStartJob(JobParameters args){queue.execute(()->{sync(this);jobFinished(args,false);});return true;}
  public boolean onStopJob(JobParameters args){return false;}
 }
}
