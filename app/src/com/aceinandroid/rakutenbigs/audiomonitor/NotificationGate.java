package com.aceinandroid.rakutenbigs.audiomonitor;

/** Pure decision table; Android permission/UI handling is in NoticeAccess. */
final class NotificationGate {
    enum State { READY, RUNTIME_PERMISSION, APP_BLOCKED, CHANNEL_BLOCKED }
    static State state(int sdk,boolean runtime,boolean app,boolean channel) {
        if(sdk>=33&&!runtime) return State.RUNTIME_PERMISSION;
        if(!app) return State.APP_BLOCKED;
        if(!channel) return State.CHANNEL_BLOCKED;
        return State.READY;
    }
}
