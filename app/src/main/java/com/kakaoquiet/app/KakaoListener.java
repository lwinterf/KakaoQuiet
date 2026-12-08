package com.kakaoquiet.app;
import android.app.Notification;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.concurrent.*;
import java.util.*;

public class KakaoListener extends NotificationListenerService {
    static volatile boolean connected=false;
    private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32));
    private final Map<String,String> last=new LinkedHashMap<String,String>(128,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,String> e){return size()>256;}};
    @Override public void onListenerConnected(){connected=true;}
    @Override public void onListenerDisconnected(){connected=false;}
    @Override public void onDestroy(){connected=false;worker.shutdownNow();super.onDestroy();}
    private static String text(Bundle b,String key){CharSequence s=b.getCharSequence(key);return s==null?"":s.toString();}
    @Override public void onNotificationPosted(StatusBarNotification s){
        if(!"com.kakao.talk".equals(s.getPackageName()) || !Store.prefs(this).getBoolean("enabled",false))return;
        Notification n=s.getNotification();
        if(!s.isClearable() || (n.flags & Notification.FLAG_GROUP_SUMMARY)!=0 || Notification.CATEGORY_CALL.equals(n.category)) return;
        try {worker.execute(()->process(s));}catch(RejectedExecutionException ignored){} // leave original in place
    }
    private static boolean sameContent(Bundle a,Bundle b){
        for(String k:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT})if(!text(a,k).equals(text(b,k)))return false;
        if(!Arrays.equals(a.getCharSequenceArray(Notification.EXTRA_TEXT_LINES),b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)))return false;
        Parcelable[] x=a.getParcelableArray(Notification.EXTRA_MESSAGES), y=b.getParcelableArray(Notification.EXTRA_MESSAGES);
        if(x==null || y==null)return x==y;
        if(x.length!=y.length)return false;
        for(int i=0;i<x.length;i++){if(!(x[i] instanceof Bundle) || !(y[i] instanceof Bundle))return false;Bundle m=(Bundle)x[i],n=(Bundle)y[i];if(!text(m,"text").equals(text(n,"text")) || m.getLong("time")!=n.getLong("time"))return false;}
        return true;
    }
    private void process(StatusBarNotification s){
        try {
            if(!connected || !Store.prefs(this).getBoolean("enabled",false))return;
            Bundle b=s.getNotification().extras;
            String title=text(b,Notification.EXTRA_TITLE), body=text(b,Notification.EXTRA_TEXT);
            List<String> parts=new ArrayList<>();
            Parcelable[] messages=b.getParcelableArray(Notification.EXTRA_MESSAGES);
            if(messages!=null && messages.length>0){
                StringBuilder all=new StringBuilder();
                for(Parcelable p:messages){if(p instanceof Bundle){String m=text((Bundle)p,"text");if(!m.isEmpty()){parts.add(m);if(all.length()>0)all.append('\n');all.append(m);}}}
                if(all.length()>0)body=all.toString();
            }else{
                CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                if(lines!=null && lines.length>1){StringBuilder all=new StringBuilder();for(CharSequence line:lines){if(line!=null){parts.add(line.toString());if(all.length()>0)all.append('\n');all.append(line);}}if(all.length()>0)body=all.toString();}
                else {String big=text(b,Notification.EXTRA_BIG_TEXT);if(big.length()>body.length())body=big;}
            }
            if(body.trim().isEmpty() || body.matches("(?s).*(새로운 메시지|새 메시지가|메시지 내용이 숨겨|내용을 확인해 주세요).*") || body.length()>16000)return;
            String signature=title+"\u0001"+body;
            String key=s.getKey()+":"+s.getPostTime()+":"+Integer.toHexString(signature.hashCode());
            if(signature.equals(last.get(key)))return;
            SharedPreferences p=Store.prefs(this);
            if(parts.isEmpty())parts.add(body);
            Classifier.Level level=Classifier.allBlocked(parts,p.getString("blocks",Classifier.DEFAULT_BLOCKS)) ? Classifier.Level.BLOCKED : Classifier.classify(title,body,p.getString("vip",""),p.getString("words",""));
            if(level==Classifier.Level.REVIEW && p.getBoolean("ai",false))level=Ai.classify(this,title,body);
            if(!Store.prefs(this).getBoolean("enabled",false))return;
            if(!Store.record(this,key,title,body,level.name()))return;
            if(!Notify.ready(this))return;
            boolean quiet=level==Classifier.Level.QUIET || level==Classifier.Level.BLOCKED;
            if(!quiet && !Notify.send(this,key,title,body,level))return;
            last.put(key,signature);
            // Check notification is still the same event: never delete a newer message sharing its key.
            if(connected && Store.prefs(this).getBoolean("enabled",false) && Store.prefs(this).getBoolean("hide",false) && !(p.getBoolean("ai",false) && level==Classifier.Level.REVIEW)){
                StatusBarNotification[] active=getActiveNotifications(new String[]{s.getKey()});
                if(active!=null && active.length==1 && active[0].getPostTime()==s.getPostTime() && sameContent(active[0].getNotification().extras,s.getNotification().extras))cancelNotification(s.getKey());
            }
        }catch(RuntimeException ignored){} // original remains if any failure
    }
}
