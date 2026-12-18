package dev.local.qingtiao;

public final class StartupDiagnosticsTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args) {
        StartupProbe probe=new StartupProbe();probe.reset(1000);
        check(probe.delay(1000)==0,"first launch probe immediate");probe.requested(1000);
        check(probe.delay(1100)==600,"ordinary page probes are spread out");
        check(probe.delay(1700)==0,"second planned probe");probe.requested(1700);
        check(probe.delay(1750)==1250,"wait for later loading opportunity");
        probe.requested(3000);probe.requested(6000);
        check(probe.delay(6100)>0,"four probes do not end late recognition");
        check(probe.active(16000)&&probe.delay(16000)==0,"late startup remains inspectable");
        probe.requested(16000);check(probe.delay(17000)==6000,"last probe reserved for late loading");
        probe.requested(23000);check(probe.count()==6&&probe.delay(24000)<0,"six no-evidence captures per entry");
        probe.window(10,24000);probe.window(11,25000);check(probe.delay(25000)==0,"new window still grants an urgent opportunity");probe.requested(25000);
        probe.window(12,26000);probe.requested(26000);check(probe.count()==8,"at most two extra window captures");
        probe.window(13,27000);check(probe.delay(27000)<0,"window churn cannot make captures unlimited");
        probe.reset(20000);check(probe.count()==0&&probe.delay(20000)==0,"new app restarts bounded schedule");
        check(!probe.active(19999)&&probe.delay(19999)<0,"negative age denied");
        check(probe.active(40000),"startup can still inspect past twenty seconds");
        check(!probe.active(50000)&&probe.delay(50000)<0,"thirty-second deadline preserved");
        probe.reset(1000);probe.window(10,1000);probe.requested(1000);probe.requested(1700);
        probe.window(11,1750);check(probe.delay(1750)==400,"new window respects capture spacing");
        check(probe.delay(2150)==0,"window preempts later plan");probe.requested(2150);
        check(probe.count()==3&&probe.delay(2151)==849,"extra capture preserves later planned opportunity");
        probe.window(12,2200);probe.requested(2600);check(probe.count()==4,"second extra remains bounded");
        probe.window(14,32000);check(!probe.active(32000)&&probe.delay(32000)<0,"windows never restart deadline");
        probe.reset(1000);
        probe.requested(1000);probe.requested(1700);probe.requested(3000);probe.requested(6000);
        check(probe.delay(9500)==2500,"the weak startup plan waits for the next ordinary slot");
        probe.skipLabel(9500);
        check(probe.delay(9500)==0,"a live skip label advances an available slot");
        probe.requested(9500);probe.skipLabel(9700);
        check(probe.count()==5&&probe.delay(10000)==13000,"repeated label events cannot expand the capture budget");
        DelayedAdWatch delayed=new DelayedAdWatch();
        check(DelayedAdWatch.active("com.jiaohua_browser",false),"verified JM can wait for user-selected route beyond startup");
        check(!DelayedAdWatch.active("other.app",false)&&!DelayedAdWatch.active("com.jiaohua_browser",true),"no generic late monitoring or repeated final close");
        delayed.requested(40000);check(delayed.delay(41000)==1000,"manual route wait uses a slow probe rate");
        check(delayed.delay(120000)==0&&DelayedAdWatch.active("com.jiaohua_browser",false),"taking over a minute to select route does not expire later ad detection");
        delayed.reset();check(delayed.delay(120001)==0,"foreground reset releases old delayed probe schedule");
        ReadingHistory history=new ReadingHistory();String zero="采样：00:00:01\n应用：demo.jm\n广告标识=0，候选=0\n结果：画面读取错误6";
        history.note("demo.jm",zero);history.note("demo.pica","采样：00:00:02\n应用：demo.pica\n控件=120\n结果：未匹配字形");
        check(history.entries().size()==2,"unidentified pages remain available by app");
        check(history.entries().get(0).pkg.equals("demo.pica"),"most recent app first");
        history.note("demo.jm",zero+"\n重读");
        check(history.entries().size()==2&&history.entries().get(0).pkg.equals("demo.jm"),"same app updates and moves to top");
        ReadingHistory restored=ReadingHistory.decode(history.encode());
        check(restored.entries().size()==2&&restored.entries().get(0).report.endsWith("重读"),"restart retains failures and Chinese text");
        check(restored.entries().get(1).pkg.equals("demo.pica"),"restart preserves order");
        StringBuilder oldOverlayReports=new StringBuilder();
        java.util.Base64.Encoder encoder=java.util.Base64.getEncoder();
        String oldOverlay=encoder.encodeToString("旧版浮层记录".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for(String pkg:new String[]{"com.miui.screenshot","com.android.systemui","dev.local.qingtiao"}){
            history.note(pkg,"画面处理失败");
            oldOverlayReports.append(encoder.encodeToString(pkg.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .append(':').append(oldOverlay).append('\n');
        }
        check(history.entries().size()==2&&history.entries().get(0).pkg.equals("demo.jm"),
            "diagnostic and system overlays cannot replace the latest monitored app");
        ReadingHistory migrated=ReadingHistory.decode(oldOverlayReports+history.encode());
        check(migrated.entries().size()==2&&migrated.entries().get(0).pkg.equals("demo.jm"),
            "persisted overlay reports from older builds are filtered without dropping real reads");
        history.note("bad\npackage","malformed");check(history.entries().size()==2,"invalid package cannot corrupt history format");
        history.note("demo.empty","");check(history.entries().size()==2,"empty report ignored");
        for(int i=0;i<12;i++)history.note("demo.app"+i,"候选=0");
        check(history.entries().size()==8&&history.entries().get(0).pkg.equals("demo.app11")&&history.entries().get(7).pkg.equals("demo.app4"),"old entries evicted at eight apps");
        check(ReadingHistory.decode("corrupt:%%%\n").entries().isEmpty(),"bad saved data is tolerated");
        StringBuilder longText=new StringBuilder();for(int i=0;i<9000;i++)longText.append('字');
        for(int i=0;i<8;i++)history.note("demo.app"+i,longText.toString());
        restored=ReadingHistory.decode(history.encode());
        check(restored.entries().size()==8&&restored.entries().get(0).report.length()==8000,"maximum-sized Chinese history round trips and stays bounded");
        ReadingHistory seen=new ReadingHistory();
        seen.window("com.picacomic.fregata",43,"test",1000);
        seen.window("com.miui.screenshot",44,"test",2000);
        seen.window("dev.local.qingtiao",45,"test",3000);
        check(ReadingHistory.windowOnly(ReadingHistory.decode(seen.encode()).entries().get(0).report),"window survives a missing tree");
        seen.note("com.picacomic.fregata","采样：12-16 01:38:00\n当前窗口ID=43\n结果：completed");
        seen.window("com.picacomic.fregata",43,"test",4000);
        check(seen.entries().size()==1&&seen.entries().get(0).report.endsWith("completed"),"same app window preserves detailed scan");
        seen.window("demo.next",46,"test",5000);
        check(seen.entries().size()==2&&seen.entries().get(1).pkg.equals("com.picacomic.fregata"),"quick switch retains earlier app");
        check(!ReadingHistory.recordSignal("com.miui.personalassistant")&&ReadingHistory.recordSignal("tv.danmaku.bili"),"assistant notification needs root proof");
        ReadingHistory.Entry open=seen.window("tv.danmaku.bili",6593,"test",6000);
        check(seen.awaiting(open),"unread event may request a bounded scan");
        seen.note("tv.danmaku.bili","采样：12-16 03:08:18\n应用：tv.danmaku.bili\n当前窗口ID=6593\n结果：面板已识别");
        check(!seen.awaiting(open),"scan cancels retry");
        seen.window("demo.other",7,"test",7000);
        ReadingHistory.Entry back=seen.window("tv.danmaku.bili",6593,"test",8000);
        check(ReadingHistory.windowOnly(back.report)&&back.report.contains("上次完整记录")&&back.report.endsWith("面板已识别"),"return retains previous scan separately");
        check(seen.window("tv.danmaku.bili",6593,"test",8050)==null,"duplicate window coalesced");
        seen.window("demo.new",8,"test",9000);
        check(!seen.awaiting(back),"new owner cancels pending retry");
        System.out.println("PASS: "+checks+" startup and recording checks");
    }
}
