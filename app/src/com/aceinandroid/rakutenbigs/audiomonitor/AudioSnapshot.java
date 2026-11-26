package com.aceinandroid.rakutenbigs.audiomonitor;

import java.util.*;
import java.util.regex.*;

/** Android 10 AudioFlinger reader. No Android dependencies so fixtures run on the host. */
public final class AudioSnapshot {
    public static final class Track {
        int rate, pid;
        String format;
    }
    public static final class Output {
        String name = "?", type = "?", device = "未知", hal = "未知", processing = "未知";
        int rate, declaredActive = -1;
        boolean standby = true, standbyKnown;
        final List<Track> tracks = new ArrayList<>();
        boolean active() { return standbyKnown && !standby && (declaredActive > 0 || !tracks.isEmpty()); }
    }
    public final List<Output> outputs = new ArrayList<>();
    public final List<String> hardware = new ArrayList<>();
    public final Map<String, String> config = new LinkedHashMap<>();
    public boolean moduleInstalled, moduleDisabled;
    public String version = "未知", error;
    public int mounted, targets, verified, alsaFiles, alsaClosed;
    public boolean rootGranted, alsaPresent, alsaReadFailed;
    public long collectedAt;
    public boolean moduleInfoRead;
    private static final Pattern THREAD = Pattern.compile("^Output thread .*?, name (.*?),.*?type \\d+ \\(([^)]+)\\):.*");
    private static final Pattern ACTIVE = Pattern.compile("^\\s*\\d+ Tracks of which (\\d+) are active.*");

    public static AudioSnapshot parse(String raw) {
        AudioSnapshot s = new AudioSnapshot();
        s.collectedAt = System.currentTimeMillis();
        s.rootGranted = raw.contains("uid=0(root)");
        String section = "", hwPath = "", hwFormat = "";
        Output out = null;
        boolean table = false;
        for (String line : raw.split("\\r?\\n")) {
            if (line.startsWith("@@")) {
                section = line.substring(2).trim();
                table = false;
                continue;
            }
            String t = line.trim();
            if (section.equals("AF")) {
                Matcher m = THREAD.matcher(line);
                if (m.matches()) {
                    out = new Output(); out.name = m.group(1); out.type = m.group(2);
                    s.outputs.add(out); table = false; continue;
                }
                // Record/input threads must never inherit the previous output's table.
                if (line.matches("^(Record|Input|Mmap|Duplicating) thread .*")) { out = null; table = false; }
                if (out == null) continue;
                // Only thread-level fields (two-space indent), never nested HAL/effect fields.
                if (line.startsWith("  Standby:")) { out.standby = t.endsWith("yes"); out.standbyKnown = true; }
                if (line.startsWith("  Sample rate:")) out.rate = number(t.replace("Sample rate:", "").trim().split(" ")[0]);
                if (line.startsWith("  HAL format:")) out.hal = formatName(t.substring(11).trim());
                if (line.startsWith("  Processing format:")) out.processing = formatName(t.substring(18).trim());
                if (line.startsWith("  Output device:")) {
                    int p = t.indexOf('('); out.device = p >= 0 ? t.substring(p + 1).replace(")", "").replace("AUDIO_DEVICE_OUT_", "") : t.substring(14).trim();
                }
                m = ACTIVE.matcher(line);
                if (m.matches()) { out.declaredActive = number(m.group(1)); table = false; }
                if (t.startsWith("Type") && t.contains("Active") && t.contains("SRate")) { table = true; continue; }
                if (table) {
                    String[] v = t.split("\\s+");
                    int a = -1;
                    for (int i = 1; i <= 2 && i < v.length; i++) if (v[i].equals("yes") || v[i].equals("no")) { a = i; break; }
                    if (a < 0 || v.length <= a + 8) { table = false; continue; }
                    if (!v[a].equals("yes")) continue;
                    // Type may be empty. Anchor offsets at Active, not the first token.
                    try {
                        Track tr = new Track(); tr.pid = Integer.parseInt(v[a + 1]);
                        tr.rate = Integer.parseInt(v[a + 8]); tr.format = formatHex(v[a + 6]);
                        if (tr.rate > 0 && tr.rate < 2000000) out.tracks.add(tr);
                    } catch (NumberFormatException ignored) { /* Leave declared active track as unknown. */ }
                }
            } else if (section.equals("ALSA")) {
                if (t.equals("ALSA_PRESENT=1")) s.alsaPresent=true;
                else if (t.equals("ALSA_READ_FAILED=1")) s.alsaReadFailed=true;
                else if (t.equals("closed")) s.alsaClosed++;
                else if (t.startsWith("FILE:")) { s.alsaFiles++; hwPath = t.substring(5); hwFormat = "未知"; }
                else if (t.startsWith("format:")) hwFormat = t.substring(7).trim();
                else if (t.startsWith("rate:")) s.hardware.add(hwPath.replace("/proc/asound/", "") + " · " + t.substring(5).trim() + " Hz · " + hwFormat);
            } else if (section.equals("MODULE")) {
                s.moduleInfoRead = true;
                if (t.equals("INSTALLED=1")) s.moduleInstalled = true;
                else if (t.equals("DISABLED=1")) s.moduleDisabled = true;
                else if (t.startsWith("version=")) s.version = t.substring(8);
                else if (t.startsWith("MOUNT=")) s.mounted++;
                else if (t.startsWith("TARGET=")) s.targets++;
                else if (t.startsWith("VERIFIED=")) s.verified++;
                else if (t.matches("[A-Z_]+=.*")) { int i = t.indexOf('='); s.config.put(t.substring(0, i), t.substring(i + 1)); }
            }
        }
        if (s.outputs.isEmpty()) {
            if(raw.contains("Permission Denial")) s.error="音频服务拒绝诊断访问，参数不可获取；Root 授权不代表该服务可读";
            else if(raw.contains("Can't find service")||raw.contains("service not found")) s.error="AudioFlinger 服务不可用，请稍后重新检查";
            else s.error = "未读到支持的输出线程；可能是系统转储格式不兼容，SRC 状态未知";
        }
        return s;
    }
    static int number(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }
    static String formatName(String s) {
        int p = s.indexOf("AUDIO_FORMAT_");
        return p >= 0 ? s.substring(p).replace(")", "").replace("AUDIO_FORMAT_", "") : formatHex(s.split(" ")[0]);
    }
    static String formatHex(String hex) {
        try {
            long n = Long.parseLong(hex.replace("0x", ""), 16);
            if (n == 1) return "PCM_16_BIT";
            if (n == 2) return "PCM_8_BIT";
            if (n == 3) return "PCM_32_BIT";
            if (n == 4) return "PCM_8_24_BIT";
            if (n == 5) return "PCM_FLOAT";
            if (n == 6) return "PCM_24_BIT_PACKED";
        } catch (Exception ignored) { }
        return "格式 " + hex;
    }
    public static String bits(String f) {
        if (f.equals("PCM_FLOAT")) return "32-bit float";
        if (f.equals("PCM_8_24_BIT")) return "24-bit（32 位容器）";
        if (f.equals("PCM_24_BIT_PACKED")) return "24-bit";
        if (f.equals("PCM_32_BIT")) return "32-bit";
        if (f.equals("PCM_16_BIT")) return "16-bit";
        if (f.equals("PCM_8_BIT")) return "8-bit";
        return f;
    }
    static boolean pcm(String f) { return f.startsWith("PCM_"); }
    public static String rate(int n) { return n <= 0 ? "未知" : new java.math.BigDecimal(n).movePointLeft(3).stripTrailingZeros().toPlainString() + " kHz"; }
    public List<Output> activeOutputs() { List<Output> r = new ArrayList<>(); for (Output o : outputs) if (o.active()) r.add(o); return r; }
    public String srcCode() {
        if (error != null) return "UNKNOWN";
        boolean playing = false, unknown = false, matched = false, mismatch = false;
        for (Output o : outputs) {
            if (!o.standbyKnown || (o.standby && (o.declaredActive > 0 || !o.tracks.isEmpty())) || (!o.standby && o.declaredActive != 0 && o.tracks.isEmpty())) unknown = true;
            if (!o.active()) continue;
            playing = true;
            if (o.tracks.isEmpty() || o.rate <= 0 || o.type.contains("OFFLOAD")) unknown = true;
            for (Track t : o.tracks) {
                if (!pcm(t.format) || !pcm(o.hal) || o.rate <= 0) unknown = true;
                else if (t.rate != o.rate) mismatch = true;
                else matched = true;
            }
        }
        if (mismatch) return "SRC";
        if (unknown) return "UNKNOWN";
        if (playing && matched) return "MATCH";
        return "IDLE";
    }
    public String srcTitle() {
        switch (srcCode()) {
            case "SRC": return "检测到采样率转换";
            case "MATCH": return "音轨 → 输出线程采样率一致";
            case "IDLE": return "待机 · 暂无活动音轨";
            default: return "SRC 状态未知";
        }
    }
    public String ratesText() {
        StringBuilder b = new StringBuilder();
        List<Output> active = activeOutputs();
        if (active.isEmpty()) return "未观察到活动音轨\nUSB 独占或部分卸载路径可能不经过可见混音线程。";
        for (Output o : active) {
            if (b.length() > 0) b.append("\n\n");
            b.append(o.name).append(" · ").append(o.type).append(" · ").append(o.device);
            for (Track t : o.tracks) b.append("\n音轨 ").append(rate(t.rate)).append(" / ").append(bits(t.format)).append(" · PID ").append(t.pid);
            if (o.tracks.isEmpty()) b.append("\n音轨参数：未知");
            b.append("\n").append(o.type.equals("MIXER") ? "系统混音 " : "输出线程 ").append(rate(o.rate));
            b.append("\nHAL 输出 ").append(bits(o.hal));
            b.append("\n内部处理 ").append(bits(o.processing));
        }
        return b.toString();
    }
    public String mixersText() {
        StringBuilder b = new StringBuilder();
        for (Output o : outputs) if (o.type.equals("MIXER")) {
            if (b.length() > 0) b.append("\n");
            b.append(o.name).append("  ").append(rate(o.rate)).append(" · ").append(o.standby ? "待机配置" : "运行中");
        }
        return b.length() == 0 ? "混音线程未知" : b.toString();
    }
    public String srcReason() {
        if(error!=null) return error;
        for(Output o:outputs) {
            if(o.standby && (o.declaredActive>0 || !o.tracks.isEmpty())) return "音频线程正在切换状态，请等待下一次刷新。";
            if(o.active() && (o.type.contains("OFFLOAD") || !pcm(o.hal))) return "压缩 / 卸载输出无法按 PCM 音轨比较采样率。";
        }
        return "活动轨道或输出参数缺失 / 格式不受支持；无法确认这一段是否存在 SRC。";
    }
    public String hardwareText() {
        if(!rootGranted && error!=null) return "未完成 Root 读取，硬件参数未知。";
        if(!hardware.isEmpty()) return String.join("\n",hardware)+"\n硬件 PCM 未自动对应到音轨；DAC 有效精度未知。";
        if(alsaReadFailed) return "ALSA 参数读取失败，硬件采样率与格式未知。";
        if(alsaFiles>0 && alsaClosed==alsaFiles) return "可读的 "+alsaFiles+" 个 ALSA PCM 均未打开；可能处于待机或使用其他输出路径。硬件参数未知。";
        if(!alsaPresent && alsaFiles==0) return "系统未暴露可读的 ALSA PCM 参数；此项不支持或不可访问。";
        return "未获取到运行中的硬件 PCM 参数；HAL 格式不等于 DAC 实际精度。";
    }
    public boolean moduleLoaded() {
        return "1".equals(config.get("MOUNTINFO_READABLE")) && moduleInstalled && !moduleDisabled && !"0".equals(config.get("ENABLED")) && targets>0 && mounted==targets && verified==targets;
    }
    public String moduleState() {
        if(!moduleInfoRead) return "模块状态未能检查，请先完成 Root 诊断";
        if(!moduleInstalled) return "未发现 HiFi SRC Bypass 安装目录；仍可监视系统音频";
        if(moduleDisabled) return "模块已标记禁用；当前挂载 "+mounted+" / "+targets+"，重启后的加载状态需重新检查";
        if("0".equals(config.get("ENABLED"))) return "模块配置已关闭（ENABLED=0）；挂载 "+mounted+" / "+targets;
        if(targets==0) return "模块 "+version+" 已安装，但目标清单缺失 / 不可读，无法确认加载";
        if(!"1".equals(config.get("MOUNTINFO_READABLE"))) return "模块 "+version+" 已安装，但挂载信息不可读，加载状态未知";
        if(mounted==0) return "模块 "+version+" 已安装但未加载（目标挂载 0 / "+targets+"）";
        if(mounted<targets) return "模块部分加载：挂载 "+mounted+" / "+targets+"，请检查模块日志";
        if(verified<targets) return "模块已挂载，但补丁内容校验仅通过 "+verified+" / "+targets+"；无法确认全部补丁生效";
        return "模块 "+version+" 已加载：挂载与补丁内容校验 "+verified+" / "+targets;
    }
    public String moduleText() {
        return moduleState()+"\n配置混音率 "+config.getOrDefault("MIXER_RATE","未知")+" Hz"+
            "\n配置上限 "+config.getOrDefault("MAX_RATE","未知")+" Hz / "+config.getOrDefault("BIT_DEPTH","未知")+"-bit"+
            "\n配置与加载状态不能代替实时播放路径的 SRC 判断。";
    }
    public String environmentText() {
        return (rootGranted?"Root：已授权":"Root：未确认 / 不可用")+
            "\n音频参数："+(error!=null?error:outputs.size()+" 条输出线程可解析；"+srcTitle())+
            "\n"+moduleState()+"\n硬件参数："+hardwareText()+
            "\n兼容边界：按 Android 10 转储格式解析；参数不可读或路径不可见时显示未知。";
    }
}
