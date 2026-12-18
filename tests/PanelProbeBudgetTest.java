package dev.local.qingtiao;

import dev.local.qingtiao.RenderedPanelProbes.PauseSource;

public final class PanelProbeBudgetTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        PanelProbeBudget wiki=new PanelProbeBudget(5000);
        wiki.observe(729,true,false,0);wiki.attempted(729);
        check(!wiki.retryVisible(730,400)&&wiki.retryVisible(729,400),"visible banner only in original window");
        check(wiki.delay(729,400)==1600&&wiki.delay(729,2000)==0,"wait for animation and click cooldown");
        wiki.requested(729,2000);wiki.attempted(729);
        check(!wiki.retryVisible(729,2400)&&wiki.delay(729,4000)<0,"no repeating taps");
        PanelProbeBudget p=new PanelProbeBudget();
        p.observe(4,false,false,1000);check(p.delay(4,1000)<0,"ordinary paused video has no capture allowance");
        p.observe(4,true,true,1100);check(p.delay(4,1100)==0,"fresh scoped panel gets an immediate opportunity");
        for(int i=0;i<3;i++){long t=1100+500L*i;check(p.delay(4,t)==0,"scoped capture available");p.requested(4,t);check(p.delay(4,t)==(i<2?500:-1),"delay or exhausted allowance");}
        for(long t=2200;t<10000;t+=100)p.observe(4,true,true,t);
        check(p.delay(4,10000)<0,"unchanged panel cannot roll over the lease");
        check(p.treeDelay(4,10000)<0,"an exhausted unchanged panel schedules no tree scan");
        p.observe(4,false,false,10100);p.observe(4,true,true,10200);check(p.delay(4,10200)==0,"new appearance at same bounds may be examined");
        p.requested(4,10200);p.observe(4,true,false,10300);check(p.delay(4,10300)==400,"layout churn does not refill or reset the existing lease");
        p.observe(5,true,false,10500);check(p.delay(5,10500)<0&&p.delay(4,10500)<0,"windownumber churn shares cooldown and clears old work");
        check(p.treeDelay(5,10500)==2200&&p.treeDelay(4,10500)<0,"fresh evidence schedules one cooldown recheck for its own window");
        p.observe(5,true,false,12800);check(p.delay(5,12800)==0,"fresh weak context receives a bounded opportunity after cooldown");
        check(p.treeDelay(5,12800)<0,"arming the allowance consumes the deferred wake");
        p.requested(5,12800);p.requested(5,13300);check(p.delay(5,14000)<0,"weak evidence gets no third discovery screenshot");
        p.observe(4,false,false,15000);p.observe(4,true,true,15500);check(p.delay(4,18000)<0,"unused opportunities expire");
        p.observe(4,false,false,18100);p.observe(4,true,true,18200);p.attempted(4);check(p.delay(4,18200)<0,"after action only the separate bounded review is possible");
        p.observe(4,true,true,19000);check(p.delay(4,19000)<0&&p.attemptedIn(4),"panel movement does not repeat the attempt or switch to a second native action");
        check(!p.observe(4,false,false,19010)&&p.attemptedIn(4),"one animation miss does not erase an attempt");
        check(p.treeDelay(4,19010)==180&&p.treeDelay(5,19010)<0,"a first miss requests one same-window tree confirmation");
        p.observe(4,true,true,19060);check(p.treeDelay(4,19060)<0,"an animation reappearance cancels the tree wake");
        check(!p.observe(4,false,false,19210),"reappearance ends the consecutive disappearance observation");
        check(p.treeDelay(4,19400)==0,"fresh absence must be read once at the deadline");
        check(p.observe(4,false,false,19400)&&!p.attemptedIn(4),"fresh meaningful disappearance clears the attempted block");
        check(p.treeDelay(4,19400)<0,"confirmed disappearance does not renew the timer");
        p.observe(4,true,true,19420);
        check(p.delay(4,19420)<0&&p.treeDelay(4,19420)==1280,"new same-window evidence keeps the prior cooldown");
        p.observe(4,true,true,20700);check(p.delay(4,20700)==0,"the next same-window advertisement re-arms independently at cooldown end");
        p.reset();check(p.delay(4,20700)<0&&p.treeDelay(4,20700)<0,"environment reset clears old scene");
        RenderedPanelProbes rendered=new RenderedPanelProbes();rendered.window(27725);
        check(rendered.ready(88,1100),"mixed renderer scene can take one event-driven discovery frame");
        rendered.requested(88,1100);
        check(!rendered.ready(206,4500),"count changes still share the minimum spacing");
        check(!rendered.ready(95,6000),"ordinary updates in a stable mixed tree do not capture again");
        check(rendered.ready(126,6000),"a material scene change can use the second slot");
        rendered.requested(126,6000);rendered.window(27729);
        check(!rendered.ready(88,10000),"a window change does not refill the visit budget");
        check(rendered.state(133,10000,true)==RenderedPanelProbes.State.COOLDOWN,"late panel budget still limits rapid captures");
        check(rendered.state(133,51000,true)==RenderedPanelProbes.State.READY,"a later Bili scan can retry after the cooldown");
        rendered.requested(133,51000,true);
        check(rendered.state(133,96000,true)==RenderedPanelProbes.State.READY,"stable node count does not block a later ad indefinitely");
        rendered.requested(133,96000,true);
        check(rendered.state(133,96001,true)==RenderedPanelProbes.State.COOLDOWN,"only one frame is renewed on the late path");
        check(rendered.state(0,141000,true)==RenderedPanelProbes.State.NO_CONTEXT,"elapsed time alone cannot activate ordinary pages");
        check(!rendered.ready(133,141000),"generic apps do not get the late Bili allowance");
        rendered.markAttempt();
        check(rendered.state(133,400000,true)==RenderedPanelProbes.State.ATTEMPTED,"elapsed time alone cannot repeat a touch in the same window");

        // Two earlier frames at 01:02:53 and 01:04:11; later sample at 01:10:04.
        rendered.reset();rendered.window(38268);
        rendered.requested(88,1000);
        rendered.requested(133,79000);
        check(!rendered.ready(133,432000),"old fixed budget blocks the reported late sample");
        check(rendered.state(133,432000,true)==RenderedPanelProbes.State.READY,"reported later event can use one bounded recheck");
        rendered.requested(133,432000,true);
        for(long now=433000;now<477000;now+=1000)
            check(rendered.state(133,now,true)==RenderedPanelProbes.State.COOLDOWN,"event flood cannot refill before cooldown");

        rendered.reset();rendered.window(27725);rendered.markAttempt();
        check(!rendered.ready(88,11000),"the same weak panel cannot keep clicking");
        rendered.window(27729);
        check(!rendered.attempted()&&rendered.ready(88,11000),"a genuinely new window gets its own attempt state");

        rendered.reset();rendered.window(6526);
        rendered.requested(153,10000,true);
        check(rendered.state(153,25000,true)==RenderedPanelProbes.State.STABLE,"weak unchanged scene should not poll");
        rendered.observeSheet(true,25000);
        check(rendered.freshSheet()&&rendered.state(153,25000,true)==RenderedPanelProbes.State.READY,
            "a new lower sheet is evaluated even with no count change and a recent background frame");
        rendered.requested(153,25000,true);
        rendered.observeSheet(true,25500);
        check(!rendered.freshSheet(),"same sheet cannot keep bypassing the cooldown");
        check(!rendered.pauseCue(6527,30000,30104,PauseSource.PLAYER_CLICK),"pause event from a different window is ignored");
        check(rendered.pauseCue(6526,30000,30104,PauseSource.PLAYER_CLICK)&&rendered.pauseDue(6526,30104)==30000,"live pause starts one immediate look");
        rendered.pauseRequested(30104);
        check(rendered.pauseDue(6526,30104)==30500,"second slot remains even if the limiter has to delay it");
        check(!rendered.pauseCue(6526,31000,31100,PauseSource.COUNTDOWN),"countdown changes cannot restart observation");
        rendered.markNoticeAttempt();
        check(rendered.noticeAttempted()&&!rendered.attempted()&&rendered.pauseDue(6526,31100)==33000,
            "cancel attempt skips early retries but keeps independent bottom panel fallback");
        rendered.pauseRequested(33000);
        check(rendered.pauseDue(6526,33000)==33850,"one late bottom frame can cover render delay");
        rendered.markAttempt();
        check(rendered.pauseDue(6526,33860)<0&&rendered.attempted(),"bottom sheet action ends the observation");
        rendered.window(6528);
        check(rendered.pauseDue(6528,33880)<0&&!rendered.noticeAttempted(),"window transition discards the plan and proof");
        check(BiliPauseNotice.cueOffset("1秒后将展示广告，取消",false)==2000,"late countdown text estimates the original pause");
        check(BiliPauseNotice.cueOffset("暂停",true)==0&&BiliPauseNotice.cueOffset("暂停",false)<0
            &&BiliPauseNotice.cueOffset("取消",true)<0,"only a pause action or an explicit countdown starts a plan");
        check(BiliPauseNotice.cueOffset("播放",true)==0&&BiliPauseNotice.cueOffset("播放",false)<0,
            "a labelled player click can also report the button's changed playback state");
        rendered.reset();rendered.window(6927);
        check(rendered.observeInlineCard(true),"inserted inline card can start a bounded check despite a spent panel allowance");
        check(!rendered.observeInlineCard(true)&&!rendered.observeInlineCard(false)&&rendered.observeInlineCard(true),
            "a static inline card does not keep restarting observation");
        replayCountdown(rendered);
        replayDelayedNotice(rendered);
        replayVideoDetail(rendered);
        replayInterruptedPauseScan(rendered);
        replayScreenshotInterruption(rendered);
        replayPlayerPause(rendered);
        replaySilentPlayer(rendered);
        replayPauseBeforeDetails(rendered);
        replayPanelHandoff(rendered);
        replayLatePanelRendering(rendered);
        replaySlowPanelPrecheck();
        replayNoticeConfirmationContext();
        replaySlowNoticePrecheck();
        replayUncachedNotice();
        replayExpiredNoticeAfterPair();
        replayReturnAfterInterruption();
        replayWikiFooterAfterBanner();
        replayLateWikiBanner();
        RenderedPanelProbes repeat=new RenderedPanelProbes();
        repeat.window(6593);repeat.markAttempt();
        repeat.panelGone(6594,10000);
        check(repeat.attempted(),"unrelated window cannot clear repeat protection");
        repeat.panelGone(6593,10000);
        check(!repeat.ready(80,10200),"post-close animation cannot trigger another capture");
        repeat.observeSheet(true,14100);
        check(repeat.freshSheet()&&repeat.ready(80,14100),"new sheet after same-window disappearance can be verified");
        System.out.println("PASS: "+checks+" bounded pause-ad discovery checks");
    }
    private static void replayLateWikiBanner(){
        PanelProbeBudget web=new PanelProbeBudget(5000);
        int window=8862;
        long first=47537,late=first+5000;
        web.observe(window,true,false,first);
        web.requested(window,first);
        check(web.delay(window,48029)==8,"early probes still respect the request interval");
        web.requested(window,first+500);
        check(web.delay(window,first+501)==4499,"the two early misses reserve one later check");
        web.observe(window,true,false,late);
        check(web.delay(window,late)==0&&web.delay(window+1,late)<0,"late check only belongs to the same current window");
        web.requested(window,late);
        web.observe(window,true,false,late+1000);
        check(web.delay(window,late+1000)<0,"ordinary WebView changes do not restart late discovery");
        web.reset();
        web.observe(window,true,false,first);
        web.attempted(window);
        check(web.delay(window,late)<0,"successful early handling cancels the late check");
        web.reset();
        web.observe(window,true,false,first);
        web.observe(window,false,false,late);
        check(web.delay(window,late)<0,"loss of the WebView cancels the late check");
    }
    private static void replayWikiFooterAfterBanner(){
        int window=8527;
        PanelProbeBudget banner=new PanelProbeBudget(),footer=new PanelProbeBudget();
        banner.observe(window,true,false,13358);
        banner.requested(window,13358);
        banner.attempted(window);
        footer.observe(window,false,false,14209);
        check(footer.delay(window,14209)<0&&footer.treeDelay(window,14209)<0,"no footer cue means no extra scan");
        footer.observe(window,true,false,43745);
        check(banner.attemptedIn(window)&&footer.delay(window,43745)==0,"new footer can be examined after the old same-window banner");
        footer.requested(window,43745);
        footer.attempted(window);
        footer.observe(window,true,false,47000);
        check(footer.delay(window,47000)<0&&footer.treeDelay(window,47000)<0,"a persistent footer cannot keep waking the service");
    }
    private static void replayPauseBeforeDetails(RenderedPanelProbes probes){
        int window=1843,w=1200,h=2670;
        long pause=10000;
        probes.reset();probes.window(window);
        check(probes.mediaCue(1)==null,"playing in the foreground does not request a frame");
        PauseSource stop=probes.mediaCue(0);
        check(stop==PauseSource.AUDIO_HINT&&probes.pauseCue(window,pause,pause,stop),
            "a stop before detail controls arrive can start notice discovery");
        for(long offset:new long[]{0,800,1700}){
            check(probes.pauseDue(window,pause+offset)==pause+offset&&probes.pausePhase(pause+offset)==RenderedPanelProbes.PausePhase.NOTICE,
                "unattributed media triggers only bounded upper notice checks");
            probes.pauseRequested(pause+offset);
        }
        check(probes.pauseDue(window,pause+1800)<0&&probes.mediaCue(0)==null
            &&!probes.pauseCue(window,pause+1900,pause+1900,stop),"idle audio cannot keep a scanner alive");
        check(probes.pauseCue(window,pause+1850,pause+1900,PauseSource.NOTICE_FRAME),
            "positive frame takes over the full countdown and lower-panel schedule");
        probes.markNoticeAttempt();
        check(!probes.pauseCue(window,pause+2100,pause+2100,stop)&&probes.pausePhase(pause+4850)==RenderedPanelProbes.PausePhase.PANEL
            &&probes.pauseDue(window,pause+4850)==pause+4850,"audio churn cannot displace lower fallback");
        probes.window(window+1);probes.observeVideoPage(true);
        check(probes.mediaCue(1)==null&&probes.mediaCue(0)==PauseSource.MEDIA_STOPPED,"a verified player uses the full stop schedule");
        check(BiliPauseNotice.playerSurfaceClick("android.view.TextureView",w,h,90,134,1110,1944,null)
            &&!BiliPauseNotice.playerSurfaceClick("android.widget.FrameLayout",w,h,0,100,1200,1944,null),
            "a renderer tap is a timing cue, while an unknown page wrapper needs corroboration");
        java.util.List<AdMatcher.Node> tabs=new java.util.ArrayList<>();
        tabs.add(new AdMatcher.Node(0,36,1978,116,2035,"简介",""));
        tabs.add(new AdMatcher.Node(0,248,1978,387,2035,"评论 30",""));
        AdMatcher.Node follow=new AdMatcher.Node(0,946,2090,1164,2160,"关注","tv.danmaku.bili:id/follow");
        follow.clickable=true;tabs.add(follow);
        BiliPauseNotice.Area area=BiliPanel.pauseNoticeArea(tabs,w,h,null);
        check(area!=null&&area.contains(w,h,415,1849)
            &&BiliPauseNotice.playerSurfaceClick("android.widget.FrameLayout",w,h,0,134,1200,1944,area),
            "tall video tabs bound the player before a share row appears");
        check(!BiliPauseNotice.playerSurfaceClick("android.widget.FrameLayout",w,h,0,134,1200,810,area)
            &&!BiliPauseNotice.playerSurfaceClick("android.view.SurfaceView",w,h,0,0,w,h,null),"unrelated clicks stay idle");
        follow.visible=false;
        check(BiliPanel.pauseNoticeArea(tabs,w,h,null)==null,"ordinary tabs alone cannot corroborate a player");
    }
    private static void replaySilentPlayer(RenderedPanelProbes probes){
        probes.reset();
        int window=4059,w=1200,h=2670;
        probes.window(window);
        java.util.List<AdMatcher.Node> nodes=new java.util.ArrayList<>();
        nodes.add(new AdMatcher.Node(-1,0,0,w,h,"",""));
        AdMatcher.Node follow=new AdMatcher.Node(0,948,1178,1164,1250,"关注","tv.danmaku.bili:id/follow");
        follow.clickable=true;nodes.add(follow);
        check(!BiliPanel.videoDetailPage(nodes,w,h),"a lone follow button cannot arm recurring capture");
        nodes.add(new AdMatcher.Node(0,0,1295,1200,1603,"",""));
        AdMatcher.Node arrow=new AdMatcher.Node(2,1116,1319,1164,1367,"","tv.danmaku.bili:id/arrow");
        nodes.add(arrow);
        check(BiliPanel.videoDetailPage(nodes,w,h),"reported player tree can arm capture even when share is outside the viewport");
        check(!BiliPauseNotice.readPlayback(nodes,w,h,null).known(),"the tree supplies no native playback state");
        check(probes.playerReadAt(window,1000)<0,"ordinary foreground has no recurring capture");
        probes.watchUnlabelledPlayer(true,1000);
        probes.biliFrameRequested(window,1000,true);
        probes.watchUnlabelledPlayer(true,1300);
        check(probes.playerReadAt(window,1300)==2700&&probes.playerReadAt(window+1,1300)<0,
            "without any pause event the next player-local capture is scheduled on the original window");
        long pause=1001;
        VisualReview limiter=new VisualReview();limiter.requested(2700);
        check(limiter.pairedRequestAt(2800,2700)+500<pause+3000,
            "even a pause just after a probe leaves time for a pair and a live-window check");
        probes.biliFrameRequested(window,2700,false);
        check(probes.playerReadAt(window,2800)==4400&&probes.playerPreviewCount()==1,
            "an existing Bili capture shares the cadence without counting as an extra preview");
        check(probes.pauseCue(window,2810,2811,PauseSource.MEDIA_STOPPED)
            &&probes.playerReadAt(window,2811)<0,"known pause observations take priority");
        probes.watchUnlabelledPlayer(false,2900);
        check(probes.playerReadAt(window,8000)<0,"leaving a video player stops recurring probes");
        probes.watchUnlabelledPlayer(true,8100);
        probes.window(window+1);
        check(probes.playerReadAt(window+1,8100)<0,"a replacement window never inherits the player timer");
        probes.observeVideoPage(true);
        probes.watchUnlabelledPlayer(true,9000);
        for(int i=0;i<3;i++)probes.biliFrameRequested(window+1,9000+i*1700,true);
        probes.watchUnlabelledPlayer(false,20000);
        probes.watchUnlabelledPlayer(true,20001);
        check(probes.playerPreviewCount()==3&&probes.playerReadAt(window+1,20001)<0,
            "the same long-running page cannot schedule hundreds of idle previews or refill on transient state loss");
        check(!probes.observeVideoPage(true)&&probes.pauseCue(window+1,20100,20100,PauseSource.MEDIA_STOPPED)
            &&probes.pauseDue(window+1,20100)==20100,"a real pause still triggers timed sampling after the idle budget ends");
        probes.observeVideoPage(false);
        check(probes.observeVideoPage(true),"entering a different player starts a new limited preview opportunity");
        probes.watchUnlabelledPlayer(true,26000);
        check(probes.playerReadAt(window+1,26000)==26000,"new entry can rearm limited preview in the same window");
    }
    private static void replayCountdown(RenderedPanelProbes probes){
        probes.reset();probes.window(7067);
        long card=55452,player=56800;
        check(probes.pauseCue(7067,card,card,PauseSource.INLINE_CARD),"early inline card may start observation");
        check(!probes.reservesPauseFrame(7067,card,card+450,true),"an unconfirmed card does not defer a forced tree read");
        probes.pauseRequested(card);
        probes.pauseRequested(56157);
        check(probes.pauseDue(7067,56157)==56452,"the next early observation survives a delayed capture");
        check(probes.pauseCue(7067,player,player+104,PauseSource.PLAYER_CLICK),"actual player click can replace a speculative card anchor");
        check(probes.reservesPauseFrame(7067,player,player+450,true)&&!probes.reservesPauseFrame(7068,player,player+450,true),
            "live countdown priority cannot be reused by another window");
        check(!probes.pauseCue(7067,57300,57404,PauseSource.INLINE_CARD),"a second card cannot replace the player anchor");
        check(!probes.pauseCue(7067,57400,57504,PauseSource.COUNTDOWN),"an active confirmed plan does not restart on repeated countdown text");
        long now=player+104;
        for(long offset:new long[]{0,500,1000,1500,2000,2500,3000,3850}){
            long due=probes.pauseDue(7067,now);
            check(due==player+offset,"absolute early and fallback slots cover the three-second countdown");
            now=Math.max(due,now);probes.pauseRequested(now);
        }
        check(probes.pauseDue(7067,now)<0,"all slots are exhausted without raising the global cap");
        check(BiliPauseNotice.playerButtonBounds(1200,2670,540,340,660,460),"an anonymous player-sized button can request frames");
        check(!BiliPauseNotice.playerButtonBounds(1200,2670,1062,833,1176,995),"the inline menu cannot impersonate a player button");
        check(!BiliPauseNotice.playerButtonBounds(1200,2670,0,134,1200,810),"a whole video view is not a small player button");
    }
    private static void replayDelayedNotice(RenderedPanelProbes probes){
        long anchor=2443;
        int window=7189;
        probes.reset();probes.window(window);
        check(probes.pauseCue(window,anchor,anchor,PauseSource.INLINE_CARD),"card can start one bounded fallback");
        long now=anchor;
        for(long offset:new long[]{0,500,1000,1500,2000,2500,3050,3850,5150,6450,7750,9050}){
            long due=probes.pauseDue(window,now);
            check(due==anchor+offset,"late card timeline fills the reported gap using finite slots");
            check(probes.checksAdaptiveNotice(due)==(offset<3000||offset>=5150),
                "early and supplemental slots support adaptive notice recognition alongside the modal check");
            now=due;probes.pauseRequested(now);
        }
        check(probes.pauseDue(window,now)<0,"quiet window stops after the bounded fallback");
        check(!probes.pauseCue(window,now,now,PauseSource.INLINE_CARD),"duplicate card cannot restart the same period");
        check(!probes.mediaStopped(0)&&!probes.mediaStopped(1)&&!probes.mediaStopped(2)&&!probes.mediaStopped(1),
            "baseline, startup and continuing active media do not request screenshots");
        check(probes.mediaStopped(0)&&!probes.mediaStopped(0),"only transition from active media to zero emits a timing cue");
        check(probes.pauseCue(window,now,now,PauseSource.MEDIA_STOPPED)&&probes.pauseDue(window,now)==now,
            "media stop can re-anchor an earlier inline cue");
        probes.mediaStopped(1);probes.window(window+1);
        check(!probes.mediaStopped(0)&&probes.pauseDue(window+1,now)<0,"window transition resets audio and capture state");
    }
    private static void replayVideoDetail(RenderedPanelProbes probes){
        probes.reset();probes.window(8100);
        long anchor=3000;
        check(probes.observeVideoPage(true)&&!probes.observeVideoPage(true),
            "a stable Bili player detail page starts at most one discovery sequence");
        check(probes.pauseCue(8100,anchor,anchor,PauseSource.VIDEO_PAGE),"no sound or clickable player text is needed for this finite discovery");
        check(probes.reservesPauseFrame(8100,anchor+546,anchor+700,true),
            "a 505 ms forced traversal cannot occupy the next detail-page countdown slot");
        check(!probes.reservesPauseFrame(8100,anchor+3000,anchor+3850,true),
            "later discovery does not delay ordinary page events");
        for(long offset:new long[]{0,700,1400,2100,2800,3850,5150,6450,7750}){
            long due=anchor+offset;
            check(probes.pauseDue(8100,due)==due,"video details fill idle gaps with bounded slots");
            probes.pauseRequested(due);
        }
        check(probes.pauseDue(8100,anchor+7751)<0,"the detail page has no recurring idle polling");
        check(probes.pauseCue(8100,anchor+8000,anchor+8000,PauseSource.MEDIA_STOPPED),
            "a real stop can calibrate the previous page hint even after its slots end");
        probes.window(8101);
        check(probes.pauseDue(8100,anchor+8100)<0&&probes.observeVideoPage(true),
            "new verified window cannot reuse a previous detail page");
    }
    private static void replayInterruptedPauseScan(RenderedPanelProbes probes){
        int window=13961;
        long stopped=43054;
        probes.reset();probes.window(window);
        check(probes.pauseCue(window,40471,40471,PauseSource.VIDEO_PAGE)
            &&probes.pauseCue(window,stopped,stopped,PauseSource.MEDIA_STOPPED),"media stop updates the estimated pause time");
        probes.pauseRequested(43507);
        check(probes.pauseReadAt(43749,208)==43957,"after the first frame, retain the next slot and the capture rate limit");
        check(probes.recoverPauseRead(43957,0)==44107,"temporary missing root gets one brief recheck within the countdown");
        check(probes.recoverPauseRead(44107,0)==44554,"a persistently unreadable slot advances to the next future slot");
        check(probes.recoverPauseRead(44554,210)==44764,"a later slot can retry without bypassing the frame limiter");
        probes.pauseRequested(44764);
        check(probes.pauseReadAt(44980,0)==45054,"the next slot survives the recovered capture");
        check(probes.recoverPauseRead(48254,0)<0,"foreground rechecks end at the bounded panel deadline");
        probes.window(window+1);
        check(probes.recoverPauseRead(45054,0)<0,"changing windows drops the old pause plan");
    }
    private static void replayScreenshotInterruption(RenderedPanelProbes probes){
        WindowTransitionWatch windows=new WindowTransitionWatch();
        String bili="tv.danmaku.bili",overlay="com.miui.screenshot";
        int window=3785;
        probes.reset();probes.window(window);
        check(probes.pauseCue(window,16403,16405,PauseSource.VIDEO_PAGE),"the reported video page starts discovery");
        probes.pauseRequested(16405);
        probes.pauseRequested(17117);
        check(probes.checksAdaptiveNotice(17803),"the next slot can check both states while the countdown is expected");
        check(windows.defer(false,true,bili,overlay,17820,probes.pausePending(17820)),
            "the screenshot overlay suspends the observation without completing it");
        check(!windows.defer(false,true,bili,bili,18950,probes.pausePending(18950))
            &&probes.pauseReadAt(18950,0)==18950,"returning to the same live player uses one due slot for a new screenshot");
        probes.pauseRequested(18950);
        check(probes.pauseDue(window,18950)==19203,"no replay of stale capture slots on resume");
        probes.window(window+1);
        check(!probes.pausePending(18951),"a replacement Bili window cannot use the old plan");
    }
    private static void replayPlayerPause(RenderedPanelProbes probes){
        int window=16050,w=1200,h=2670;
        BiliPauseNotice.Area tall=BiliPauseNotice.nearPlayerBottom(w,h,0,w,1950);
        AdMatcher.Node control=new AdMatcher.Node(-1,48,1770,120,1842,"","");control.clickable=true;
        control.desc="暂停";
        java.util.List<AdMatcher.Node> nodes=java.util.Collections.singletonList(control);
        check(BiliPauseNotice.readPlayback(nodes,w,h,null)==BiliPauseNotice.Playback.UNKNOWN
            &&BiliPauseNotice.readPlayback(nodes,w,h,tall)==BiliPauseNotice.Playback.PLAYING,
            "a tall player includes controls below the old screen-height cutoff");
        probes.reset();probes.window(window);
        check(probes.pauseCue(window,2340,2340,PauseSource.VIDEO_PAGE),"video-page recognition can arrive before the queued pause event");
        probes.pauseRequested(2340);
        check(!probes.playerPaused(window,BiliPauseNotice.readPlayback(nodes,w,h,tall)),"playing sets the initial state");
        control.desc="继续播放";
        BiliPauseNotice.Playback paused=BiliPauseNotice.readPlayback(nodes,w,h,tall);
        check(!probes.playerPaused(window+1,paused),"another window cannot change the player state");
        check(probes.playerPaused(window,paused)&&probes.pauseCue(window,2290,2400,PauseSource.PLAYER_PAUSED)
            &&probes.pauseDue(window,2400)==2290,"the actual pause starts the first probe immediately instead of using the page-entry clock");
        probes.pauseRequested(2400);
        check(!probes.playerPaused(window,paused)&&probes.pauseDue(window,2450)==2790,
            "repeated paused states do not restart the plan");
        check(!probes.playerPaused(window,BiliPauseNotice.Playback.PLAYING)
            &&probes.playerPaused(window,paused)&&probes.pauseCue(window,2950,3050,PauseSource.PLAYER_PAUSED),
            "resume then pause again can start a new countdown on the same window");
        for(long offset:new long[]{0,500,1000,1500,2000,2500,3000}){
            long due=2950+offset;
            check(probes.pauseDue(window,due)==due&&probes.checksAdaptiveNotice(due)==(offset<3000),
                "notice recognition is active during three seconds before the later panel slot");
            probes.pauseRequested(due);
        }
        control.desc="投屏";
        check(BiliPauseNotice.readPlayback(nodes,w,h,tall)==BiliPauseNotice.Playback.UNKNOWN,"other player buttons do not signal pause");
    }
    private static void replayPanelHandoff(RenderedPanelProbes probes){
        int window=7294;
        long pause=22567;
        probes.reset();probes.window(window);
        check(probes.pauseCue(window,pause,pause+26,PauseSource.MEDIA_STOPPED),"reported media stop arms the two-stage plan");
        probes.pauseRequested(pause+2510);
        check(probes.checksAdaptiveNotice(pause+2510)&&probes.pausePhase(pause+3009)==RenderedPanelProbes.PausePhase.NOTICE_OR_PANEL,
            "media stop is only an estimate, so the existing first lower slot also checks for the notice");
        long afterAnalysis=pause+2836,firstPanel=probes.pauseReadAt(afterAnalysis,124);
        check(firstPanel==pause+3000&&probes.reservesPauseFrame(window,afterAnalysis,firstPanel,true),
            "a pending content scan cannot start a full traversal immediately before the first sheet frame");
        check(!probes.reservesPauseFrame(window+1,afterAnalysis,firstPanel,true),"panel priority stays with the verified player window");
        probes.pauseRequested(firstPanel);
        check(probes.pauseReadAt(pause+4416,0)==pause+4416
            &&probes.pausePhase(pause+4416)==RenderedPanelProbes.PausePhase.NOTICE_OR_PANEL
            &&probes.pausePhase(pause+4625)==RenderedPanelProbes.PausePhase.PANEL,
            "the reported overlay delay keeps the last existing notice slot; later recovery is panel-only");
        probes.pauseRequested(pause+4625);
        check(probes.pauseReadAt(pause+4626,0)==pause+6100,"a delayed capture coalesces the nearest late slot");
        probes.pauseRequested(pause+6100);
        check(probes.pauseReadAt(pause+6101,0)<0,"recovered panel checks stop at the same finite limit");

        probes.window(window+2);
        check(probes.pauseCue(window+2,30000,30000,PauseSource.VIDEO_PAGE),"a page-entry timestamp is provisional");
        long noticeFrame=36100;
        check(probes.pauseCue(window+2,noticeFrame,noticeFrame+80,PauseSource.NOTICE_FRAME),
            "a real visual notice replaces a much earlier page cue");
        probes.pauseRequested(noticeFrame+80);
        probes.markNoticeAttempt();
        check(probes.pauseReadAt(noticeFrame+400,0)==noticeFrame+3000,
            "after the notice tap, the re-anchored plan retains its independent sheet fallback");
        check(!probes.pauseCue(window+2,noticeFrame+500,noticeFrame+550,PauseSource.NOTICE_FRAME),"repeated visuals cannot move the deadline");
        probes.window(window+3);
        check(probes.pauseCue(window+3,42000,42000,PauseSource.MEDIA_STOPPED)
            &&probes.pauseCue(window+3,46416,46535,PauseSource.NOTICE_FRAME)
            &&probes.canRefreshNotice(window+3,46800),"an actual late countdown can restart the time estimate once");
        check(!probes.pauseCue(window+3,46800,46855,PauseSource.NOTICE_FRAME),"repeated matches cannot extend that same visual countdown");
    }
    private static void replayLatePanelRendering(RenderedPanelProbes probes){
        probes.reset();
        int window=74;
        long pause=24317;
        probes.window(window);
        check(probes.pauseCue(window,pause,pause+24,PauseSource.MEDIA_STOPPED),"reported media pause starts notice-first observation");
        check(probes.pausePhase(pause+2743)==RenderedPanelProbes.PausePhase.NOTICE
            &&probes.pausePhase(pause+3208)==RenderedPanelProbes.PausePhase.NOTICE_OR_PANEL,
            "the last early frame focuses on Cancel; the next can detect a delayed notice or the sheet");
        check(probes.canRefreshNotice(window,pause+2999)&&!probes.canRefreshNotice(window,pause+3000)
            &&!probes.canRefreshNotice(window+1,pause+2999),"an upper refresh must still belong to the same live countdown");
        check(!probes.retryRenderingPanel(window,pause+2743,pause+2980),"a header during the notice phase cannot extend the plan");
        probes.pauseRequested(pause+3208);
        probes.pauseRequested(pause+3860);
        long partialFrame=pause+3868,done=pause+3966,retry=done+500;
        check(probes.pauseDue(window,done)==pause+4800&&!probes.retryRenderingPanel(window+1,partialFrame,done),
            "a late panel has a bounded same-window slot before unrelated events arrive");
        check(probes.retryRenderingPanel(window,partialFrame,done)
            &&probes.pauseReadAt(done,0)==retry&&probes.pausePhase(retry)==RenderedPanelProbes.PausePhase.PANEL,
            "the reported header-only frame schedules one later check without touching");
        probes.pauseRequested(retry);
        check(probes.pauseDue(window,retry)<0&&!probes.retryRenderingPanel(window,retry,retry+80),
            "a repeatedly incomplete panel cannot keep the scanner awake");
        probes.window(window+1);
        check(probes.pauseDue(window+1,retry)<0,"the recheck never follows a window replacement");
        check(probes.pauseCue(window+1,35000,35000,PauseSource.MEDIA_STOPPED),"new pause without a partial header");
        probes.pauseRequested(38862);
        check(probes.pauseDue(window+1,39000)==39800&&probes.pausePhase(39800)==RenderedPanelProbes.PausePhase.PANEL,
            "a missing header at 3.86 s still leads to a panel-only frame");
        probes.pauseRequested(39800);
        check(probes.pauseReadAt(40000,0)==41100&&probes.pauseDue(window+1,41100)==41100,"late slot survives the original pause timeout");
        probes.pauseRequested(41100);
        check(probes.pauseReadAt(41101,0)<0,"late blank frames cannot rearm the schedule");
        check(probes.pauseCue(window+1,50000,50000,PauseSource.VIDEO_PAGE)
            &&probes.pausePhase(50000)==RenderedPanelProbes.PausePhase.NOTICE_OR_PANEL,
            "a video page cue can still detect a sheet already open during entry");
    }
    private static void replaySlowPanelPrecheck(){
        VisualReview review=new VisualReview();
        review.requested(33731);
        long first=33755,ready=33821,due=review.pairedRequestAt(ready,first);
        check(due==34081,"the reported first sheet frame has a nearby second capture opportunity");
        long deadline=review.biliPrecheckDeadline(ready,first);
        check(deadline>ready+677&&deadline<first+VisualReview.MAX_PAIR_GAP,
            "finish a typical traversal before acquiring the second frame");
        check(review.biliPrecheckDeadline(first+980,first)==first+1050,
            "late precheck must still leave capture time");
        RenderedPanelProbes player=new RenderedPanelProbes();
        player.window(2058);
        check(player.pauseCue(2058,1000,1001,PauseSource.PLAYER_CLICK)
            &&player.pauseCue(2058,2500,2501,PauseSource.MEDIA_STOPPED)
            &&player.pausePhase(4150)==RenderedPanelProbes.PausePhase.NOTICE,
            "a control-reveal tap cannot shorten the later real pause");
        check(!player.pauseCue(2058,3100,3101,PauseSource.MEDIA_STOPPED),"duplicate stops cannot keep the schedule alive");
    }
    private static void replayNoticeConfirmationContext(){
        // Reproduce the reported pause sequence: the 0.5.70 tree expired during a valid two-frame confirmation.
        long treeAt=26055,second=26434,confirmed=26742;
        VisualReview.Context checked=new VisualReview.Context(treeAt,18,42);
        check(!checked.current(second,confirmed,18)&&checked.currentNotice(second,confirmed,18,42),
            "an unchanged notice tree can still verify a fresh second frame after the ordinary context ages out");
        check(!checked.currentNotice(second,confirmed,19,42)&&!checked.currentNotice(second,confirmed,18,43),
            "window and layout changes invalidate the reused player tree");
        check(!checked.currentNotice(second,second+601,18,42)
            &&!checked.currentNotice(treeAt+750,treeAt+1201,18,42),"both the new frame and the original tree have independent age limits");
        check(!new VisualReview.Context(treeAt,18).currentNotice(second,confirmed,18,42),
            "other visual flows cannot opt into a notice-only reuse window without a Bili layout revision");
    }
    private static void replayUncachedNotice(){
        // Window 3338. The scheduled reads at +2143 and +2602 ms lack a reusable player tree.
        RenderedPanelProbes probes=new RenderedPanelProbes();
        probes.window(3338);
        long pause=45590;
        probes.pauseCue(3338,pause,pause,PauseSource.MEDIA_STOPPED);
        long end=probes.noticeDeadline(3338);
        VisualReview.Context previous=new VisualReview.Context(pause+1800,4,12);
        check(!previous.currentNotice(pause+2143,pause+2143+63,4,13),
            "a layout update requires live review of the paired notice");
        VisualReview review=new VisualReview();
        long first=pause+2143,second=pause+2602;
        review.requested(first);
        check(review.biliNoticePrecheckDeadline(first+63,first,end)>first+63+200,
            "the first scheduled read leaves time to verify the player before the next frame");
        long until=VisualReview.biliNoticeActionDeadline(second,end);
        check(second+66+200<until&&second+66+300>=until,
            "late paired frames can afford a short live read but never run through the countdown");
        review.requested(second);
        check(review.biliNoticeRefreshAt(second+66,second,end)<0,
            "no recovery screenshot can fit after the second reported read");
        check(probes.canRefreshNotice(3338,second+66)&&!probes.canRefreshNotice(3339,second+66)
            &&!probes.canRefreshNotice(3338,end),"notice never transfers to another window or past expiry");
        long earlier=pause+800;
        check(review.biliNoticePrecheckDeadline(earlier+65,earlier,end)>earlier+65+677,
            "an early 677 ms player walk can finish ahead of a new screenshot");
        probes.markNoticeAttempt();
        check(!probes.canRefreshNotice(3338,second+66)&&probes.pausePhase(end)==RenderedPanelProbes.PausePhase.PANEL,
            "one attempted Cancel leaves the bottom panel fallback available");
    }
    private static void replaySlowNoticePrecheck(){
        VisualReview review=new VisualReview();
        review.requested(8510);
        long first=8540,recognized=8831,countdownEnds=10571,treeFinished=recognized+416;
        long oldDeadline=Math.min(recognized+220,review.pairedRequestAt(recognized,first));
        long newDeadline=review.biliNoticePrecheckDeadline(recognized,first,countdownEnds);
        check(oldDeadline<treeFinished&&treeFinished<newDeadline,
            "the reported slow player tree can now complete before acquiring the second frame");
        long next=review.pairedRequestAt(treeFinished,first);
        check(next==treeFinished&&next-first>=VisualReview.MIN_PAIR_GAP&&next-first<VisualReview.MAX_PAIR_GAP,
            "moving the tree ahead uses the existing second capture slot and pair limits");
        check(review.biliNoticePrecheckDeadline(10100,10020,10320)==10170,
            "a late candidate leaves time to capture before the countdown ends");
        check(review.biliNoticePrecheckDeadline(10100,10020,-1)<10100,
            "a missing countdown does not open an extra tree budget");
        check(!VisualReview.currentFrame(790,1200,2670,1200,2670)
            &&VisualReview.currentFrame(61,1200,2670,1200,2670),"the original frame age gate still rejects stale evidence");
    }
    private static void replayExpiredNoticeAfterPair(){
        VisualReview review=new VisualReview();
        long frame=31109,ended=33106,blockedUntil=33603;
        long actionUntil=VisualReview.biliNoticeActionDeadline(frame,ended);
        check(actionUntil==31609&&blockedUntil>=actionUntil,
            "the 0.5.80 notice stays actionable only while the second frame is fresh");
        check(review.biliNoticeRefreshAt(actionUntil,frame,ended)==actionUntil
            &&review.biliNoticeRefreshAt(blockedUntil,frame,ended)<0,
            "start the bounded recovery while both the pair and countdown still have time");
        long almostEnded=frame+450;
        review.requested(frame);
        check(VisualReview.biliNoticeActionDeadline(frame,almostEnded)==frame+350
            &&review.biliNoticeRefreshAt(frame+100,frame,almostEnded)<0,
            "reserve gesture time and forgo a new capture slot that cannot finish before the countdown");
    }
    private static void replayReturnAfterInterruption(){
        AdResumeProbe probe=new AdResumeProbe();
        String bili="tv.danmaku.bili",reader="dev.example.reader";
        probe.leave(bili,9853,0,1200,2670,10000);
        AdResumeProbe.Interruption shade=probe.forCoveredWindow(bili,10020);
        check(shade!=null&&shade.window==9853,"only the previous verified player window can be read while covered");
        probe.requested(shade);
        probe.leave(bili,9853,0,1200,2670,10500);
        check(probe.forCoveredWindow(bili,11000)==null,"repeated settings events cannot refill the covered screenshot allowance");
        probe.adObserved(shade,11000);
        probe.leave(reader,9853,0,1200,2670,11500);
        check(probe.forCoveredWindow(reader,11600)!=null&&!probe.consume(reader),
            "different apps can use the same numeric window without inheriting each other's observations");
        check(probe.returning(bili,9853,0,1200,2670,15400)&&probe.consume(bili),"returning sees the hint and requests fresh evidence once");
        check(!probe.returning(bili,9853,0,1200,2670,15401),"ordinary events in the resumed window do not spawn more resume probes");
        probe.leave(reader,9853,0,1200,2670,20000);
        check(probe.returning(reader,9853,0,1200,2670,25800)&&!probe.consume(reader),
            "returning from another app still gets fresh discovery without a covered frame");
        probe.leave(bili,9853,0,1200,2670,30000);
        check(!probe.returning(bili,9854,0,1200,2670,34500)&&!probe.returning(bili,9853,0,1200,2670,34510),
            "a different player window invalidates the old interruption");
        probe.leave(bili,9853,0,1200,2670,40000);
        check(!probe.returning(bili,9853,0,2670,1200,40100),"a geometry change discards the original resume hint");
        probe.leave(bili,9853,0,1200,2670,50000);
        probe.adObserved(shade,50100);
        check(probe.returning(bili,9853,0,1200,2670,50120)&&!probe.consume(bili),"late covered callbacks cannot update a later interruption");
        probe.leave(reader,9853,0,1200,2670,60000);
        probe.leave(reader,9853,0,1200,2670,79950);
        check(probe.forCoveredWindow(reader,80000)==null&&!probe.returning(reader,9853,0,1200,2670,80000),
            "an interruption has a fixed lifetime independent of overlay events");
        for(int i=0;i<4;i++)probe.leave("app."+i,i,0,1200,2670,90000+i);
        check(!probe.active("app.0",90010)&&probe.active("app.1",90010)&&probe.active("app.3",90010),
            "swapping among multiple apps keeps only a short, bounded record of interruptions");
    }
}
