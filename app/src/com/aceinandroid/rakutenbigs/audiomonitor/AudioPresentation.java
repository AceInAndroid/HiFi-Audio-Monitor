package com.aceinandroid.rakutenbigs.audiomonitor;

import java.text.SimpleDateFormat;
import java.util.*;

final class AudioPresentation {
    static String content(AudioSnapshot s,int fields) {
        if(s==null) return "正在检查 Root、音频服务与模块，请等待…";
        StringBuilder b=new StringBuilder();
        if(s.error!=null) add(b,s.error);
        else {
            if((fields&DisplayOptions.SRC)!=0) add(b,"SRC："+s.srcTitle()+ (s.srcCode().equals("UNKNOWN")?"\n"+s.srcReason():""));
            List<AudioSnapshot.Output> active=s.activeOutputs();
            int pathFields=DisplayOptions.TRACK_RATE|DisplayOptions.TRACK_BITS|DisplayOptions.OUTPUT_RATE|DisplayOptions.HAL_BITS|DisplayOptions.PROCESSING|DisplayOptions.ROUTE;
            if((fields&pathFields)!=0) {
                if(active.isEmpty()) {
                    add(b,"未观察到活动音轨；USB 独占或部分卸载路径可能不可见。");
                    if((fields&DisplayOptions.OUTPUT_RATE)!=0) add(b,s.mixersText());
                }
                for(AudioSnapshot.Output o:active) {
                    if(active.size()>1) add(b,"输出路径："+o.name);
                    if((fields&DisplayOptions.ROUTE)!=0) add(b,o.name+" · "+o.type+" · "+o.device);
                    if((fields&(DisplayOptions.TRACK_RATE|DisplayOptions.TRACK_BITS))!=0) {
                        if(o.tracks.isEmpty()) add(b,"音轨参数：不可获取");
                        for(AudioSnapshot.Track t:o.tracks) {
                            String line="音轨";
                            if((fields&DisplayOptions.TRACK_RATE)!=0) line+=" "+AudioSnapshot.rate(t.rate);
                            if((fields&DisplayOptions.TRACK_BITS)!=0) line+=" / "+AudioSnapshot.bits(t.format);
                            add(b,line);
                        }
                    }
                    if((fields&DisplayOptions.OUTPUT_RATE)!=0) add(b,(o.type.equals("MIXER")?"系统混音 ":"输出线程 ")+AudioSnapshot.rate(o.rate));
                    if((fields&DisplayOptions.HAL_BITS)!=0) add(b,"HAL 输出 "+AudioSnapshot.bits(o.hal));
                    if((fields&DisplayOptions.PROCESSING)!=0) add(b,"内部处理 "+AudioSnapshot.bits(o.processing));
                }
            }
        }
        // Environment faults remain visible regardless of chosen optional fields.
        String module=s.moduleState();
        if((fields&DisplayOptions.MODULE)!=0) add(b,module);
        else if(s.rootGranted&&!s.moduleLoaded()) add(b,"模块提示："+module);
        if((fields&DisplayOptions.HARDWARE)!=0) add(b,"硬件 PCM：\n"+s.hardwareText());
        if((fields&DisplayOptions.TIME)!=0) add(b,"更新 "+new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date(s.collectedAt)));
        if(b.length()==0) add(b,"未选择展示信息，请在“显示设置”中勾选字段。");
        return b.toString();
    }
    static String summary(AudioSnapshot s,int fields) {
        if(s!=null&&s.error!=null) return s.error;
        if(s!=null&&s.rootGranted&&!s.moduleLoaded()) return "模块提示："+s.moduleState();
        return content(s,fields).split("\n",2)[0];
    }
    static void add(StringBuilder b,String line) { if(b.length()>0)b.append('\n'); b.append(line); }
}
