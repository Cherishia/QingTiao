package dev.local.qingtiao;

import java.util.ArrayDeque;

/** A fresh complete panel pattern allows one immediate touch, with bounded capture rate. */
public final class VisualReview {
    static final long MIN_PAIR_GAP=300,MAX_PAIR_GAP=1200;
    private static final long FRESH_MS=600;
    private static final long BILI_PRECHECK_MS=850;
    private static final long NOTICE_CAPTURE_RESERVE_MS=150;
    private static final long NOTICE_TOUCH_RESERVE_MS=100;
    public enum Action { NO_TARGET, READY, ALREADY_ATTEMPTED }
    private long lastRequest=-10000;
    private boolean attempted;
    private final ArrayDeque<Long> requests=new ArrayDeque<>();
    public static boolean currentFrame(long age,int frameWidth,int frameHeight,int width,int height) {
        return age>=0&&age<=FRESH_MS&&width>0&&height>0&&frameWidth==width&&frameHeight==height;
    }
    /** A verified tree supplies context only, never a coordinate or a second visual proof. */
    static final class Context {
        private final long checkedAt;
        private final int windowRevision,noticeRevision;
        Context(long checkedAt,int windowRevision){
            this(checkedAt,windowRevision,-1);
        }
        Context(long checkedAt,int windowRevision,int noticeRevision){
            this.checkedAt=checkedAt;
            this.windowRevision=windowRevision;
            this.noticeRevision=noticeRevision;
        }
        boolean current(long frameAt,long now,int revision){
            return current(frameAt,now,revision,FRESH_MS);
        }
        BiliContext bindPanel(long frameAt,long now,int revision,int layout,int x,int y,int labelX,int labelY){
            if(noticeRevision<0||noticeRevision!=layout||!current(frameAt,now,revision))return null;
            return new BiliContext(checkedAt,revision,layout,x,y,labelX,labelY);
        }
        boolean currentNotice(long frameAt,long now,int revision,int layoutRevision){
            // A complete, unchanged tree can cover both screenshots. Each screenshot has its own shorter freshness limit.
            return noticeRevision>=0&&noticeRevision==layoutRevision&&current(frameAt,now,revision,MAX_PAIR_GAP)
                &&now-frameAt<=FRESH_MS;
        }
        private boolean current(long frameAt,long now,int revision,long duration){
            return revision==windowRevision&&checkedAt<=frameAt&&frameAt<=now&&now-checkedAt<=duration;
        }
    }
    /** A recent tree check can only be applied to the same visually proved Bili ad anchors. */
    static final class BiliContext {
        private final Context window;
        private final int layoutRevision,x,y,labelX,labelY;
        BiliContext(long checkedAt,int windowRevision,int layoutRevision,int x,int y,int labelX,int labelY){
            window=new Context(checkedAt,windowRevision);
            this.layoutRevision=layoutRevision;this.x=x;this.y=y;this.labelX=labelX;this.labelY=labelY;
        }
        boolean current(long frameAt,long now,int windowRevision,int layoutRevision,int x,int y,int labelX,int labelY){
            return this.layoutRevision==layoutRevision&&window.current(frameAt,now,windowRevision)
                &&Math.abs(this.x-x)<=2&&Math.abs(this.y-y)<=2
                &&Math.abs(this.labelX-labelX)<=2&&Math.abs(this.labelY-labelY)<=2;
        }
    }
    public long requestDelay(long now){return requestDelay(now,false);}
    public long requestDelay(long now,boolean confirmingPair) {
        while(!requests.isEmpty()&&now-requests.peekFirst()>=60000)requests.removeFirst();
        long wait=Math.max(0,(confirmingPair?350:450)-(now-lastRequest));
        if(requests.size()>=60)wait=Math.max(wait,60000-(now-requests.peekFirst()));
        return wait;
    }
    public void requested(long now){lastRequest=now;requests.addLast(now);}
    long pairedRequestAt(long now,long firstFrame){
        return Math.max(firstFrame+MIN_PAIR_GAP,now+requestDelay(now,true));
    }
    long biliPrecheckDeadline(long now,long firstFrame){
        return Math.min(now+BILI_PRECHECK_MS,firstFrame+MAX_PAIR_GAP-NOTICE_CAPTURE_RESERVE_MS);
    }
    long biliNoticePrecheckDeadline(long now,long firstFrame,long countdownEnds){
        // The tree may finish after the earliest capture slot. Complete it before taking the fresh frame,
        // while leaving room for that frame inside the pair and countdown deadlines.
        return Math.min(biliPrecheckDeadline(now,firstFrame),countdownEnds-NOTICE_CAPTURE_RESERVE_MS);
    }
    static long biliNoticeActionDeadline(long frame,long countdownEnds){
        return Math.min(frame+FRESH_MS,countdownEnds)-NOTICE_TOUCH_RESERVE_MS;
    }
    long biliNoticeRefreshAt(long now,long lastFrame,long countdownEnds){
        long due=pairedRefreshAt(now,lastFrame);
        return due>=0&&due+NOTICE_CAPTURE_RESERVE_MS<countdownEnds?due:-1;
    }
    long pairedRefreshAt(long now,long lastFrame){
        if(lastFrame<0||now<lastFrame)return -1;
        long due=pairedRequestAt(now,lastFrame);
        // Leave time for the live-window check and screenshot acquisition.
        return due-lastFrame<=MAX_PAIR_GAP-120?due:-1;
    }
    // After a slow successful check, an expired pair can only trigger a new search.
    // Check for two free slots so the last minute-budget slot cannot start a stranded pair.
    long panelRestartAt(long now,long lastFrame,boolean sameWindow,boolean alreadyRetried){
        if(!sameWindow||alreadyRetried||lastFrame<0||now-lastFrame<=MAX_PAIR_GAP-120
            ||now-lastFrame>3500)return -1;
        long wait=requestDelay(now,true);
        return wait<=350&&requests.size()<=58?now+wait:-1;
    }
    static boolean awaitingPair(boolean pending,int window,int capturedWindow,long frame,long now){
        return pending&&window==capturedWindow&&frame>=0&&now>=frame&&now-frame<MAX_PAIR_GAP;
    }
    public Action observe(boolean found) {
        if(!found){clearScene();return Action.NO_TARGET;}
        if(attempted)return Action.ALREADY_ATTEMPTED;
        return Action.READY;
    }
    public void markAttempt(){attempted=true;}
    public void clearScene(){attempted=false;}
}
