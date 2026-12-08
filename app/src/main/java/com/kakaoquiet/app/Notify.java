package com.kakaoquiet.app;
import android.app.*;
import android.content.*;
import android.os.Build;
import android.content.pm.PackageManager;

final class Notify {
    static final String URGENT="urgent", NORMAL="important";
    static NotificationManager manager(Context c) { return c.getSystemService(NotificationManager.class); }
    static void channels(Context c) {
        NotificationManager m=manager(c);
        NotificationChannel high=new NotificationChannel(URGENT,"긴급 메시지",NotificationManager.IMPORTANCE_HIGH);
        NotificationChannel normal=new NotificationChannel(NORMAL,"중요 · 확인 필요",NotificationManager.IMPORTANCE_DEFAULT);
        high.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE); normal.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        m.createNotificationChannel(high); m.createNotificationChannel(normal);
    }
    static boolean ready(Context c) {
        channels(c);
        NotificationManager m=manager(c);
        return m.areNotificationsEnabled() && (Build.VERSION.SDK_INT<33 || c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
            && m.getNotificationChannel(URGENT).getImportance()>NotificationManager.IMPORTANCE_NONE
            && m.getNotificationChannel(NORMAL).getImportance()>NotificationManager.IMPORTANCE_NONE;
    }
    static boolean send(Context c, String key, String title, String body, Classifier.Level level) {
        if (!ready(c)) return false;
        String label=level==Classifier.Level.URGENT?"긴급":level==Classifier.Level.IMPORTANT?"중요":"확인 필요";
        PendingIntent pi=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(c,level==Classifier.Level.URGENT?URGENT:NORMAL)
            .setSmallIcon(com.kakaoquiet.app.R.drawable.ic_quiet).setContentTitle(label+" · "+title).setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body)).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(pi).setAutoCancel(true).build();
        try { manager(c).notify(key,1,n); return true; } catch (RuntimeException e) { return false; }
    }
}
