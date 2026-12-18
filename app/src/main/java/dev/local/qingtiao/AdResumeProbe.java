package dev.local.qingtiao;

import java.util.LinkedHashMap;

/** One covered-window observation and one fresh discovery opportunity on return. */
final class AdResumeProbe {
    private static final long RETURN_MS=20000;
    private static final int MAX_PENDING=3;

    static final class Interruption {
        final String owner;
        final int window,display,width,height;
        private final long started;
        private boolean coveredRequested,adObserved;
        Interruption(String owner,int window,int display,int width,int height,long started){
            this.owner=owner;this.window=window;this.display=display;this.width=width;this.height=height;this.started=started;
        }
        boolean current(long now){return now>=started&&now-started<RETURN_MS;}
        boolean sameWindow(int window,int display,int width,int height){
            return this.window==window&&this.display==display&&this.width==width&&this.height==height;
        }
    }

    private final LinkedHashMap<String,Interruption> pending=new LinkedHashMap<>();

    void leave(String owner,int window,int display,int width,int height,long now){
        if(owner.isEmpty()||window<0||display<0||width<=0||height<=0)return;
        Interruption previous=pending.get(owner);
        if(previous!=null&&previous.sameWindow(window,display,width,height))return;
        pending.remove(owner);
        pending.put(owner,new Interruption(owner,window,display,width,height,now));
        if(pending.size()>MAX_PENDING)pending.remove(pending.keySet().iterator().next());
    }

    Interruption forCoveredWindow(String owner,long now){
        Interruption interruption=pending.get(owner);
        return interruption!=null&&interruption.current(now)&&!interruption.coveredRequested?interruption:null;
    }

    boolean active(String owner,long now){
        Interruption interruption=pending.get(owner);
        return interruption!=null&&interruption.current(now);
    }

    void requested(Interruption interruption){if(pending.get(interruption.owner)==interruption)interruption.coveredRequested=true;}
    void adObserved(Interruption interruption,long now){
        if(pending.get(interruption.owner)==interruption&&interruption.current(now)&&interruption.coveredRequested)
            interruption.adObserved=true;
    }

    boolean returning(String owner,int window,int display,int width,int height,long now){
        Interruption interruption=pending.get(owner);
        if(interruption==null)return false;
        if(interruption.current(now)&&interruption.sameWindow(window,display,width,height))return true;
        pending.remove(owner);return false;
    }

    boolean consume(String owner){
        Interruption interruption=pending.remove(owner);
        return interruption!=null&&interruption.adObserved;
    }

    void clear(){pending.clear();}
}
