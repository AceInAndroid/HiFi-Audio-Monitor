package com.aceinandroid.rakutenbigs.audiomonitor;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity implements Monitor.Listener,SharedPreferences.OnSharedPreferenceChangeListener {
    private LinearLayout page;
    private ScrollView pageScroll;
    private TextView live,environment,status,rates,mixers,hardware,module,testStatus;
    private Switch overlaySwitch,notificationSwitch;
    private Spinner styleSpinner;
    private AudioSnapshot latest;
    private boolean updating,pendingOverlay,pendingNotification,waitingSettings;
    private int tab;
    private static volatile boolean testing,stopTest;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); NoticeAccess.channels(this);
        if(b!=null) {tab=b.getInt("tab");pendingOverlay=b.getBoolean("pendingOverlay");pendingNotification=b.getBoolean("pendingNotification");waitingSettings=b.getBoolean("waitingSettings");}
        getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);
        LinearLayout root=Ui.column(this,16);root.setBackgroundColor(Ui.BG);setContentView(root);
        root.addView(Ui.heading(this,"HiFi 音频监视",25));
        live=Ui.text(this,"正在检查环境…",12,Ui.MUTED);root.addView(live);
        overlaySwitch=new Switch(this);overlaySwitch.setText("悬浮窗");overlaySwitch.setTextColor(Ui.TEXT);overlaySwitch.setMinHeight(Ui.dp(this,44));root.addView(overlaySwitch);
        notificationSwitch=new Switch(this);notificationSwitch.setText("通知栏音频信息");notificationSwitch.setTextColor(Ui.TEXT);notificationSwitch.setMinHeight(Ui.dp(this,44));root.addView(notificationSwitch);
        overlaySwitch.setOnCheckedChangeListener((v,on) -> {
            if(updating)return;
            if(on&&!Settings.canDrawOverlays(this)) {resetSwitches();guideOverlay();}
            else {AppSettings.flag(this,"overlay",on);AppSettings.prefs(this).edit().remove("serviceError").apply();OverlayService.sync(this);}
        });
        notificationSwitch.setOnCheckedChangeListener((v,on) -> {
            if(updating)return;
            if(on&&NoticeAccess.state(this)!=NotificationGate.State.READY) {resetSwitches();guideNotification(true);}
            else {AppSettings.flag(this,"notification",on);OverlayService.sync(this);}
        });
        LinearLayout tabs=new LinearLayout(this);root.addView(tabs);
        String[] labels={"实时状态","显示设置","诊断与帮助"};
        for(int i=0;i<labels.length;i++) {
            int selected=i;Button btn=new Button(this);btn.setAllCaps(false);btn.setText(labels[i]);btn.setTextSize(12);btn.setTextColor(Ui.TEXT);
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.CARD));
            tabs.addView(btn,new LinearLayout.LayoutParams(0,Ui.dp(this,48),1));btn.setOnClickListener(v -> showTab(selected));
        }
        pageScroll=new ScrollView(this);root.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));page=Ui.column(this,0);pageScroll.addView(page);
        showTab(tab);
    }
    @Override protected void onSaveInstanceState(Bundle out) {super.onSaveInstanceState(out);out.putInt("tab",tab);out.putBoolean("pendingOverlay",pendingOverlay);out.putBoolean("pendingNotification",pendingNotification);out.putBoolean("waitingSettings",waitingSettings);}
    @Override public void onStart() {super.onStart();AppSettings.prefs(this).registerOnSharedPreferenceChangeListener(this);Monitor.get().add(this);}
    @Override public void onResume() {
        super.onResume();
        if(waitingSettings) {
            waitingSettings=false;
            if(pendingOverlay&&Settings.canDrawOverlays(this)) AppSettings.flag(this,"overlay",true);
            if(pendingNotification&&NoticeAccess.state(this)==NotificationGate.State.READY) AppSettings.flag(this,"notification",true);
            pendingOverlay=false;pendingNotification=false;
        }
        if(AppSettings.read(this).overlay&&!Settings.canDrawOverlays(this))AppSettings.flag(this,"overlay",false);
        if(AppSettings.read(this).notification&&NoticeAccess.state(this)!=NotificationGate.State.READY)AppSettings.flag(this,"notification",false);
        resetSwitches();OverlayService.sync(this);render();
    }
    @Override public void onStop() {Monitor.get().remove(this);AppSettings.prefs(this).unregisterOnSharedPreferenceChangeListener(this);super.onStop();}
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {resetSwitches();render();}
    private void resetSwitches() {
        if(overlaySwitch==null)return;updating=true;DisplayOptions o=AppSettings.read(this);
        overlaySwitch.setChecked(o.overlay);notificationSwitch.setChecked(o.notification);
        if(styleSpinner!=null&&styleSpinner.getSelectedItemPosition()!=o.style)styleSpinner.setSelection(o.style);
        updating=false;
    }
    private void showTab(int selected) {
        tab=selected;page.removeAllViews();environment=status=rates=mixers=hardware=module=null;styleSpinner=null;
        if(tab==0) {
            status=Ui.card(page,"SRC · 音轨 → 输出线程");
            environment=Ui.card(page,"环境检查");
            rates=Ui.card(page,"活动播放路径");mixers=Ui.card(page,"系统混音率 · 待机配置单独标注");
            hardware=Ui.card(page,"硬件 PCM · ALSA");module=Ui.card(page,"模块加载与能力配置");
            Ui.button(page,"重新检查环境",v -> {live.setText("正在重新检查 Root 与音频参数…");Monitor.get().refresh();});
            Ui.button(page,"通知权限与系统设置",v -> guideNotification(false));
            Ui.button(page,"悬浮窗权限设置",v -> guideOverlay());
        } else if(tab==1) {
            page.addView(Ui.text(this,"设置自动保存，开启显示后实时应用。窗口超出屏幕时会自动收敛；透明度只影响背景，保留文字清晰度。",13,Ui.MUTED));
            DisplayOptions o=AppSettings.read(this);
            slider("悬浮窗宽度","width",180,480,o.width," dp");slider("悬浮窗内容高度","height",80,600,o.height," dp");
            slider("文字大小","font",10,24,o.font," sp");slider("背景透明度","transparency",0,100,o.transparency,"%");slider("圆角","radius",0,32,o.radius," dp");
            page.addView(Ui.heading(this,"悬浮窗样式",18));styleSpinner=new Spinner(this);
            ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"深色","浅色","纯黑 OLED","自定义配色"});
            styleSpinner.setAdapter(adapter);styleSpinner.setSelection(o.style);page.addView(styleSpinner);
            styleSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int pos,long id) {if(!updating&&AppSettings.read(MainActivity.this).style!=pos)AppSettings.integer(MainActivity.this,"style",pos);}
                public void onNothingSelected(android.widget.AdapterView<?> p) {}
            });
            color("背景颜色","customBackground",o.customBackground);color("文字颜色","customText",o.customText);color("强调颜色","customAccent",o.customAccent);
            CheckBox mono=new CheckBox(this);mono.setText("使用等宽字体");mono.setTextColor(Ui.TEXT);mono.setChecked(o.mono);page.addView(mono);mono.setOnCheckedChangeListener((b,on) -> AppSettings.flag(this,"mono",on));
            Ui.button(page,"将悬浮窗移回屏幕并展开",v -> AppSettings.prefs(this).edit().putInt("x",12).putInt("y",270).putBoolean("collapsed",false).apply());
            fields("悬浮窗展示信息","overlayFields",o.overlayFields);fields("通知栏展示信息","notificationFields",o.notificationFields);
            page.addView(Ui.text(this,"环境读取失败与模块未加载等问题会保留提示，避免隐藏错误。关闭音频信息通知后，后台悬浮窗仍需要一条系统运行通知。",13,Ui.MUTED));
        } else {
            environment=Ui.card(page,"兼容性与环境检查");
            Ui.button(page,"重新检查环境",v -> Monitor.get().refresh());
            Ui.button(page,"打开 Root 管理器",v -> openRootManager());
            Ui.button(page,"通知权限与系统设置",v -> guideNotification(false));Ui.button(page,"悬浮窗权限设置",v -> guideOverlay());
            Ui.card(page,"读数说明").setText("音轨是播放器提交的格式，不一定是音乐文件原始格式。HAL 位深、内部处理与 DAC 有效精度是不同指标。采样率一致仅说明当前可见的一段一致，不能证明全链路 bit-perfect。\n\nUSB 独占、压缩卸载与厂商 DSP 路径可能不可见。无活动音轨时显示待机；不支持或读不到参数时显示未知。\n\n模块不存在、被禁用、未挂载、部分挂载或补丁内容校验失败，会分别提示；配置上限不是实时输出参数。\n\n监视过程仅读取诊断数据，无网络权限。更新周期为读取完成后等待 4 秒。关闭两个显示开关后不在后台采集。系统可能限制锁屏 / 后台刷新。");
            Ui.card(page,"静音诊断").setText("生成 18 秒全零 PCM 音轨，不调节音量。建议先暂停音乐。它用于验证监视逻辑，不能替代音乐播放器或 USB DAC 的实际测试。");
            testStatus=Ui.text(this,testing?"静音测试运行中":"测试未运行",13,Ui.MUTED);page.addView(testStatus);
            Ui.button(page,"静音测试 44.1 kHz · 18 秒",v -> test(44100));Ui.button(page,"静音测试 48 kHz · 18 秒",v -> test(48000));Ui.button(page,"停止静音测试",v -> stopTest=true);
        }
        resetSwitches();render();pageScroll.post(() -> pageScroll.scrollTo(0,0));
    }
    private void slider(String label,String key,int low,int high,int initial,String unit) {
        TextView value=Ui.text(this,label+"："+initial+unit,14,Ui.TEXT);page.addView(value);
        SeekBar seek=new SeekBar(this);seek.setContentDescription(label);seek.setMax(high-low);seek.setProgress(initial-low);page.addView(seek);
        Handler handler=new Handler(Looper.getMainLooper());Runnable save=() -> AppSettings.integer(this,key,seek.getProgress()+low);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s,int p,boolean user) {value.setText(label+"："+(p+low)+unit);if(user){handler.removeCallbacks(save);handler.postDelayed(save,180);}}
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {handler.removeCallbacks(save);save.run();}
        });
    }
    private void color(String label,String key,int initial) {
        Button button=Ui.button(page,label+" "+String.format(Locale.ROOT,"#%06X",initial&0xffffff),v -> {});
        button.setOnClickListener(v -> {
            EditText input=new EditText(this);input.setSingleLine(true);input.setHint("#RRGGBB，例如 #18222E");
            int current=AppSettings.prefs(this).getInt(key,initial);input.setText(String.format(Locale.ROOT,"#%06X",current&0xffffff));
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle(label).setView(input).setNegativeButton("取消",null).setPositiveButton("应用",null).create();
            dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
                String text=input.getText().toString().trim();if(!text.matches("#[0-9a-fA-F]{6}")){input.setError("请输入 # 加六位十六进制颜色");return;}
                AppSettings.prefs(this).edit().putInt(key,Color.parseColor(text)).putInt("style",3).apply();button.setText(label+" "+text.toUpperCase(Locale.ROOT));dialog.dismiss();
            }));dialog.show();
        });
    }
    private void fields(String title,String key,int selected) {
        page.addView(Ui.heading(this,title,18));
        for(int i=0;i<DisplayOptions.FIELDS.length;i++) {
            int bit=DisplayOptions.FIELDS[i];CheckBox check=new CheckBox(this);check.setText(DisplayOptions.LABELS[i]);check.setContentDescription(title+" · "+DisplayOptions.LABELS[i]);check.setTextColor(Ui.TEXT);check.setChecked((selected&bit)!=0);page.addView(check);
            check.setOnCheckedChangeListener((b,on) -> {int value=AppSettings.prefs(this).getInt(key,DisplayOptions.DEFAULT);AppSettings.integer(this,key,on?value|bit:value&~bit);});
        }
    }
    @Override public void update(AudioSnapshot s) {latest=s;render();}
    private void render() {
        if(live==null)return;
        String root=latest==null?"Root 检查中":latest.rootGranted?"Root 已授权":"Root 不可用 / 未确认";
        live.setText(root+" · Android "+Build.VERSION.RELEASE+" · "+(OverlayService.running?"后台监视运行中":"后台显示已停止"));
        if(environment!=null)environment.setText("系统：Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+
            "\n悬浮窗权限："+(Settings.canDrawOverlays(this)?"已允许":"未允许；开启开关时将引导授权")+
            "\n"+NoticeAccess.description(this)+"\n"+(latest==null?"正在检查 Root、音频服务、模块挂载与参数可读性…":tab==0?latest.moduleState()+"\n更多检查结果见“诊断与帮助”。":latest.environmentText())+
            (AppSettings.prefs(this).getString("serviceError","").isEmpty()?"":"\n"+AppSettings.prefs(this).getString("serviceError","")));
        if(status!=null) {status.setText(latest==null?"检查中…":latest.error!=null?latest.error:latest.srcTitle()+(latest.srcCode().equals("UNKNOWN")?"\n"+latest.srcReason():""));status.setTextColor(latest==null?Ui.MUTED:Ui.statusColor(latest));}
        if(rates!=null)rates.setText(latest==null?"检查中…":latest.error!=null?"参数未知":latest.ratesText());
        if(mixers!=null)mixers.setText(latest==null?"检查中…":latest.error!=null?"参数未知":latest.mixersText());
        if(hardware!=null)hardware.setText(latest==null?"检查中…":latest.hardwareText());
        if(module!=null)module.setText(latest==null?"检查中…":latest.moduleText());
    }
    private void guideOverlay() {
        pendingOverlay=!AppSettings.read(this).overlay;
        new AlertDialog.Builder(this).setTitle("悬浮窗权限").setMessage("请在系统页面允许本应用显示在其他应用上层。返回后会检查授权结果，只有已允许才会开启悬浮窗。")
            .setNegativeButton("取消",(d,w) -> pendingOverlay=false).setOnCancelListener(d -> pendingOverlay=false)
            .setPositiveButton("打开权限设置",(d,w) -> openSettings(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())))).show();
    }
    private void guideNotification(boolean enableAfter) {
        pendingNotification=enableAfter;
        NotificationGate.State state=NoticeAccess.state(this);
        String detail=NoticeAccess.description(this)+"。\n\n"+(Build.VERSION.SDK_INT<33?"本机不需要弹窗申请；系统设置中必须允许应用通知，并开启“实时音频参数”类别。":"请允许应用通知，并保持“实时音频参数”类别开启。")+
            "\n\n"+(enableAfter?"授权返回后会重新检查，检查通过才开启音频信息通知。":"在系统页面可以查看或调整通知类别。")+
            "\n通知信息需要展开查看；后台悬浮窗的运行通知由系统要求保留。";
        boolean runtime=state==NotificationGate.State.RUNTIME_PERMISSION&&Build.VERSION.SDK_INT>=33&&(!AppSettings.prefs(this).getBoolean("askedNotifications",false)||shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS));
        new AlertDialog.Builder(this).setTitle("通知权限与显示设置").setMessage(detail).setNegativeButton("取消",(d,w) -> pendingNotification=false)
            .setOnCancelListener(d -> pendingNotification=false).setPositiveButton(runtime?"申请通知权限":"打开系统通知设置",(d,w) -> {
                if(runtime) {AppSettings.flag(this,"askedNotifications",true);requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},7);}
                else openSettings(NoticeAccess.settings(this));
            }).show();
    }
    private void openSettings(Intent intent) {
        try {waitingSettings=true;startActivity(intent);}
        catch(ActivityNotFoundException e) {
            try {startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException missing) {waitingSettings=false;pendingOverlay=pendingNotification=false;Toast.makeText(this,"系统没有提供设置入口，请从设置 → 应用 → HiFi 音频监视手动授权",Toast.LENGTH_LONG).show();}
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==7) {
            if(NoticeAccess.state(this)==NotificationGate.State.READY) {
                if(pendingNotification)AppSettings.flag(this,"notification",true);pendingNotification=false;OverlayService.sync(this);
            } else {
                AppSettings.flag(this,"notification",false);
                new AlertDialog.Builder(this).setTitle("通知尚未允许").setMessage("音频信息通知保持关闭。可以在系统设置中允许通知，再返回开启；悬浮窗可单独使用。")
                    .setNegativeButton("稍后",(d,w) -> pendingNotification=false).setOnCancelListener(d -> pendingNotification=false)
                    .setPositiveButton("去系统设置",(d,w) -> openSettings(NoticeAccess.settings(this))).show();
            }
            resetSwitches();render();
        }
    }
    private void openRootManager() {
        Intent manager=getPackageManager().getLaunchIntentForPackage("com.topjohnwu.magisk");
        if(manager!=null)startActivity(manager);else new AlertDialog.Builder(this).setTitle("未找到默认 Magisk 入口").setMessage("Root 管理器可能被隐藏或改名。请手动打开正在使用的 Root 管理器，在超级用户页面允许 HiFi 音频监视；完成后返回重新检查。").setPositiveButton("知道了",null).show();
    }
    private void test(int rate) {
        if (testing) { Toast.makeText(this,"请先停止当前测试",Toast.LENGTH_SHORT).show(); return; }
        testing=true; stopTest=false; testStatus.setText("静音测试运行中："+AudioSnapshot.rate(rate));
        new Thread(() -> {
            AudioTrack track=null; String result="静音测试已结束";
            try {
                int size=Math.max(4096,AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT));
                track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(size).setTransferMode(AudioTrack.MODE_STREAM).build();
                track.play(); byte[] silence=new byte[size]; long end=SystemClock.elapsedRealtime()+18000;
                while (!stopTest && SystemClock.elapsedRealtime()<end) { if(track.write(silence,0,silence.length)<0) throw new IllegalStateException("AudioTrack 写入失败"); }
            } catch (Exception e) { result="测试失败："+e.getMessage(); }
            finally { if(track!=null) { try { track.pause(); track.flush(); } finally { track.release(); } } testing=false; }
            String message=result; runOnUiThread(() -> testStatus.setText(message));
        },"silent-audio-test").start();
    }
}
