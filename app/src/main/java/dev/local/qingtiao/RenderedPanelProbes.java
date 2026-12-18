package dev.local.qingtiao;

/** Tracks the Bili player notice schedule and the separate weak panel discovery allowance. */
final class RenderedPanelProbes {
    private static final long SPACING_MS=3500;
    static final long RECHECK_MS=45000;
    private static final int CONTROL_CHANGE=16;
    private static final long[] PAUSE_FRAMES={0,500,1000,1500,2000,2500,3000,3850};
    private static final long[] LATE_MEDIA_PANEL_FRAMES={4800,6100};
    private static final long[] AUDIO_HINT_FRAMES={0,800,1700};
    private static final long[] CARD_FRAMES={0,500,1000,1500,2000,2500,3050,3850,5150,6450,7750,9050};
    private static final long[] PAGE_FRAMES={0,700,1400,2100,2800,3850,5150,6450,7750};
    private static final long NOTICE_WINDOW=3000;
    private static final long PAUSE_WINDOW=4500,PANEL_GRACE_MS=700,CARD_WINDOW=9700;
    private static final long WINDOW_RECHECK_MS=150;
    private static final long PLAYER_READ_MS=1700;
    private static final int PLAYER_PREVIEW_LIMIT=3;
    private static final long PANEL_RENDER_RETRY_MS=500;
    enum State { READY, NO_CONTEXT, ATTEMPTED, COOLDOWN, STABLE, EXHAUSTED }
    enum PausePhase { NOTICE, NOTICE_OR_PANEL, PANEL }
    enum PauseSource {
        INLINE_CARD("播放器下方新卡片"), VIDEO_PAGE("视频详情页出现"), PLAYER_CLICK("播放器操作"),
        PLAYER_PAUSED("播放控件切换到暂停"), COUNTDOWN("广告倒计时"),
        MEDIA_STOPPED("媒体播放停止"), AUDIO_HINT("前台媒体停止，视频页面尚未确认"), NOTICE_FRAME("画面预告");
        final String label;
        PauseSource(String label){this.label=label;}
        boolean provisional(){return this==INLINE_CARD||this==VIDEO_PAGE;}
    }

    private int window=-1, lastCount=-1, remaining=2;
    private long nextAllowed,nextRecheck;
    private boolean attempted;
    private boolean sheetVisible,sheetPending,noticeAttempted,inlineCardVisible,videoPageVisible;
    private long lastSheetProbe=-10000,pauseAt=-1;
    private PauseSource pauseSource;
    private int pauseFrame=PAUSE_FRAMES.length;
    private boolean recheckedPauseSlot,panelRenderRetried;
    private long panelRenderRetryAt=-1;
    private int mediaPlayers=-1;
    private BiliPauseNotice.Playback playback=BiliPauseNotice.Playback.UNKNOWN;
    private long playerReadAt=-1;
    private int playerPreviewCount;
    private int playerPreviewsRemaining=PLAYER_PREVIEW_LIMIT;

    void window(int id){
        if(id==window)return;
        window=id;
        lastCount=-1;
        attempted=false;
        sheetVisible=sheetPending=noticeAttempted=inlineCardVisible=videoPageVisible=false;
        pauseAt=-1;
        pauseSource=null;
        pauseFrame=PAUSE_FRAMES.length;
        clearPauseRetry();
        mediaPlayers=-1;
        playback=BiliPauseNotice.Playback.UNKNOWN;
        playerReadAt=-1;
        playerPreviewCount=0;
        playerPreviewsRemaining=PLAYER_PREVIEW_LIMIT;
    }

    // Only a verified same-window disappearance can release the old one-shot
    // block. A new sheet still needs fresh visual proof before a touch.
    void panelGone(int id,long now){
        if(window!=id||!attempted)return;
        attempted=false;
        sheetVisible=sheetPending=false;
        lastCount=-1;
        nextAllowed=Math.max(nextAllowed,now+SPACING_MS);
        nextRecheck=nextAllowed;
        lastSheetProbe=now;
    }
    void observeSheet(boolean visible,long now){
        if(visible&&!sheetVisible&&now-lastSheetProbe>=SPACING_MS)sheetPending=true;
        if(!visible)sheetPending=false;
        sheetVisible=visible;
    }

    boolean freshSheet(){return sheetPending&&!attempted;}

    boolean observeInlineCard(boolean visible){
        boolean appeared=visible&&!inlineCardVisible;
        inlineCardVisible=visible;
        return appeared;
    }
    boolean observeVideoPage(boolean visible){
        boolean appeared=visible&&!videoPageVisible;
        videoPageVisible=visible;
        if(appeared)playerPreviewsRemaining=PLAYER_PREVIEW_LIMIT;
        return appeared;
    }

    boolean pauseCue(int windowId,long occurredAt,long now,PauseSource source){
        if(windowId<0||windowId!=window||occurredAt<=0||occurredAt>now||now-occurredAt>3200)return false;
        if(pauseAt>=0&&now-pauseAt<pauseWindow()){
            if(source==PauseSource.AUDIO_HINT)return false;
            // A tap can merely reveal the player controls. The subsequent audio stop
            // is a stronger cue and can replace that speculative anchor once.
            boolean mediaAfterTap=pauseSource==PauseSource.PLAYER_CLICK&&source==PauseSource.MEDIA_STOPPED
                &&occurredAt-pauseAt>=350&&!noticeAttempted&&!attempted;
            boolean confirmedNewPause=mediaAfterTap||source==PauseSource.PLAYER_PAUSED&&occurredAt-pauseAt>=350;
            boolean knownCountdownStart=source==PauseSource.PLAYER_PAUSED||source==PauseSource.COUNTDOWN;
            boolean lateNotice=source==PauseSource.NOTICE_FRAME&&lateNoticeWindow(occurredAt)&&!noticeAttempted&&!attempted;
            if(pauseSource!=PauseSource.AUDIO_HINT&&!confirmedNewPause&&!lateNotice&&(!pauseSource.provisional()||source.provisional()
                ||!knownCountdownStart&&occurredAt<=pauseAt||noticeAttempted||attempted))return false;
        }
        pauseAt=occurredAt;
        pauseSource=source;
        pauseFrame=0;
        clearPauseRetry();
        noticeAttempted=attempted=false;
        return true;
    }
    boolean playerPaused(int windowId,BiliPauseNotice.Playback current){
        if(window!=windowId||!current.known())return false;
        boolean paused=playback==BiliPauseNotice.Playback.PLAYING&&current==BiliPauseNotice.Playback.PAUSED;
        playback=current;
        return paused;
    }
    String pauseObservation(long now){return pauseSource.label+"，距起点="+(now-pauseAt)+"ms";}
    private long[] pauseFrames(){
        if(pauseSource==PauseSource.AUDIO_HINT)return AUDIO_HINT_FRAMES;
        if(pauseSource==PauseSource.VIDEO_PAGE)return PAGE_FRAMES;
        return pauseSource==PauseSource.INLINE_CARD?CARD_FRAMES:PAUSE_FRAMES;
    }
    private long pauseWindow(){return pauseSource!=null&&pauseSource.provisional()?CARD_WINDOW:PAUSE_WINDOW+PANEL_GRACE_MS;}
    private boolean lateNoticeWindow(long now){
        long age=now-pauseAt;
        return (pauseSource==PauseSource.MEDIA_STOPPED||pauseSource==PauseSource.PLAYER_CLICK)
            &&age>=NOTICE_WINDOW&&age<PAUSE_WINDOW;
    }
    boolean checksAdaptiveNotice(long now){
        long age=now-pauseAt;
        return !noticeAttempted&&(age<NOTICE_WINDOW||lateNoticeWindow(now)&&pauseFrame<pauseFrames().length)
            ||pauseSource!=null&&pauseSource.provisional()&&age>=PAUSE_WINDOW;
    }
    PausePhase pausePhase(long now){
        if(!checksAdaptiveNotice(now))return PausePhase.PANEL;
        return pauseSource!=null&&(pauseSource.provisional()||pauseSource==PauseSource.NOTICE_FRAME||lateNoticeWindow(now))
            ?PausePhase.NOTICE_OR_PANEL:PausePhase.NOTICE;
    }

    boolean reservesPauseFrame(int windowId,long now,long next,boolean forceTreeRead){
        if(pauseDue(windowId,next)<0)return false;
        // A verified detail page may be the only signal on a muted player. Do not
        // start another 500+ ms tree walk just before its scheduled early capture.
        if(!noticeAttempted&&next-pauseAt<NOTICE_WINDOW
            &&(!pauseSource.provisional()||pauseSource==PauseSource.VIDEO_PAGE&&next-now<=700))return true;
        // Leave time for the committed lower slot even when a content event asks for a full tree.
        return next-now<=380&&(!pauseSource.provisional()||!forceTreeRead&&checksAdaptiveNotice(next));
    }

    private long nextPauseSlot(){
        long[] slots=pauseFrames();
        if(pauseFrame<slots.length)return pauseAt+slots[pauseFrame];
        int late=pauseFrame-slots.length;
        if(pauseSource!=PauseSource.MEDIA_STOPPED||mediaPlayers>0||noticeAttempted||attempted||panelRenderRetried
            ||late>=LATE_MEDIA_PANEL_FRAMES.length)return -1;
        return pauseAt+LATE_MEDIA_PANEL_FRAMES[late];
    }
    long pauseDue(int windowId,long now){
        if(windowId!=window||pauseAt<0)return -1;
        long due=nextPauseSlot();
        long expiry=pauseSource==PauseSource.MEDIA_STOPPED&&pauseFrame>=PAUSE_FRAMES.length&&due>=0
            ?LATE_MEDIA_PANEL_FRAMES[LATE_MEDIA_PANEL_FRAMES.length-1]+PANEL_GRACE_MS:pauseWindow();
        if(now-pauseAt>=expiry)return -1;
        if(panelRenderRetryAt<0)return due;
        return due<0?panelRenderRetryAt:Math.min(due,panelRenderRetryAt);
    }

    boolean retryRenderingPanel(int windowId,long frameAt,long now){
        if(windowId!=window||pauseAt<0||frameAt<pauseAt+NOTICE_WINDOW||frameAt>now
            ||panelRenderRetried||attempted||pauseSource.provisional())return false;
        long retry=now+PANEL_RENDER_RETRY_MS,due=pauseDue(windowId,now);
        if(retry>=pauseAt+pauseWindow()||due>=0&&due<=retry)return false;
        panelRenderRetryAt=retry;
        panelRenderRetried=true;
        return true;
    }

    private void clearPauseRetry(){
        recheckedPauseSlot=panelRenderRetried=false;
        panelRenderRetryAt=-1;
    }

    boolean pausePending(long now){return pauseDue(window,now)>=0;}

    void watchUnlabelledPlayer(boolean eligible,long now){
        if(!eligible||playerPreviewsRemaining==0)playerReadAt=-1;
        else if(playerReadAt<0)playerReadAt=now;
    }

    long playerReadAt(int windowId,long now){
        if(windowId!=window||windowId<0||playerReadAt<0)return -1;
        if(noticeAttempted&&pauseAt>=0&&now-pauseAt<PAUSE_WINDOW)return -1;
        return pausePending(now)&&!pauseSource.provisional()?-1:playerReadAt;
    }

    void biliFrameRequested(int windowId,long now,boolean preview){
        if(windowId!=window||playerReadAt<0)return;
        playerReadAt=now+PLAYER_READ_MS;
        if(preview){
            playerPreviewCount++;
            if(--playerPreviewsRemaining==0)playerReadAt=-1;
        }
    }
    int playerPreviewCount(){return playerPreviewCount;}

    long pauseReadAt(long now,long captureDelay){
        long due=pauseDue(window,now);
        if(due<0)return -1;
        long at=Math.max(due,now+captureDelay);
        return pausePending(at)?at:-1;
    }

    long recoverPauseRead(long now,long captureDelay){
        // A scan may return before reaching the frame reader if the active root is transiently ambiguous.
        if(!pausePending(now)||pauseDue(window,now)>now)return pauseReadAt(now,captureDelay);
        long delay=Math.max(WINDOW_RECHECK_MS,captureDelay);
        if(recheckedPauseSlot)pauseRequested(now);
        else recheckedPauseSlot=true;
        return pauseReadAt(now,delay);
    }

    void pauseRequested(long now){
        // If the event arrived late, spend one frame instead of replaying expired slots.
        int before=pauseFrame;
        long due;
        while((due=nextPauseSlot())>=0&&due<=now)pauseFrame++;
        if(pauseSource==PauseSource.MEDIA_STOPPED&&pauseFrame>=PAUSE_FRAMES.length&&due>now&&due-now<PANEL_RENDER_RETRY_MS)
            pauseFrame++;
        boolean renderedRetryDue=panelRenderRetryAt>=0&&now>=panelRenderRetryAt;
        if(renderedRetryDue)panelRenderRetryAt=-1;
        if(pauseFrame!=before||renderedRetryDue)recheckedPauseSlot=false;
    }

    boolean noticeAttempted(){return noticeAttempted;}
    long noticeDeadline(int windowId){
        return windowId==window&&pauseAt>=0&&!noticeAttempted?pauseAt+NOTICE_WINDOW:-1;
    }
    boolean canRefreshNotice(int windowId,long now){
        return now>=pauseAt&&now<noticeDeadline(windowId);
    }
    void observeNoticeGone(long now){
        if(pauseAt>=0&&now-pauseAt>=PAUSE_WINDOW)noticeAttempted=false;
    }
    void markNoticeAttempt(){
        noticeAttempted=true;
        if(pauseSource!=null&&pauseSource.provisional())pauseSource=PauseSource.NOTICE_FRAME;
        while(pauseFrame<PAUSE_FRAMES.length&&PAUSE_FRAMES[pauseFrame]<NOTICE_WINDOW)pauseFrame++;
    }
    void finishPause(){pauseFrame=CARD_FRAMES.length;panelRenderRetryAt=-1;}
    boolean mediaStopped(int count){
        boolean stopped=count==0&&mediaPlayers>0;
        mediaPlayers=count;
        return stopped;
    }
    PauseSource mediaCue(int count){
        if(!mediaStopped(count))return null;
        return videoPageVisible?PauseSource.MEDIA_STOPPED:PauseSource.AUDIO_HINT;
    }

    boolean ready(int visible,long now){
        return state(visible,now,false)==State.READY;
    }

    void requested(int visible,long now){
        requested(visible,now,false);
    }

    State state(int visible,long now,boolean allowRecheck){
        if(visible<=0)return State.NO_CONTEXT;
        if(attempted)return State.ATTEMPTED;
        if(sheetPending)return State.READY;
        if(now<nextAllowed)return State.COOLDOWN;
        // Additional Bili probes are allowed on an existing scan, never scheduled by this cooldown.
        if(allowRecheck&&now>=nextRecheck)return State.READY;
        if(remaining==0)return allowRecheck?State.COOLDOWN:State.EXHAUSTED;
        return lastCount<0||Math.abs(lastCount-visible)>=CONTROL_CHANGE?State.READY:State.STABLE;
    }

    void requested(int visible,long now,boolean allowRecheck){
        if(state(visible,now,allowRecheck)!=State.READY)return;
        if(sheetPending){sheetPending=false;lastSheetProbe=now;}
        lastCount=visible;
        if(remaining>0)remaining--;
        nextAllowed=now+SPACING_MS;
        nextRecheck=now+RECHECK_MS;
    }

    boolean attempted(){return attempted;}
    void markAttempt(){attempted=true;finishPause();}

    void reset(){
        window(-1);
        remaining=2;
        nextAllowed=nextRecheck=0;
        lastSheetProbe=-10000;
    }
}
