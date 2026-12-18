package dev.local.qingtiao;

/** Short visual discovery allowance for a panel, with an optional late-loading check. */
public final class PanelProbeBudget {
    private static final long PERIOD=2500, RETRY=500, REARM=2500;
    private final long lateDelay;
    private int window=-1,left;
    private long until=-1,lastStart=-10000,lastRequest=-10000,missingSince=-1;
    private boolean outcomeRetried;
    private boolean gone=true,attempted,deferredEvidence,lateAvailable;

    public PanelProbeBudget(){this(0);}
    PanelProbeBudget(long lateDelay){this.lateDelay=lateDelay;}

    public boolean observe(int windowId,boolean evidence,boolean scoped,long now){
        boolean disappeared=false;
        if(windowId<0)return false;
        if(windowId!=window){disappeared=!gone||attempted;window=windowId;outcomeRetried=false;left=0;gone=true;attempted=deferredEvidence=lateAvailable=false;missingSince=-1;}
        if(!evidence){
            left=0;deferredEvidence=lateAvailable=false;
            if(attempted){
                if(missingSince<0||now<missingSince)missingSince=now;
                if(now-missingSince<180)return disappeared;
            }
            disappeared|=!gone||attempted;gone=true;attempted=false;outcomeRetried=false;missingSince=-1;return disappeared;
        }
        missingSince=-1;
        // Height, creative and CTA can change while animating. They do not refill discovery.
        if(gone&&now-lastStart>=REARM){
            gone=false;left=attempted?0:scoped?3:2;lastStart=now;until=now+PERIOD;lastRequest=-10000;
            lateAvailable=!attempted&&lateDelay>0;
        }
        deferredEvidence=gone&&!attempted;
        return disappeared;
    }
    /** One fresh tree read can close an observed absence or re-evaluate positive evidence at cooldown end. */
    long treeDelay(int windowId,long now){
        if(windowId!=window)return -1;
        if(attempted&&missingSince>=0)return Math.max(0,missingSince+180-now);
        return deferredEvidence?Math.max(0,lastStart+REARM-now):-1;
    }
    public long delay(int windowId,long now){
        if(windowId!=window||gone||now<lastStart)return -1;
        long early=earlyDelay(now);
        if(early>=0)return early;
        long due=lastStart+lateDelay;
        return lateAvailable&&now<due+PERIOD?Math.max(0,due-now):-1;
    }
    private long earlyDelay(long now){
        long wait=Math.max(0,lastRequest+RETRY-now);
        return left>0&&now+wait<until?wait:-1;
    }
    public void requested(int windowId,long now){
        if(delay(windowId,now)!=0)return;
        if(earlyDelay(now)==0){lastRequest=now;left--;}
        else lateAvailable=false;
    }
    public void attempted(int windowId){if(windowId==window){left=0;attempted=true;deferredEvidence=lateAvailable=false;}}
    /** One new discovery after the gesture and animation settle. Never reuse a click point. */
    boolean retryVisible(int windowId,long now){
        if(!attemptedIn(windowId)||gone||outcomeRetried)return false;
        outcomeRetried=true;attempted=false;left=1;lateAvailable=false;
        lastRequest=now+1600-RETRY;until=now+1600+PERIOD;
        return true;
    }
    public boolean attemptedIn(int windowId){return windowId==window&&attempted;}
    public void reset(){outcomeRetried=false;window=-1;left=0;gone=true;attempted=deferredEvidence=lateAvailable=false;until=missingSince=-1;lastStart=lastRequest=-10000;}
}
