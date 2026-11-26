package com.aceinandroid.rakutenbigs.audiomonitor;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

final class NoticeAccess {
    static final String DATA="audio_details",SERVICE="monitor_service";
    static void channels(Context c) {
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel data=new NotificationChannel(DATA,"实时音频参数",NotificationManager.IMPORTANCE_LOW);
        data.setDescription("展开通知查看所选音频参数；开关位于 HiFi 音频监视内"); data.setSound(null,null); data.enableVibration(false);
        NotificationChannel service=new NotificationChannel(SERVICE,"后台监视运行状态",NotificationManager.IMPORTANCE_MIN);
        service.setDescription("悬浮窗后台运行所需的前台服务通知；不展示音频详情"); service.setSound(null,null);
        n.createNotificationChannel(data); n.createNotificationChannel(service);
    }
    static NotificationGate.State state(Context c) {
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=n.getNotificationChannel(DATA);
        return NotificationGate.state(Build.VERSION.SDK_INT,Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED,
            n.areNotificationsEnabled(),ch!=null&&ch.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static String description(Context c) {
        switch(state(c)) {
            case RUNTIME_PERMISSION: return "通知权限未允许：Android 13 及以上需要申请通知权限";
            case APP_BLOCKED: return "应用通知被系统关闭：请在系统通知设置中开启";
            case CHANNEL_BLOCKED: return "“实时音频参数”通知类别被关闭：请进入该类别开启";
            default: return "通知权限与“实时音频参数”类别：可用"+(Build.VERSION.SDK_INT<33?"（本系统无需运行时弹窗）":"");
        }
    }
    static Intent settings(Context c) {
        NotificationGate.State s=state(c);
        if(s==NotificationGate.State.CHANNEL_BLOCKED) return new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,c.getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,DATA);
        return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.getPackageName());
    }
}
