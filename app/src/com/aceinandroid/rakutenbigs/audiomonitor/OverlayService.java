package com.aceinandroid.rakutenbigs.audiomonitor;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** One foreground service owns both optional display surfaces. */
public final class OverlayService extends Service implements Monitor.Listener,SharedPreferences.OnSharedPreferenceChangeListener {
    static boolean running;
    private WindowManager wm;
    private LinearLayout panel;
    private TextView title,body;
    private ScrollView scroll;
    private WindowManager.LayoutParams params;
    private AudioSnapshot latest;
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean applying,dragging;
    private final Runnable applyTask=this::applySettings;
    @Override public void onCreate() {
        super.onCreate(); running=true; NoticeAccess.channels(this); wm=getSystemService(WindowManager.class);
        startForeground(1,notification(false));
        AppSettings.prefs(this).registerOnSharedPreferenceChangeListener(this);
        Monitor.get().add(this);
    }
    static void sync(Context c) {
        DisplayOptions o=AppSettings.read(c);
        if(o.overlay||o.notification) c.startForegroundService(new Intent(c,OverlayService.class));
        else c.stopService(new Intent(c,OverlayService.class));
    }
    @Override public int onStartCommand(Intent i,int flags,int id) {
        if(i!=null&&"STOP".equals(i.getAction())) {
            AppSettings.prefs(this).edit().putBoolean("overlay",false).putBoolean("notification",false).apply(); stopSelf();
        } else applySettings();
        return START_NOT_STICKY;
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        main.removeCallbacks(applyTask); main.post(applyTask);
    }
    private void applySettings() {
        if(applying)return; applying=true;
        try {
            DisplayOptions o=AppSettings.read(this);
            if(o.overlay&&!Settings.canDrawOverlays(this)) {
                AppSettings.flag(this,"overlay",false); o.overlay=false;
                AppSettings.prefs(this).edit().putString("serviceError","悬浮窗权限已关闭，请重新授权后再开启。").apply();
            }
            if(o.notification&&NoticeAccess.state(this)!=NotificationGate.State.READY) {
                AppSettings.flag(this,"notification",false); o.notification=false;
            }
            if(!o.overlay) removePanel();
            else {
                try {
                    if(panel==null) createPanel();
                    paint(o);
                } catch(RuntimeException e) {
                    removePanel(); AppSettings.flag(this,"overlay",false); o.overlay=false;
                    AppSettings.prefs(this).edit().putString("serviceError","悬浮窗创建失败："+e.getClass().getSimpleName()+"，请检查悬浮窗权限后重试。").apply();
                }
            }
            if(!o.overlay&&!o.notification) { stopForeground(true); stopSelf(); return; }
            startForeground(1,notification(o.notification));
        } finally { applying=false; }
    }
    private Notification notification(boolean details) {
        DisplayOptions o=AppSettings.read(this);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,OverlayService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        String text=details?AudioPresentation.content(latest,o.notificationFields):"悬浮窗后台运行中 · 点按打开设置";
        if(text.length()>3500)text=text.substring(0,3500)+"\n更多路径请打开应用";
        String heading=details&&latest!=null&&(o.notificationFields&DisplayOptions.SRC)!=0?"HiFi · "+latest.srcTitle():"HiFi 音频监视";
        return new Notification.Builder(this,details?NoticeAccess.DATA:NoticeAccess.SERVICE)
            .setSmallIcon(R.drawable.ic_stat_hifi).setContentTitle(heading)
            .setContentText(text.split("\n",2)[0]).setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null,"停止全部显示",stop).build()).build();
    }
    private void createPanel() {
        panel=Ui.column(this,12); panel.setElevation(Ui.dp(this,6));
        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        title=Ui.heading(this,"HiFi · 拖动 / 折叠",13); title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title,new LinearLayout.LayoutParams(0,Ui.dp(this,42),1));
        TextView close=Ui.heading(this,"×",25); close.setTag("close"); close.setGravity(Gravity.CENTER); close.setContentDescription("关闭悬浮窗，保留通知设置");
        header.addView(close,new LinearLayout.LayoutParams(Ui.dp(this,44),Ui.dp(this,42))); close.setOnClickListener(v -> AppSettings.flag(this,"overlay",false)); panel.addView(header);
        scroll=new ScrollView(this); body=Ui.text(this,"检查中…",12,Ui.TEXT); scroll.addView(body); panel.addView(scroll,new LinearLayout.LayoutParams(-1,Ui.dp(this,205)));
        DisplayOptions o=AppSettings.read(this);
        params=new WindowManager.LayoutParams(Ui.dp(this,o.width),-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.LEFT; params.x=Ui.dp(this,o.x); params.y=Ui.dp(this,o.y);
        title.setOnTouchListener(new View.OnTouchListener() {
            float x,y; int px,py; boolean dragged;
            public boolean onTouch(View v,MotionEvent e) {
                switch(e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: x=e.getRawX();y=e.getRawY();px=params.x;py=params.y;dragged=false;dragging=true;return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-x,dy=e.getRawY()-y;
                        if(Math.abs(dx)+Math.abs(dy)>Ui.dp(OverlayService.this,6))dragged=true;
                        if(dragged) { params.x=px+(int)dx;params.y=py+(int)dy;clamp();wm.updateViewLayout(panel,params); } return true;
                    case MotionEvent.ACTION_UP:
                        dragging=false;
                        if(dragged) {
                            float density=getResources().getDisplayMetrics().density;
                            AppSettings.prefs(OverlayService.this).edit().putInt("x",Math.round(params.x/density)).putInt("y",Math.round(params.y/density)).apply();
                        } else AppSettings.flag(OverlayService.this,"collapsed",!AppSettings.read(OverlayService.this).collapsed);
                        return true;
                    case MotionEvent.ACTION_CANCEL: dragging=false;return true;
                    default:return true;
                }
            }
        });
        wm.addView(panel,params);
    }
    private void paint(DisplayOptions o) {
        Point size=new Point();wm.getDefaultDisplay().getSize(size);
        params.width=Math.min(Ui.dp(this,o.width),size.x-Ui.dp(this,8));
        if(!dragging) {params.x=Ui.dp(this,o.x);params.y=Ui.dp(this,o.y);}
        int maxHeight=Math.max(Ui.dp(this,60),size.y-Ui.dp(this,180));
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,Math.min(Ui.dp(this,o.height),maxHeight)));
        scroll.setVisibility(o.collapsed?View.GONE:View.VISIBLE);
        title.setText(o.collapsed?"HiFi · 点按展开":"HiFi · 拖动 / 折叠"); title.setTextColor(o.accent());
        TextView close=panel.findViewWithTag("close"); close.setTextColor(o.text());
        panel.setBackground(Ui.bg(o.translucentBackground(),this,o.radius));
        body.setTextSize(o.font);body.setTextColor(o.text());body.setTypeface(o.mono?Typeface.MONOSPACE:Typeface.DEFAULT);
        body.setText(o.collapsed?AudioPresentation.summary(latest,o.overlayFields):AudioPresentation.content(latest,o.overlayFields));
        // Environment faults take priority in a folded window.
        if(o.collapsed) { scroll.setVisibility(View.VISIBLE); scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,Ui.dp(this,52))); }
        clamp();wm.updateViewLayout(panel,params);
        panel.post(() -> { if(panel!=null) {clamp();wm.updateViewLayout(panel,params);} });
    }
    private void clamp() {
        Point size=new Point();wm.getDefaultDisplay().getSize(size);
        params.x=Math.max(0,Math.min(params.x,Math.max(0,size.x-params.width)));
        params.y=Math.max(0,Math.min(params.y,Math.max(0,size.y-panel.getHeight()-Ui.dp(this,36))));
    }
    private void removePanel() {
        if(panel!=null) { try {wm.removeView(panel);} catch(IllegalArgumentException ignored) {} panel=null; }
    }
    @Override public void update(AudioSnapshot s) { latest=s;applySettings(); }
    @Override public void onConfigurationChanged(Configuration c) {super.onConfigurationChanged(c);applySettings();}
    @Override public void onDestroy() {
        running=false;main.removeCallbacksAndMessages(null);Monitor.get().remove(this);
        AppSettings.prefs(this).unregisterOnSharedPreferenceChangeListener(this);removePanel();stopForeground(true);super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
