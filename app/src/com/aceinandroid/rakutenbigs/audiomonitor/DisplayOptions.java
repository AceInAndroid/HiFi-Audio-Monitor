package com.aceinandroid.rakutenbigs.audiomonitor;

/** Persisted presentation values; no Android dependency. */
final class DisplayOptions {
    static final int SRC=1, TRACK_RATE=2, TRACK_BITS=4, OUTPUT_RATE=8, HAL_BITS=16,
        PROCESSING=32, ROUTE=64, HARDWARE=128, MODULE=256, TIME=512;
    static final int ALL=1023, DEFAULT=SRC|TRACK_RATE|TRACK_BITS|OUTPUT_RATE|HAL_BITS|ROUTE|TIME;
    static final int[] FIELDS={SRC,TRACK_RATE,TRACK_BITS,OUTPUT_RATE,HAL_BITS,PROCESSING,ROUTE,HARDWARE,MODULE,TIME};
    static final String[] LABELS={"SRC 判断","音轨采样率","音轨位深","系统混音 / 输出线程采样率","HAL 输出位深","混音器内部处理格式","线程类型与输出设备","ALSA 硬件参数","模块加载状态","更新时间"};
    int width=288,height=205,font=12,transparency=8,radius=18,style=0;
    int overlayFields=DEFAULT,notificationFields=DEFAULT;
    int customBackground=0xff18222e,customText=0xffe9f0f5,customAccent=0xff5bdcb6;
    boolean overlay,notification,mono,collapsed;
    int x=12,y=270;
    void normalize() {
        width=clamp(width,180,480); height=clamp(height,80,600); font=clamp(font,10,24);
        transparency=clamp(transparency,0,100); radius=clamp(radius,0,32); style=clamp(style,0,3);
        overlayFields &= ALL; notificationFields &= ALL;
    }
    static int clamp(int n,int low,int high) { return Math.max(low,Math.min(n,high)); }
    int background() { return style==1?0xfff4f7fa:style==2?0xff000000:style==3?customBackground:0xff18222e; }
    int text() { return style==1?0xff162333:style==3?customText:0xffe9f0f5; }
    int accent() { return style==1?0xff006b56:style==3?customAccent:0xff5bdcb6; }
    int translucentBackground() { return (background()&0xffffff)|((100-transparency)*255/100<<24); }
}
