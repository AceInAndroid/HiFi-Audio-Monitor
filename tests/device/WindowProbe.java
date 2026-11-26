package com.aceinandroid.rakutenbigs.audiomonitor.qa;
import android.app.*;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.*;
import android.graphics.Rect;
import android.os.Bundle;
/** Test-only instrumentation: inspect all visible windows, including non-focusable overlay. */
public final class WindowProbe extends Instrumentation {
    Bundle arguments; boolean acted;
    public void onCreate(Bundle arguments) { super.onCreate(arguments); this.arguments=arguments; start(); }
    public void onStart() {
        UiAutomation ui=getUiAutomation(); AccessibilityServiceInfo info=ui.getServiceInfo();
        info.flags|=AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS; ui.setServiceInfo(info);
        android.os.SystemClock.sleep(350);
        StringBuilder b=new StringBuilder();
        if(arguments!=null&&arguments.containsKey("action")) {
            for(AccessibilityWindowInfo w:ui.getWindows()) {AccessibilityNodeInfo root=w.getRoot();if(root!=null){if(!"scroll".equals(arguments.getString("action"))||w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION)act(root,b);root.recycle();}w.recycle();}
            android.os.SystemClock.sleep(500);
            if(!acted)b.append("ACTION: target not found\n");
        }
        for(AccessibilityWindowInfo w:ui.getWindows()) {
            Rect r=new Rect(); w.getBoundsInScreen(r); b.append("WINDOW ").append(w.getType()).append(" ").append(r.toShortString()).append('\n');
            AccessibilityNodeInfo n=w.getRoot(); if(n!=null) { append(n,b); n.recycle(); } w.recycle();
        }
        Bundle result=new Bundle(); result.putString("stream",b.toString()); finish(-1,result);
    }
    void act(AccessibilityNodeInfo n,StringBuilder b) {
        if(acted)return;
        String selector=arguments.getString("selector","");
        Rect bounds=new Rect();n.getBoundsInScreen(bounds);
        boolean match=selector.contentEquals(n.getContentDescription()==null?"":n.getContentDescription())||selector.contentEquals(n.getText()==null?"":n.getText());
        boolean scroll="scroll".equals(arguments.getString("action"));
        if(((scroll&&n.isScrollable()&&"android.widget.ScrollView".contentEquals(n.getClassName()))||(!scroll&&match))&&n.isVisibleToUser()&&!bounds.isEmpty()) {
            Bundle args=new Bundle();
            boolean text="text".equals(arguments.getString("action"));
            if(text) args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,arguments.getString("value",""));
            else args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,Float.parseFloat(arguments.getString("value","0")));
            boolean progress="progress".equals(arguments.getString("action"));
            AccessibilityNodeInfo target=AccessibilityNodeInfo.obtain(n);
            if(!progress&&!text&&!scroll) while(!target.isClickable()) {AccessibilityNodeInfo parent=target.getParent();if(parent==null)break;target.recycle();target=parent;}
            boolean result=target.performAction(scroll?("-1".equals(arguments.getString("value"))?AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD:AccessibilityNodeInfo.ACTION_SCROLL_FORWARD):text?AccessibilityNodeInfo.ACTION_SET_TEXT:progress?AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId():AccessibilityNodeInfo.ACTION_CLICK,args);target.recycle();
            b.append("ACTION: ").append(selector).append(" result=").append(result).append('\n');acted=true;return;
        }
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null){act(c,b);c.recycle();}}
    }
    void append(AccessibilityNodeInfo n,StringBuilder b) {
        Rect r=new Rect(); n.getBoundsInScreen(r);
        if(n.getText()!=null||n.getContentDescription()!=null) b.append(n.getText()).append(" | ").append(n.getContentDescription()).append(" | ").append(r.toShortString()).append('\n');
        for(int i=0;i<n.getChildCount();i++) { AccessibilityNodeInfo c=n.getChild(i); if(c!=null) { append(c,b); c.recycle(); } }
    }
}
