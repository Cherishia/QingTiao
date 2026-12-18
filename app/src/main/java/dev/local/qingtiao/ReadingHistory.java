package dev.local.qingtiao;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.nio.charset.StandardCharsets;

/** Bounded diagnostic pages, including zero matches; never stores screenshots or page body text. */
public final class ReadingHistory {
    private static final java.util.regex.Pattern PACKAGE=java.util.regex.Pattern.compile("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+");
    static boolean isTransientUi(String pkg){
        return pkg!=null&&(pkg.equals("dev.local.qingtiao")||pkg.equals("com.miui.screenshot")||pkg.endsWith(".systemui"));
    }
    public static final class Entry {
        public final String pkg,report;
        Entry(String pkg,String report){this.pkg=pkg;this.report=report;}
    }
    private final ArrayList<Entry> entries=new ArrayList<>();
    // A window event can be the only signal before another app replaces the root. It
    // identifies a possible app, never an actionable window or a successful scan.
    private static final String WINDOW_ONLY="窗口消息：";
    static boolean windowOnly(String report){return report!=null&&report.startsWith(WINDOW_ONLY);}
    private Entry awaiting;
    synchronized boolean awaiting(Entry token){return token!=null&&token==awaiting;}
    static boolean recordSignal(String pkg){
        // MIUI also sends launcher assistant events over other apps. Wait for its verified root.
        return pkg!=null&&!isTransientUi(pkg)&&!"com.miui.personalassistant".equals(pkg);
    }
    synchronized Entry window(String pkg,int id,String version,long wallTime){
        if(pkg==null||isTransientUi(pkg)||!PACKAGE.matcher(pkg).matches())return null;
        Entry previous=null;
        for(Entry e:entries)if(e.pkg.equals(pkg)){previous=e;break;}
        if(previous!=null&&previous==entries.get(0)){
            String key=windowOnly(previous.report)?"\n事件窗口ID=":"\n当前窗口ID=";
            if(previous.report.contains(key+id+"\n"))return null;
        }
        String time=new java.text.SimpleDateFormat("MM-dd HH:mm:ss",java.util.Locale.CHINA).format(new java.util.Date(wallTime));
        // Do not discard the last real scan when an overlay or fast app switch
        // only delivers a new window event. Preserve its original timestamp.
        String prior="";
        if(previous!=null){
            int start=previous.report.indexOf("采样：");
            if(start>=0)prior="\n\n上次完整记录（早于本次窗口消息）\n"+previous.report.substring(start);
        }
        note(pkg,WINDOW_ONLY+time+"\n采样服务版本："+version+"\n应用："+pkg+"\n事件窗口ID="+id
            +"\n结果：收到窗口消息，暂无本次识别结果"+prior);
        awaiting=entries.get(0);
        return awaiting;
    }
    public synchronized void note(String pkg,String report) {
        if(pkg==null||isTransientUi(pkg)||!PACKAGE.matcher(pkg).matches()||report==null||report.isEmpty())return;
        if(awaiting!=null&&awaiting.pkg.equals(pkg))awaiting=null;
        for(int i=entries.size()-1;i>=0;i--)if(entries.get(i).pkg.equals(pkg))entries.remove(i);
        entries.add(0,new Entry(pkg,report.substring(0,Math.min(8000,report.length()))));
        while(entries.size()>8)entries.remove(entries.size()-1);
    }
    public synchronized List<Entry> entries(){return Collections.unmodifiableList(new ArrayList<>(entries));}
    public synchronized String encode() {
        StringBuilder out=new StringBuilder();
        for(Entry e:entries)out.append(b64(e.pkg)).append(':').append(b64(e.report)).append('\n');
        return out.toString();
    }
    public static ReadingHistory decode(String text) {
        ReadingHistory history=new ReadingHistory();
        if(text==null||text.length()>400000)return history;
        String[] lines=text.split("\n");
        for(int i=Math.min(8,lines.length)-1;i>=0;i--)try {
            int at=lines[i].indexOf(':');if(at<0)continue;
            history.note(un64(lines[i].substring(0,at)),un64(lines[i].substring(at+1)));
        } catch(IllegalArgumentException ignored){}
        return history;
    }
    private static String b64(String s){return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    private static String un64(String s){return new String(Base64.getDecoder().decode(s),StandardCharsets.UTF_8);}
}
