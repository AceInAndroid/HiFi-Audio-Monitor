package com.aceinandroid.rakutenbigs.audiomonitor;

import java.nio.file.*;

public final class AudioSnapshotTest {
    private static int checks;
    static void eq(Object expected,Object actual) { checks++; if(!expected.equals(actual)) throw new AssertionError("Expected "+expected+" got "+actual); }
    static String output(String type,int rate,boolean active,String rows) {
        return "Output thread 0x123, name AudioOut_1, tid 123, type 0 ("+type+"):\n"+
            "  Standby: "+(active?"no":"yes")+"\n  Sample rate: "+rate+" Hz\n  HAL format: 0x1 (AUDIO_FORMAT_PCM_16_BIT)\n"+
            "  Processing format: 0x5 (AUDIO_FORMAT_PCM_FLOAT)\n  Output device: 0x2 (AUDIO_DEVICE_OUT_SPEAKER)\n"+
            "      Standby: yes\n  1 Tracks of which "+(active?1:0)+" are active\n"+
            "    Type Id Active Client Session Port Id S Flags Format Chn mask SRate ST Usg CT\n"+rows+"\n";
    }
    static String row(String type,String active,String format,int rate) { return "  "+type+" 56 "+active+" 111 25 29 A 0x000 "+format+" 00000003 "+rate+" 3 e 2 0\n"; }
    public static void main(String[] args) throws Exception {
        String matched=output("MIXER",48000,true,row("","yes","00000001",48000));
        AudioSnapshot s=AudioSnapshot.parse("@@AF\n"+matched);
        eq("MATCH",s.srcCode()); eq(48000,s.outputs.get(0).rate); eq(48000,s.outputs.get(0).tracks.get(0).rate);
        eq("16-bit",AudioSnapshot.bits(s.outputs.get(0).hal)); eq("32-bit float",AudioSnapshot.bits(s.outputs.get(0).processing));
        eq("SPEAKER",s.outputs.get(0).device);
        String mismatch=output("MIXER",48000,true,row("F1","yes","00000001",44100));
        eq("SRC",AudioSnapshot.parse("@@AF\n"+mismatch).srcCode());
        eq("IDLE",AudioSnapshot.parse("@@AF\n"+output("MIXER",48000,false,row("F1","no","00000001",44100))).srcCode());
        eq("MATCH",AudioSnapshot.parse("@@AF\n"+output("DIRECT",96000,true,row("","yes","00000006",96000))).srcCode());
        eq("UNKNOWN",AudioSnapshot.parse("@@AF\n"+output("OFFLOAD",48000,true,row("","yes","04000000",48000))).srcCode());
        eq("UNKNOWN",AudioSnapshot.parse("@@AF\n"+output("MIXER",48000,true,"unrecognized track format")).srcCode());
        eq("SRC",AudioSnapshot.parse("@@AF\n"+matched+mismatch).srcCode());
        eq(2,AudioSnapshot.parse("@@AF\n"+matched+mismatch).activeOutputs().size());
        eq("UNKNOWN",AudioSnapshot.parse("@@AF\nnot an audio dump").srcCode());
        eq("UNKNOWN",AudioSnapshot.parse("@@AF\n"+matched.replace("  Standby: no\n", "")).srcCode());
        String m="@@MODULE\nINSTALLED=1\nversion=2.0.2\nMIXER_RATE=48000\nMAX_RATE=384000\nBIT_DEPTH=32\nTARGET=/a\nMOUNT=/a\nTARGET=/b\n";
        s=AudioSnapshot.parse("@@AF\n"+matched+m); eq(1,s.mounted); eq(2,s.targets); eq("2.0.2",s.version); eq("384000",s.config.get("MAX_RATE"));
        eq("MATCH",s.srcCode());
        s=AudioSnapshot.parse("@@AF\n"+matched+"@@ALSA\nFILE:/proc/asound/card0/pcm0p/sub0/hw_params\nclosed\nFILE:/proc/asound/card1/pcm0p/sub0/hw_params\nformat: S24_3LE\nrate: 96000 (96000/1)\n");
        eq(1,s.hardware.size()); eq(true,s.hardware.get(0).contains("96000")); eq(true,s.hardware.get(0).contains("S24_3LE"));
        eq("11.025 kHz",AudioSnapshot.rate(11025));
        eq("UNKNOWN",AudioSnapshot.parse("@@AF\n"+matched.replace("  Standby: no", "  Standby: yes")).srcCode());
        if(args.length>0) { s=AudioSnapshot.parse("@@AF\n"+new String(Files.readAllBytes(Paths.get(args[0])),"UTF-8")); eq("IDLE",s.srcCode()); eq(6,s.outputs.size()); eq(48000,s.outputs.get(0).rate); }
        if(args.length>2) {
            s=AudioSnapshot.parse("@@AF\n"+new String(Files.readAllBytes(Paths.get(args[1])),"UTF-8")); eq("UNKNOWN",s.srcCode()); eq(44100,s.outputs.get(2).tracks.get(0).rate); eq(48000,s.outputs.get(2).rate);
            s=AudioSnapshot.parse("@@AF\n"+new String(Files.readAllBytes(Paths.get(args[2])),"UTF-8")); eq("MATCH",s.srcCode());
            eq(48000,s.activeOutputs().get(0).tracks.get(0).rate); eq("PCM_16_BIT",s.activeOutputs().get(0).hal);
        }
        System.out.println("PASS: "+checks+" assertions");
    }
}
