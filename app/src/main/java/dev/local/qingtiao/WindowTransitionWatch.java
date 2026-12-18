package dev.local.qingtiao;
/** Suspends pending review briefly when a window first reports a different owner, without permitting any old-target action. */
public final class WindowTransitionWatch {
    private long since=-1;
    private boolean overlay;
    public boolean defer(boolean pending,boolean confirmed,String expected,String observed,long now) {
        return defer(pending,confirmed,expected,observed,now,false);
    }
    boolean defer(boolean pending,boolean confirmed,String expected,String observed,long now,boolean resumePlanned) {
        boolean transientOverlay=resumePlanned&&expected!=null&&!expected.isEmpty()&&!expected.equals(observed)&&systemOverlay(observed);
        if(transientOverlay){
            overlay=deferUntil(1500,now);
            return overlay;
        }
        overlay=false;
        if(!pending||expected==null||expected.isEmpty()||expected.equals(observed)){reset();return false;}
        return deferUntil(confirmed?350:1500,now);
    }
    static boolean systemOverlay(String owner){
        return "com.android.systemui".equals(owner)||"com.miui.screenshot".equals(owner);
    }
    private boolean deferUntil(long limit,long now){
        if(since<0)since=now;
        return now>=since&&now-since<limit;
    }
    boolean overlay(){return overlay;}
    public void reset(){since=-1;overlay=false;}
}
