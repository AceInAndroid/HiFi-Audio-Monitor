package com.aceinandroid.rakutenbigs.audiomonitor;

public final class DisplayTest {
    static int n;
    static void eq(Object want,Object got) { n++;if(!want.equals(got))throw new AssertionError("Expected "+want+" got "+got); }
    static void contains(String text,String value) {n++;if(!text.contains(value))throw new AssertionError("Missing "+value+" in "+text);}
    static void excludes(String text,String value) {n++;if(text.contains(value))throw new AssertionError("Unexpected "+value+" in "+text);}
    static AudioSnapshot sample(String module) {
        return AudioSnapshot.parse("uid=0(root)\n@@AF\n"+AudioSnapshotTest.output("MIXER",48000,true,AudioSnapshotTest.row("","yes","00000001",44100))+"@@MODULE\n"+module);
    }
    static String installed="INSTALLED=1\nversion=2.0.2\nENABLED=1\nMOUNTINFO_READABLE=1\nTARGET=/a\nTARGET=/b\n";
    static String loaded=installed+"MOUNT=/a\nMOUNT=/b\nVERIFIED=/a\nVERIFIED=/b\n";
    public static void main(String[] args) {
        DisplayOptions o=new DisplayOptions();o.width=900;o.height=0;o.font=200;o.transparency=110;o.radius=-1;o.style=99;o.overlayFields=~0;o.normalize();
        eq(480,o.width);eq(80,o.height);eq(24,o.font);eq(100,o.transparency);eq(0,o.radius);eq(3,o.style);eq(DisplayOptions.ALL,o.overlayFields);eq(0,o.translucentBackground()>>>24);
        o.transparency=0;eq(255,o.translucentBackground()>>>24);o.style=1;eq(0xfff4f7fa,o.background());o.style=2;eq(0xff000000,o.background());o.style=3;o.customBackground=0xff123456;eq(0xff123456,o.background());
        eq(NotificationGate.State.READY,NotificationGate.state(29,false,true,true));
        eq(NotificationGate.State.APP_BLOCKED,NotificationGate.state(29,false,false,true));
        eq(NotificationGate.State.CHANNEL_BLOCKED,NotificationGate.state(29,true,true,false));
        eq(NotificationGate.State.RUNTIME_PERMISSION,NotificationGate.state(33,false,true,true));
        eq(NotificationGate.State.RUNTIME_PERMISSION,NotificationGate.state(35,false,false,false));
        eq(NotificationGate.State.APP_BLOCKED,NotificationGate.state(35,true,false,true));
        eq(NotificationGate.State.CHANNEL_BLOCKED,NotificationGate.state(35,true,true,false));
        eq(NotificationGate.State.READY,NotificationGate.state(35,true,true,true));
        AudioSnapshot s=sample(loaded);eq(true,s.moduleLoaded());contains(s.moduleState(),"已加载");
        String text=AudioPresentation.content(s,DisplayOptions.TRACK_RATE);contains(text,"44.1 kHz");excludes(text,"16-bit");excludes(text,"系统混音");excludes(text,"SRC：");excludes(text,"更新");excludes(text,"模块提示");
        text=AudioPresentation.content(s,DisplayOptions.TRACK_BITS|DisplayOptions.HAL_BITS);contains(text,"16-bit");contains(text,"HAL 输出");excludes(text,"kHz");
        text=AudioPresentation.content(s,DisplayOptions.OUTPUT_RATE);contains(text,"48 kHz");excludes(text,"44.1");
        text=AudioPresentation.content(s,DisplayOptions.SRC);contains(text,"检测到采样率转换");excludes(text,"音轨 44");
        text=AudioPresentation.content(s,0);contains(text,"未选择展示信息");
        text=AudioPresentation.content(s,DisplayOptions.MODULE|DisplayOptions.TIME);contains(text,"模块 2.0.2 已加载");contains(text,"更新");
        s=sample("INSTALLED=0\n");eq(false,s.moduleLoaded());contains(s.moduleState(),"未发现");contains(AudioPresentation.content(s,0),"模块提示");
        s=sample(installed);contains(s.moduleState(),"已安装但未加载");eq(false,s.moduleLoaded());contains(AudioPresentation.summary(s,DisplayOptions.SRC),"已安装但未加载");
        s=sample(installed+"MOUNT=/a\nVERIFIED=/a\n");contains(s.moduleState(),"部分加载");eq(false,s.moduleLoaded());
        s=sample(installed+"MOUNT=/a\nMOUNT=/b\n");contains(s.moduleState(),"补丁内容校验仅通过 0 / 2");eq(false,s.moduleLoaded());
        s=sample(loaded+"DISABLED=1\n");contains(s.moduleState(),"已标记禁用");eq(false,s.moduleLoaded());
        s=sample(loaded+"ENABLED=0\n");contains(s.moduleState(),"配置已关闭");eq(false,s.moduleLoaded());
        s=sample("INSTALLED=1\n");contains(s.moduleState(),"目标清单缺失");
        s=sample(loaded.replace("MOUNTINFO_READABLE=1","MOUNTINFO_READABLE=0"));contains(s.moduleState(),"挂载信息不可读");eq(false,s.moduleLoaded());
        s=sample(loaded);s.alsaPresent=true;s.alsaFiles=1;s.alsaClosed=1;contains(s.hardwareText(),"均未打开");s.alsaReadFailed=true;contains(s.hardwareText(),"读取失败");
        s.alsaReadFailed=false;s.alsaPresent=false;s.alsaFiles=0;contains(s.hardwareText(),"此项不支持");
        s=AudioSnapshot.parse("uid=0(root)\n@@AF\nCan't find service: media.audio_flinger\n@@MODULE\nINSTALLED=0\n");contains(s.error,"服务不可用");eq(true,s.rootGranted);
        s=AudioSnapshot.parse("uid=0(root)\n@@AF\nPermission Denial\n@@MODULE\nINSTALLED=0\n");contains(s.error,"拒绝诊断访问");
        s=new AudioSnapshot();s.error="Root 授权被拒绝";contains(AudioPresentation.content(s,0),"Root 授权被拒绝");contains(s.hardwareText(),"未完成 Root");
        contains(AudioPresentation.content(null,DisplayOptions.ALL),"正在检查");
        contains(AudioPresentation.summary(null,0),"正在检查");
        contains(AudioPresentation.summary(s,0),"Root 授权被拒绝");
        contains(AudioPresentation.summary(sample(loaded),DisplayOptions.SRC),"SRC：检测到采样率转换");
        System.out.println("PASS: "+n+" display/environment/permission assertions");
    }
}
