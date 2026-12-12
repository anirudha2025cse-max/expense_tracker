package in.chittesh.expenses;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.io.IOException;

public class Reminder extends BroadcastReceiver {
    static final String TITLE="Your SIP is coming up.";
    private static final String ACTION="in.chittesh.expenses.SIP";

    static void schedule(Context context) {
        AlarmManager alarms=context.getSystemService(AlarmManager.class);
        ZonedDateTime next=Ledger.nextReminder(Instant.now());
        PendingIntent intent=PendingIntent.getBroadcast(context,3,
            new Intent(context,Reminder.class).setAction(ACTION),PendingIntent.FLAG_IMMUTABLE);
        long when=next.toInstant().toEpochMilli();
        if(Build.VERSION.SDK_INT<31 || alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,intent);
                return;
            } catch(SecurityException denied) { /* Permission changed during scheduling. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,intent);
    }

    @Override public void onReceive(Context context,Intent intent) {
        String action=intent.getAction();
        if(!ACTION.equals(action) && !Intent.ACTION_BOOT_COMPLETED.equals(action)
            && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) && !Intent.ACTION_TIME_CHANGED.equals(action)
            && !"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)) return;
        schedule(context);
        PendingResult pending=goAsync();
        new Thread(()->{
            try { deliverIfDue(context); }
            finally { pending.finish(); }
        }).start();
    }

    static synchronized void deliverIfDue(Context context) {
        SharedPreferences state=context.getSharedPreferences("sip",Context.MODE_PRIVATE);
        Instant now=Instant.now();
        if(!Ledger.notificationDue(now,state.getString("delivered",""))) return;
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("sip","Monthly SIP",NotificationManager.IMPORTANCE_DEFAULT));
        if(!manager.areNotificationsEnabled()) return;
        String message;
        try { message=new Store(context.getFilesDir().toPath()).read().sip(); }
        catch(IOException | RuntimeException error) { message="Check your bank account and ensure "+Ledger.SIP_AMOUNT+" is available."; }
        PendingIntent open=PendingIntent.getActivity(context,1,new Intent(context,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        Notification note=new Notification.Builder(context,"sip").setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(TITLE).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
        try {
            manager.notify(3,note);
            state.edit().putString("delivered",YearMonth.from(now.atZone(Ledger.INDIA)).toString()).apply();
        } catch(SecurityException denied) { /* In-app reminder is independent. */ }
    }
}
