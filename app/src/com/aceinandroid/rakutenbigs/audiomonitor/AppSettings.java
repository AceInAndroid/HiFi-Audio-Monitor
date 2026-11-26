package com.aceinandroid.rakutenbigs.audiomonitor;

import android.content.*;

final class AppSettings {
    static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("display",Context.MODE_PRIVATE); }
    static DisplayOptions read(Context c) {
        android.content.SharedPreferences p=prefs(c); DisplayOptions o=new DisplayOptions();
        o.width=p.getInt("width",o.width); o.height=p.getInt("height",o.height); o.font=p.getInt("font",o.font);
        o.transparency=p.getInt("transparency",o.transparency); o.radius=p.getInt("radius",o.radius); o.style=p.getInt("style",0);
        o.overlayFields=p.getInt("overlayFields",o.overlayFields); o.notificationFields=p.getInt("notificationFields",o.notificationFields);
        o.customBackground=p.getInt("customBackground",o.customBackground); o.customText=p.getInt("customText",o.customText); o.customAccent=p.getInt("customAccent",o.customAccent);
        o.overlay=p.getBoolean("overlay",false); o.notification=p.getBoolean("notification",false); o.mono=p.getBoolean("mono",false);
        o.collapsed=p.getBoolean("collapsed",false); o.x=p.getInt("x",o.x); o.y=p.getInt("y",o.y); o.normalize(); return o;
    }
    static void integer(Context c,String key,int value) { prefs(c).edit().putInt(key,value).apply(); }
    static void flag(Context c,String key,boolean value) { prefs(c).edit().putBoolean(key,value).apply(); }
}
