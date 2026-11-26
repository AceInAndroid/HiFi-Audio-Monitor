package com.aceinandroid.rakutenbigs.audiomonitor;

import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class Monitor {
    interface Listener { void update(AudioSnapshot s); }
    private static final Monitor INSTANCE = new Monitor();
    static Monitor get() { return INSTANCE; }
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Listener> listeners = new HashSet<>();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> polling;
    private AudioSnapshot latest;
    private static final String SCRIPT =
        "id; echo @@AF; dumpsys media.audio_flinger; echo @@ALSA; " +
        "[ -d /proc/asound ] && echo ALSA_PRESENT=1; " +
        "for f in /proc/asound/card*/pcm*p/sub*/hw_params; do [ -e \"$f\" ] || continue; echo FILE:$f; " +
        "cat \"$f\" || echo ALSA_READ_FAILED=1; done; " +
        "echo @@MODULE; m=/data/adb/modules/hifi_src_bypass; d=/data/adb/hifi_src_bypass; " +
        "if [ -f $m/module.prop ]; then echo INSTALLED=1; cat $m/module.prop; " +
        "[ -f $m/disable ] && echo DISABLED=1; cat $d/config.conf; " +
        "[ -r /proc/1/mountinfo ] && echo MOUNTINFO_READABLE=1; " +
        "while IFS='|' read -r target patched stock; do [ -z \"$target\" ] && continue; echo TARGET=$target; " +
        "if awk -v p=\"$target\" '$5==p {found=1} END {exit !found}' /proc/1/mountinfo; then " +
        "echo MOUNT=$target; cmp -s \"$target\" \"$patched\" && echo VERIFIED=$target; fi; " +
        "done < $d/targets.lst; else echo INSTALLED=0; fi; echo @@END";
    void refresh() { worker.execute(this::collect); }
    synchronized void add(Listener l) {
        listeners.add(l);
        if (latest != null && System.currentTimeMillis()-latest.collectedAt<10000) main.post(() -> { synchronized (Monitor.this) { if (listeners.contains(l)) l.update(latest); } });
        if (polling == null) polling = worker.scheduleWithFixedDelay(this::collect, 0, 4, TimeUnit.SECONDS);
    }
    synchronized void remove(Listener l) {
        listeners.remove(l);
        if (listeners.isEmpty() && polling != null) { polling.cancel(false); polling = null; }
    }
    private void collect() {
        AudioSnapshot s;
        try {
            String raw = root(SCRIPT);
            if (!raw.contains("uid=0(root)")) throw new IOException("未获得 Root 权限");
            if (!raw.contains("@@END")) throw new IOException("音频转储不完整");
            s = AudioSnapshot.parse(raw);
        } catch (Exception e) {
            s = new AudioSnapshot(); s.collectedAt = System.currentTimeMillis();
            Throwable cause=e instanceof ExecutionException?e.getCause():e;
            String detail=cause.getMessage()==null?cause.toString():cause.getMessage();
            if(detail.contains("error=2")) s.error="未找到 su：设备未 Root 或当前环境未提供 su。请先安装并启用兼容的 Root 管理器。";
            else if(detail.contains("su 返回")||detail.contains("未获得 Root")) s.error="Root 授权被拒绝或 su 不可用（"+detail+"）。请在 Magisk 的超级用户页面允许本应用后重新检查。";
            else if(detail.contains("超时")) s.error="Root 请求 / 诊断超时。请先处理授权弹窗；若已授权，请稍后重新检查。";
            else s.error="诊断读取失败："+detail+"。当前参数未知，请重新检查。";
        }
        AudioSnapshot result = s;
        main.post(() -> {
            synchronized (Monitor.this) {
                latest = result;
                for (Listener l : new ArrayList<>(listeners)) l.update(result);
            }
        });
    }
    private static String root(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        FutureTask<String> reader = new FutureTask<>(() -> {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = p.getInputStream()) {
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) != -1) {
                    if (out.size() + n > 4 * 1024 * 1024) throw new IOException("转储超过 4 MiB");
                    out.write(b, 0, n);
                }
            }
            return out.toString("UTF-8");
        });
        Thread t = new Thread(reader, "root-output"); t.setDaemon(true); t.start();
        try {
            if (!p.waitFor(10, TimeUnit.SECONDS)) throw new IOException("Root 读取超时");
            String text = reader.get(2, TimeUnit.SECONDS);
            if (p.exitValue() != 0) throw new IOException("su 返回 " + p.exitValue());
            return text;
        } finally { p.destroyForcibly(); reader.cancel(true); }
    }
}
