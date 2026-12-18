package dev.local.qingtiao;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.display.DisplayManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class SkipService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    public static volatile boolean connected;
    public static volatile String serviceVersion="尚未连接", sessionStarted="尚未连接";
    private static volatile SkipService instance;
    public static volatile int eventCount;
    public static volatile String realDiagnostic="尚未记录到真实应用的界面读取";
    public static volatile String adDiagnostic="尚未记录到广告或跳过按钮";
    public static volatile String connectionDetails="尚无服务能力信息";
    public static volatile String actionDiagnostic="尚无广告点击动作";
    public static volatile String visualDiagnostic="尚未进行画面识别";
    public static volatile String recentDiagnostics="",watchDiagnostic="前台观察尚未启动";
    public static volatile long lastScanStarted,lastScanFinished;
    private final HandlerThread scanner=startScanner();
    private final Handler handler=new Handler(scanner.getLooper());
    private static HandlerThread startScanner(){HandlerThread t=new HandlerThread("jump-scanner");t.start();return t;}
    private final ClickGate gate=new ClickGate();
    private final EventInbox events=new EventInbox();
    private final VisualReview visualReview=new VisualReview();
    private final VisualFollowup visualFollowup=new VisualFollowup();
    private final NegativeFrameCache negativeFrames=new NegativeFrameCache();
    private final TimedClose timedClose=new TimedClose();
    private final StartupProbe startupProbe=new StartupProbe();
    private final PanelProbeBudget panelProbes=new PanelProbeBudget();
    private int webOverlayAttempt=-1;
    private final PanelProbeBudget webAnchorProbes=new PanelProbeBudget(5000);
    private final PanelProbeBudget webFooterProbes=new PanelProbeBudget();
    private final RenderedPanelProbes renderProbes=new RenderedPanelProbes();
    private final DelayedAdWatch delayedWatch=new DelayedAdWatch();
    private final SplashActions splashActions=new SplashActions();
    private final WmTouchReview wmTouchReview=new WmTouchReview();
    private final CanvasSkipVisual.Proof canvasProof=new CanvasSkipVisual.Proof();
    private final CanvasSkipVisual.Proof biliPairProof=new CanvasSkipVisual.Proof();
    private final CanvasSkipVisual.Proof renderedPairProof=new CanvasSkipVisual.Proof();
    private final AdFocus adFocus=new AdFocus();
    private final TreeReadGate treeReadGate=new TreeReadGate();
    private final WindowTransitionWatch windowTransition=new WindowTransitionWatch();
    private final AdResumeProbe adResume=new AdResumeProbe();
    private volatile int metadataConfirmedWindow=-1;
    private final OopzSurfaceVisual.Proof surfaceProof=new OopzSurfaceVisual.Proof();
    private final WmSplashVisual.PairProof wmPairProof=new WmSplashVisual.PairProof();
    private final OopzOrigin oopzOrigin=new OopzOrigin();
    private volatile String rootWindowDiagnostic="尚未核验窗口列表";
    private volatile String visualWindowMismatch="";
    private ReadingHistory readings=new ReadingHistory();
    private final ThreadPoolExecutor visionWorker=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<>(),r->new Thread(r,"jump-vision"));
    private final Set<String> excluded=new HashSet<>();
    private final Set<String> shakeDestinations=new HashSet<>();
    private final AdShake shake=new AdShake();
    private SharedPreferences prefs;
    private volatile AdRules adRules=new AdRules();
    private void loadAdRules(){
        try{adRules=AdRules.parse(prefs.getString(AdRules.KEY,"[]"));}
        catch(IllegalArgumentException invalid){adRules=new AdRules();}
    }
    private String foreground="", lastDiagnostic="";
    private long enteredAt, lastScan=-1000, burstUntil, lastDiagnosticAt, adActiveUntil;
    private long lastRealEventAt,lastTraceSaved;
    private long lastRealEventCreatedAt,rootReadMs,walkMs,matchMs,scanStartedAt;
    private String lastRealEventPkg="",traceBase="";
    private boolean traceInteresting;
    private boolean douyuAdSeen;
    private volatile int generation,visualSerial;
    private volatile int visualWindowRevision;
    private volatile int biliLayoutRevision;
    private volatile Point biliScreen;
    private VisualReview.Context verifiedPlayerContext;
    private int noticeLogWindow=-1;
    private String noticeLog="";
    private volatile int biliScreenWindow=-1;
    private int verifiedWindow=-1,verifiedDisplay=-1;
    private Point verifiedSize;
    private CapturePlan lastDiscovery;
    private long lastDiscoveryAt;
    private volatile BiliPauseNotice.Area biliNoticeArea;
    private int gestureSerial;
    private int captureWindow=-1;
    private boolean capturingVisual,picaSequence,pixelPairPending;
    private int visualKind;
    private String visualPackage="";
    private boolean visualSplash,visualInteresting;
    private String visualHistoryPackage="",lastVisualStep="";
    private final java.util.ArrayDeque<String> visualSteps=new java.util.ArrayDeque<>();
    private boolean sparseProbeWait,reminderIdle;
    private volatile boolean acceptingEvents,frameAccess;
    private volatile long treeReads,frameRequests;
    private static final int EVENT_TYPES=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED|AccessibilityEvent.TYPE_WINDOWS_CHANGED|AccessibilityEvent.TYPE_VIEW_SCROLLED;
    private boolean stopping;
    private String actionPackage="";
    private boolean busy, queued, receiverRegistered;
    private long queuedFor;
    private long queuedAt,queueWaitMs,queueLateMs,eventRescanAt;
    private boolean queuedStartup,scanFromStartup,eventRescan,eventRescanWindow,pixelOnly;
    private boolean forceTreeRead;
    private boolean weakStartupEvidenceSeen;
    private interface FrameReader {VisualFrame.Data read(ScreenshotResult screenshot,boolean fullDiscovery,NegativeFrameCache negatives);}
    private static final String NOTICE_REVIEW_TIMEOUT="上方倒计时按钮核验超时";
    private static final String NOTICE_CONTEXT_CHANGED="核验期间播放器布局发生变化";
    private static final int FULL=0,CANVAS_PAIR=1,BILI_LAUNCH_PAIR=2,BILI_PANEL_PAIR=3,JM_CLOCK=4,
        BILI_RENDERED_PAIR=5,BILI_RENDERED_REFRESH=6,BILI_NOTICE_PAIR=7,MINI_PROGRAM_PAIR=8,BILI_RENDERED_RETRY=9,
        BILI_NOTICE_PREVIEW=10,BILI_NOTICE_REFRESH=11,PANEL_OUTCOME=12,WEB_ANCHOR_PAIR=13,BILI_RENDERED_RESTART=14;
    /** Immutable detector inputs only: no pixels, nodes or coordinates for an action. */
    private static final class CapturePlan {
        final String pkg;final boolean splash,strongSurfaceDiscovery;final int generation,window,display;final Point size;final FrameReader reader;
        final VisualReview.Context context;
        final VisualReview.BiliContext biliContext;
        CapturePlan(String pkg,boolean splash,int generation,int window,int display,Point size,boolean strongSurfaceDiscovery,FrameReader reader){
            this(pkg,splash,generation,window,display,size,strongSurfaceDiscovery,reader,null);
        }
        CapturePlan(String pkg,boolean splash,int generation,int window,int display,Point size,boolean strongSurfaceDiscovery,FrameReader reader,VisualReview.Context context){
            this(pkg,splash,generation,window,display,size,strongSurfaceDiscovery,reader,context,null);
        }
        private CapturePlan(String pkg,boolean splash,int generation,int window,int display,Point size,boolean strongSurfaceDiscovery,
                            FrameReader reader,VisualReview.Context context,VisualReview.BiliContext biliContext){
            this.pkg=pkg;this.splash=splash;this.generation=generation;this.window=window;this.display=display;this.size=new Point(size.x,size.y);
            this.strongSurfaceDiscovery=strongSurfaceDiscovery;this.reader=reader;this.context=context;this.biliContext=biliContext;
        }
        CapturePlan checkedBili(VisualReview.BiliContext checked){
            return new CapturePlan(pkg,splash,generation,window,display,size,strongSurfaceDiscovery,reader,context,checked);
        }
        CapturePlan withReader(FrameReader focusedReader){
            return new CapturePlan(pkg,splash,generation,window,display,size,strongSurfaceDiscovery,focusedReader,context,biliContext);
        }
        CapturePlan withoutContext(){
            return new CapturePlan(pkg,splash,generation,window,display,size,strongSurfaceDiscovery,reader);
        }
    }
    private CapturePlan lightProbe;
    private int lightLane;
    private long lightProbeAt;
    private static final class Pending {
        final String pkg,key,traceAtAction;final ClickReview review;final int windowId;final long createdAt;
        final AccessibilityNodeInfo originalTarget;final boolean reminder,nativeSplash,nativePause,webAdClose;
        boolean notedUnstable,probed,ruleOnly;
        Pending(String pkg,String key,String traceAtAction,int windowId,long now,AccessibilityNodeInfo target,boolean reminder,boolean nativeSplash,boolean nativePause,boolean webAdClose){
            this.pkg=pkg;this.key=key;this.traceAtAction=traceAtAction;this.windowId=windowId;createdAt=now;review=new ClickReview(now,false);
            originalTarget=AccessibilityNodeInfo.obtain(target);this.reminder=reminder;this.nativeSplash=nativeSplash;this.nativePause=nativePause;
            this.webAdClose=webAdClose;
        }
        void close(){originalTarget.recycle();}
    }
    private Pending pending;
    private final Runnable scanTask=()-> {
        long now=SystemClock.uptimeMillis();queueWaitMs=now-queuedAt;queueLateMs=Math.max(0,now-queuedFor);
        scanFromStartup=queuedStartup;queued=queuedStartup=false;eventRescan=false;eventRescanWindow=false;scan();
    };
    private final Runnable watchTask=()->watchForeground();
    private volatile SensorManager shakeSensors;
    private final Runnable shakeTimeout=()->stopShakeSensor();
    private AudioManager biliAudio;
    private int biliAudioWindow=-1;
    private AudioManager.AudioPlaybackCallback biliPlaybackCallback;
    private final SensorEventListener shakeMotion=new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent event) {
            shake.motion(event.values[0],event.values[1],event.values[2],SystemClock.uptimeMillis());
        }
        @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}
    };
    private final Runnable eventTask=()-> {
        EventInbox.Event e=events.take();if(e!=null)handleEvent(e.pkg,e.types,e.occurredAt,e.arrivedAt,e.cue);
    };
    private final BroadcastReceiver screenReceiver=new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent intent) {
            handler.post(()->resetEnvironment("屏幕状态变化："+intent.getAction()));
        }
    };
    @Override protected void onServiceConnected() {
        prefs=getSharedPreferences(LocalLog.PREFS,0);prefs.registerOnSharedPreferenceChangeListener(this);
        loadAdRules();connected=true;instance=this;refreshExclusions();
        ServiceRecovery.connected(this);
        serviceVersion="0.5.94";sessionStarted=new java.text.SimpleDateFormat("MM-dd HH:mm:ss",java.util.Locale.CHINA).format(new java.util.Date());
        AccessibilityServiceInfo info=getServiceInfo();
        frameAccess=canReadFrames(info);
        if(info!=null) {
            info.flags|=AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
                |AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            setServiceInfo(info);
            connectionDetails="能力="+info.getCapabilities()+"，标志="+info.flags+"，事件类型="+info.eventTypes;
        }
        realDiagnostic=prefs.getString("real_trace","尚未记录到真实应用的界面读取");
        adDiagnostic=prefs.getString("ad_trace","尚未记录到广告或跳过按钮");
        actionDiagnostic=prefs.getString("action_trace","尚无广告点击动作");
        visualDiagnostic=prefs.getString("visual_trace","尚未进行画面识别");
        readings=ReadingHistory.decode(prefs.getString("recent_reads",""));recentDiagnostics=readings.encode();
        handler.post(()-> {refreshShakeDestinations();resetEnvironment("系统连接无障碍服务，重新核验前台");});
        if(!receiverRegistered) {
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);
            if(Build.VERSION.SDK_INT>=33) registerReceiver(screenReceiver,f,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(screenReceiver,f);
            receiverRegistered=true;
        }
        prefs.edit().putLong("service_ui",SystemClock.elapsedRealtimeNanos()).apply();
        LocalLog.add(this,"JUMP "+serviceVersion+" 服务已连接 · "+connectionDetails+" · Android "+Build.VERSION.RELEASE+" · "+Build.MANUFACTURER+" "+Build.MODEL);
    }
    /** The home screen invokes this only after the user confirms disabling the service. */
    static boolean disableAccessibilityFromHome() {
        SkipService service=instance;
        if(service==null||!connected)return false;
        try {service.disableSelf();return true;}
        catch(RuntimeException error){return false;}
    }
    public static boolean hasFrameAccess(){SkipService service=instance;return service!=null&&service.frameAccess;}
    static String currentWorkload(){
        SkipService service=instance;
        return service==null?"服务未连接":"完整控件扫描="+service.treeReads+"，截图请求="+service.frameRequests;
    }
    private static boolean canReadFrames(AccessibilityServiceInfo info) {
        return Build.VERSION.SDK_INT>=30&&info!=null&&(info.getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT)!=0;
    }
    public static String currentReadings() {
        SkipService service=instance;
        return service==null?recentDiagnostics:service.readings.encode();
    }
    private boolean picaNoticeWatch(String pkg,long now) {
        return PicaVisual.trusted(pkg)&&(splashActions.noticeBudget()||!splashActions.finished())&&now>=enteredAt&&now-enteredAt<45000;
    }
    private boolean visualStartup(String pkg,long now) {
        return startupProbe.active(now)||DelayedAdWatch.active(pkg,splashActions.finished())||picaNoticeWatch(pkg,now);
    }
    private boolean visualStartup(long now){return visualStartup(foreground,now);}
    private void updateEventSubscription() {
        boolean enabled=!stopping&&prefs!=null&&prefs.getBoolean("running",true)&&interactive();
        acceptingEvents=enabled;
        AccessibilityServiceInfo info=getServiceInfo();
        frameAccess=canReadFrames(info);
        if(info!=null) {
            int types=enabled?EVENT_TYPES:0;
            if(enabled&&!shakeDestinations.isEmpty())types|=AccessibilityEvent.TYPE_VIEW_CLICKED;
            if(enabled&&"tv.danmaku.bili".equals(foreground)&&visualSelected(false))
                types|=AccessibilityEvent.TYPE_VIEW_CLICKED|AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED;
            if(info.eventTypes!=types) {info.eventTypes=types;setServiceInfo(info);}
            connectionDetails="能力="+info.getCapabilities()+"，标志="+info.flags+"，事件类型="+info.eventTypes;
        }
    }
    private void resetEnvironment(String reason) {
        cancel(reason);foreground="";sparseProbeWait=false;
        updateEventSubscription();scheduleWatch();if(acceptingEvents)queue(30);
    }
    private boolean confirmedWork(long now) {
        return pending!=null||capturingVisual||visualFollowup.active(now)||pixelPairPending||wmTouchReview.active()
            ||timedClose.active()||now<adActiveUntil||adFocus.rapid(now);
    }
    private void watchForeground() {
        try {
            if(stopping||prefs==null)return;
            if(!prefs.getBoolean("running",true)){watchDiagnostic="总开关已关闭";return;}
            if(!interactive()){watchDiagnostic="屏幕关闭或已锁定，暂停观察";return;}
            if(busy||queued)return;
            if(watchActive(SystemClock.uptimeMillis())) {queue(0);return;}
            AccessibilityNodeInfo root=readRoot(false);
            if(root==null) {
                watchDiagnostic="前台窗口内容为空，未能确认画面归属；未提交点击";
                long now=SystemClock.uptimeMillis();
                if(!lastRealEventPkg.isEmpty()&&now-lastRealEventAt<3000) {
                    traceBase="应用："+lastRealEventPkg;traceInteresting=false;trace(lastRealEventPkg,watchDiagnostic,true);
                }
                return;
            }
            try {
                String pkg=str(root.getPackageName());
                if(deferTransition(root,SystemClock.uptimeMillis()))return;
                watchDiagnostic=(watchActive(SystemClock.uptimeMillis())?"启动/广告观察":"极省电观察（事件优先，30秒仅核验归属）")+"，窗口="+root.getWindowId()+"，应用="+pkg;
                if(MatchPolicy.diagnosticHost(pkg))watchDiagnostic="ChatGPT 对话页已排除广告检测，仅观察前台归属；窗口="+root.getWindowId();
                if(excludedPackage(pkg)||pkg.equals(getPackageName()))observeForeground(pkg,root.getWindowId(),SystemClock.uptimeMillis());
                else if(!pkg.equals(foreground)||visualEnabled(!"tv.danmaku.bili".equals(pkg))&&watchActive(SystemClock.uptimeMillis()))queue(0);
            } finally{root.recycle();}
        } catch(RuntimeException error){watchDiagnostic="前台观察异常："+error.getClass().getSimpleName();}
        finally{scheduleWatch();}
    }
    private boolean deferTransition(AccessibilityNodeInfo root,long now) {
        String observed=str(root.getPackageName());
        boolean verified=root.getWindowId()>=0&&metadataConfirmedWindow==root.getWindowId();
        boolean covered=WindowTransitionWatch.systemOverlay(observed);
        if(verified&&!foreground.equals(observed)&&displayId(root)==verifiedDisplay&&rememberAdInterruption(now)&&covered)
            tryCoveredAd(now);
        if(!windowTransition.defer(pending!=null||visualFollowup.active(now)||wmTouchReview.active(),verified,
            foreground,observed,now,adResume.active(foreground,now)))return false;
        resetPixelProofs();
        watchDiagnostic=windowTransition.overlay()?"系统浮层暂时遮住应用，等待原窗口重新出现后取新画面"
            :"前台归属变化，暂停触摸并短暂重读；等待稳定窗口，不复用旧目标";
        if(!visualPackage.isEmpty())visualStatus(watchDiagnostic);
        if(!windowTransition.overlay())queue(350);
        return true;
    }
    private boolean rememberAdInterruption(long now){
        if(verifiedWindow<0||verifiedSize==null||excludedPackage(foreground)||foreground.equals(getPackageName()))return false;
        boolean bili="tv.danmaku.bili".equals(foreground);
        boolean lastFrameContext=lastDiscovery!=null&&lastDiscovery.window==verifiedWindow&&lastDiscovery.pkg.equals(foreground)
            &&now>=lastDiscoveryAt&&now-lastDiscoveryAt<=2500
            &&visualEnabled(foreground,lastDiscovery.splash)&&!splashActions.finished();
        boolean biliPlayer=bili&&visualEnabled(false)&&(biliAudioWindow==verifiedWindow||renderProbes.pausePending(now));
        if(!biliPlayer&&!lastFrameContext&&!confirmedWork(now))return false;
        adResume.leave(foreground,verifiedWindow,verifiedDisplay,verifiedSize.x,verifiedSize.y,now);
        return adResume.active(foreground,now);
    }
    private boolean urgentWork(long now) {
        return confirmedWork(now);
    }
    private boolean watchActive(long now) {
        return !windowTransition.overlay()&&!excludedPackage(foreground)&&!foreground.equals(getPackageName())
            &&(pending!=null||visualFollowup.active(now)||wmTouchReview.active()||timedClose.active()
                ||!reminderIdle&&visualEnabled(!"tv.danmaku.bili".equals(foreground))&&(!splashActions.finished()&&startupProbe.active(now)||picaNoticeWatch(foreground,now)));
    }
    private void scheduleWatch() {
        if(stopping||prefs==null)return;
        if(eventRescan&&!busy) {
            long due=eventRescanAt;boolean window=eventRescanWindow;
            eventRescan=false;eventRescanWindow=false;
            queueWindow(Math.max(30,due-SystemClock.uptimeMillis()),window);
        }
        long now=SystemClock.uptimeMillis();boolean active=watchActive(now);
        long playerRead=biliPlayerReadAt(now);
        if(playerRead>=0)queueKnownRead(now,Math.max(playerRead,now+120),false);
        long delay=ScanPacing.watchDelay(prefs.getBoolean("running",true),interactive(),active);
        if(delay>=0&&active&&sparseProbeWait&&!confirmedWork(now)){
            long due=startupProbe.scanAt(now,visualReview.requestDelay(now,startupProbe.surfaceRetryPending()));
            delay=ScanPacing.startupWatch(due<0?-1:due-now,Math.max(0,enteredAt+StartupProbe.WINDOW-now));
        }
        handler.removeCallbacks(watchTask);
        if(delay>=0&&active&&queued&&queuedStartup)return; // the same scan will re-arm the watch
        if(delay>=0)handler.postDelayed(watchTask,delay);
        else watchDiagnostic="省电休眠：总开关关闭、熄屏或锁屏，不再定时读取窗口或画面";
    }
    private void refreshExclusions() {
        excluded.clear();
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for(ResolveInfo info:getPackageManager().queryIntentActivities(home,0))
            if(info.activityInfo!=null) excluded.add(info.activityInfo.packageName);
        InputMethodManager manager=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        for(InputMethodInfo info:manager.getEnabledInputMethodList()) excluded.add(info.getPackageName());
    }
    private boolean excludedPackage(String pkg) {
        return pkg.isEmpty()||ReadingHistory.isTransientUi(pkg)||MatchPolicy.diagnosticHost(pkg)||pkg.equals("android")||pkg.startsWith("com.android.")
            ||pkg.equals("com.google.android.permissioncontroller")||pkg.equals("com.google.android.packageinstaller")
            ||pkg.endsWith(".settings")||pkg.contains(".permissioncontroller")
            ||pkg.contains(".packageinstaller")||pkg.equals("com.miui.securitycenter")
            ||pkg.equals("com.huawei.systemmanager")||pkg.equals("com.coloros.safecenter")||excluded.contains(pkg)||userExcluded(pkg);
    }
    private boolean userExcluded(String pkg){
        return prefs!=null&&prefs.getStringSet(LocalLog.EXCLUDED,java.util.Collections.emptySet()).contains(pkg);
    }
    private void refreshShakeDestinations(){
        shakeDestinations.clear();
        if(!prefs.getBoolean(LocalLog.SHAKE,false))return;
        Intent browser=new Intent(Intent.ACTION_VIEW,Uri.parse("https://example.invalid/")).addCategory(Intent.CATEGORY_BROWSABLE);
        Intent store=new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+getPackageName()));
        int flags=android.content.pm.PackageManager.MATCH_DEFAULT_ONLY|android.content.pm.PackageManager.GET_RESOLVED_FILTER;
        for(ResolveInfo info:getPackageManager().queryIntentActivities(browser,flags))
            if(info.activityInfo!=null&&info.filter!=null&&info.filter.countDataAuthorities()==0)shakeDestinations.add(info.activityInfo.packageName);
        for(ResolveInfo info:getPackageManager().queryIntentActivities(store,flags))
            if(info.activityInfo!=null)shakeDestinations.add(info.activityInfo.packageName);
        shakeDestinations.remove(getPackageName());
    }
    private void armShake(String pkg,int window,long now){
        if(shakeDestinations.contains(pkg)||!shake.begin(pkg,window,now))return;
        stopShakeSensor();
        SensorManager manager=(SensorManager)getSystemService(SENSOR_SERVICE);
        Sensor accelerometer=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if(accelerometer!=null&&manager.registerListener(shakeMotion,accelerometer,SensorManager.SENSOR_DELAY_UI,handler)){
            shakeSensors=manager;handler.postDelayed(shakeTimeout,AdShake.OBSERVATION_MS);
        }
    }
    private void stopShakeSensor(){
        handler.removeCallbacks(shakeTimeout);
        if(shakeSensors!=null){shakeSensors.unregisterListener(shakeMotion);shakeSensors=null;}
    }
    private boolean returnFromShake(String pkg,AccessibilityNodeInfo root,long now){
        if(shakeDestinations.isEmpty()||!prefs.getBoolean(LocalLog.SHAKE,false))return false;
        int window=root.getWindowId();
        boolean landing=shakeSensors!=null&&metadataConfirmedWindow==window&&shakeDestinations.contains(pkg)
            &&!userExcluded(pkg)&&displayId(root)==Display.DEFAULT_DISPLAY;
        String source=shake.transition(pkg,window,landing,now);
        if(!shake.observing(now)&&shakeSensors!=null)stopShakeSensor();
        if(source.isEmpty()||userExcluded(source)||!stillForeground(pkg,window)||metadataConfirmedWindow!=window)return false;
        if(!performGlobalAction(GLOBAL_ACTION_BACK))return false;
        LocalLog.recordAction(this,source,"摇动后跳转 · 已发出返回",true);
        LocalLog.add(this,source+"：确认摇动后切换至 "+pkg+"，系统接受一次返回动作");
        return true;
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if(AdRules.KEY.equals(key)){
            loadAdRules();
            handler.post(()->resetEnvironment("广告规则已更新"));
        } else if(LocalLog.SHAKE.equals(key)){
            handler.post(()-> {refreshShakeDestinations();resetEnvironment("摇一摇设置变化");});
        } else if(LocalLog.EXCLUDED.equals(key)||key.equals("running")||key.equals("browsing")||key.equals("enhanced")||key.equals("gesture_retry")||key.equals("bili_visual")||key.equals("splash_visual")||key.equals("mode_reminder"))
            handler.post(()->resetEnvironment("功能设置变化"));
    }
    private void recordWindow(String pkg,int window){
        ReadingHistory.Entry token=readings.window(pkg,window,serviceVersion,System.currentTimeMillis());
        if(token!=null)handler.postDelayed(()->retryUnread(token,true),420);
    }
    private void retryUnread(ReadingHistory.Entry token,boolean first){
        if(stopping||!acceptingEvents||!readings.awaiting(token)||!interactive()
            ||!prefs.getBoolean("running",true)||excludedPackage(token.pkg))return;
        // A hint can only request discovery. Never revive a prior target or click behind an overlay.
        if(!busy&&!confirmedWork(SystemClock.uptimeMillis())){
            AccessibilityNodeInfo current=readRoot(false);
            if(current!=null)try{
                if(token.pkg.equals(str(current.getPackageName()))&&metadataConfirmedWindow==current.getWindowId()){
                    forceTreeRead=true;queueWindow(0,true);
                }
            }finally{current.recycle();}
        }
        if(first&&readings.awaiting(token))handler.postDelayed(()->retryUnread(token,false),850);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if(!acceptingEvents)return;
        eventCount++;
        final String eventPackage=event.getPackageName()==null?null:event.getPackageName().toString();
        final int type=event.getEventType();
        if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED||type==AccessibilityEvent.TYPE_WINDOWS_CHANGED
            ||type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED&&(event.getContentChangeTypes()&
                (AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED|AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED
                    |AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_TITLE))!=0)visualWindowRevision++;
        if(eventPackage!=null&&userExcluded(eventPackage)){
            int windowEvents=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOWS_CHANGED;
            if((type&windowEvents)!=0&&events.offer(eventPackage,type,event.getEventTime(),SystemClock.uptimeMillis(),false))
                handler.post(eventTask);
            return;
        }
        // The inbox deliberately merges rapid events. Keep a bounded diagnostic entry
        // before it can lose a short-lived owner. No tree, screenshot or click uses this hint.
        if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&ReadingHistory.recordSignal(eventPackage)
            &&!excludedPackage(eventPackage)&&prefs!=null&&prefs.getBoolean("running",true)&&interactive())
            recordWindow(eventPackage,event.getWindowId());
        boolean clicked=type==AccessibilityEvent.TYPE_VIEW_CLICKED;
        boolean bili="tv.danmaku.bili".equals(eventPackage),jm=DelayedAdWatch.jm(eventPackage);
        int changes=event.getContentChangeTypes();
        if(bili&&(type==AccessibilityEvent.TYPE_VIEW_SCROLLED||type==AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            ||type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED&&(changes==0||(changes&
                (AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE|AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
                    |AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION))!=0)))biliLayoutRevision++;
        boolean jump=JumpPromo.OWNER.equals(eventPackage);
        if(clicked&&!bili&&shakeSensors==null)return;
        long occurred=event.getEventTime(),arrived=SystemClock.uptimeMillis();
        int pauseOffset=bili?BiliPauseNotice.cueOffset(event.getContentDescription(),clicked):-1;
        boolean cue=!clicked&&(eventCue(event.getContentDescription(),jm,bili)||jump&&JumpPromo.caption(event.getContentDescription()));int texts=0;
        for(CharSequence value:event.getText()){
            if(++texts>8)break;
            if(!clicked)cue|=eventCue(value,jm,bili)||jump&&JumpPromo.caption(value);
            if(bili)pauseOffset=Math.max(pauseOffset,BiliPauseNotice.cueOffset(value,clicked));
        }
        boolean stateChanged=bili&&(type==AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            ||type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED&&(event.getContentChangeTypes()
                &(AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT|AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION))!=0);
        if(bili&&(clicked&&pauseOffset<0||stateChanged)){
            BiliPauseNotice.Playback playback=biliPlayerEvent(event);
            if(clicked&&playback!=BiliPauseNotice.Playback.UNKNOWN)pauseOffset=0;
            if(stateChanged&&playback.known()){
                int window=event.getWindowId();
                handler.post(()->{
                    long now=SystemClock.uptimeMillis();
                    if(biliScreenWindow==window&&visualEnabled(false)&&renderProbes.playerPaused(window,playback)
                        &&armBiliPause(window,occurred,now,RenderedPanelProbes.PauseSource.PLAYER_PAUSED))queueBiliPauseProbe(window,now);
                });
            }
        }
        if(pauseOffset>=0){
            int window=event.getWindowId();
            long pauseAt=occurred-pauseOffset;
            RenderedPanelProbes.PauseSource source=clicked?RenderedPanelProbes.PauseSource.PLAYER_CLICK
                :RenderedPanelProbes.PauseSource.COUNTDOWN;
            handler.post(()->{
                long now=SystemClock.uptimeMillis();
                if("tv.danmaku.bili".equals(foreground)&&visualEnabled(false)&&armBiliPause(window,pauseAt,now,source)){
                    queueBiliPauseProbe(window,now);
                }
            });
        }
        if(clicked){
            if(shakeSensors!=null)handler.post(()-> {shake.clicked(eventPackage,occurred);if(!shake.observing(SystemClock.uptimeMillis()))stopShakeSensor();});
            return;
        }
        if((type&AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)!=0&&WmSplashVisual.applies(eventPackage)) {
            handler.post(()->oopzOrigin.windowEvent(eventPackage,arrived));
        }
        if(events.offer(eventPackage,type,occurred,arrived,cue||pauseOffset>=0))handler.post(eventTask);
    }
    private BiliPauseNotice.Playback biliPlayerEvent(AccessibilityEvent event){
        int window=biliScreenWindow;Point size=biliScreen;
        if(event.getWindowId()!=window||size==null||!visualEnabled(false))return BiliPauseNotice.Playback.UNKNOWN;
        String type=str(event.getClassName());
        boolean button="android.widget.ImageButton".equals(type)||"android.widget.ImageView".equals(type)
            ||"android.widget.Button".equals(type)||"android.view.View".equals(type)||"android.widget.TextView".equals(type);
        boolean click=event.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED;
        if(!button&&!(click&&("android.widget.FrameLayout".equals(type)||"android.view.ViewGroup".equals(type)
            ||BiliPauseNotice.renderer(type))))return BiliPauseNotice.Playback.UNKNOWN;
        AccessibilityNodeInfo source=null;
        try {
            source=event.getSource();
            if(source==null||source.getWindowId()!=window||!source.isVisibleToUser()||!source.isClickable()
                ||!source.isEnabled()||source.isEditable()||source.isPassword()||source.isScrollable())
                return BiliPauseNotice.Playback.UNKNOWN;
            Rect bounds=new Rect();source.getBoundsInScreen(bounds);
            if(click&&BiliPauseNotice.playerSurfaceClick(type,size.x,size.y,bounds.left,bounds.top,bounds.right,bounds.bottom,biliNoticeArea))
                return BiliPauseNotice.Playback.UNLABELLED;
            if(!button||!BiliPauseNotice.playerButtonBounds(size.x,size.y,bounds.left,bounds.top,bounds.right,bounds.bottom,biliNoticeArea))
                return BiliPauseNotice.Playback.UNKNOWN;
            CharSequence text=source.getText(),description=source.getContentDescription();
            if(str(text).isEmpty()&&str(description).isEmpty())return BiliPauseNotice.Playback.UNLABELLED;
            return BiliPauseNotice.playbackState(text,description);
        } catch(RuntimeException ignored){return BiliPauseNotice.Playback.UNKNOWN;}
        finally{if(source!=null)source.recycle();}
    }
    private static boolean eventCue(CharSequence value,boolean jm,boolean bili){
        return TreeReadGate.cue(value)||jm&&value!=null&&value.length()<=120&&JmVisual.caption(value.toString())
            ||bili&&value!=null&&value.length()<=24&&("前往观看".contentEquals(value)||"关闭广告".contentEquals(value)||"关闭暂停广告".contentEquals(value));
    }
    private void handleEvent(String eventPackage,int type,long occurredAt,long arrivedAt,boolean cue) {
        if(prefs==null||!prefs.getBoolean("running",true)||!interactive())return;
        boolean window=(type&(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOWS_CHANGED))!=0;
        if(window){
            forceTreeRead=true;
            if(WindowTransitionWatch.systemOverlay(eventPackage))rememberAdInterruption(arrivedAt);
        }
        if((type&AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)!=0)oopzOrigin.windowEvent(eventPackage,arrivedAt);
        if(eventPackage==null) {
            // TYPE_WINDOWS_CHANGED often has no package; the scan validates the actual foreground root.
            burstUntil=Math.max(burstUntil,SystemClock.uptimeMillis()+1500);queueWindow(120,true);return;
        }
        String pkg=eventPackage;
        if(excludedPackage(pkg)||pkg.equals(getPackageName())) {
            // Observe actual foreground transitions without traversing excluded windows.
            if((type&(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOWS_CHANGED))!=0) {
                burstUntil=Math.max(burstUntil,SystemClock.uptimeMillis()+300);queueWindow(120,true);
            }
            return;
        }
        if(!pkg.equals(getPackageName())) {lastRealEventPkg=pkg;lastRealEventAt=arrivedAt;lastRealEventCreatedAt=occurredAt;}
        if(cue)forceTreeRead=true;
        long now=SystemClock.uptimeMillis();
        boolean urgent=cue||urgentWork(now)||ScanPacing.transition(pkg,foreground);
        if(window||urgent)burstUntil=Math.max(burstUntil,now+1500);
        // Merge ordinary content/scroll floods without delaying real window changes or confirmed ads.
        queueWindow(ScanPacing.eventDelay(window,urgent,(type&AccessibilityEvent.TYPE_VIEW_SCROLLED)!=0,ScanPacing.opening(enteredAt,now)),window||cue||ScanPacing.transition(pkg,foreground));
    }
    private void queueWindow(long delay,boolean window) {
        if(busy) {
            long due=SystemClock.uptimeMillis()+delay;
            if(!eventRescan||due<eventRescanAt)eventRescanAt=due;
            eventRescan=true;eventRescanWindow|=window;return;
        }
        // Content floods need no new full tree while the next permitted frame is still pending.
        // Real window transitions and native click reviews always bypass this small wait.
        long now=SystemClock.uptimeMillis();
        if(!window&&pending==null){
            long jmProbeAt=!DelayedAdWatch.jm(foreground)?-1
                :timedClose.active()?timedClose.nextProbeAt(now):timedClose.captionProbeAt(now);
            if(lightProbe!=null)delay=Math.max(delay,lightProbeAt-now);
            else if(jmProbeAt>now)delay=Math.max(delay,jmProbeAt-now);
            else if(pixelOnly)delay=Math.max(delay,Math.min(450,pixelDelay(now)));
        }
        long due=now+Math.max(delay,ScanPacing.minimum(urgentWork(now)||now<burstUntil,ScanPacing.opening(enteredAt,now))-(now-lastScan));
        if(!busy&&queued&&due<queuedFor){handler.removeCallbacks(scanTask);queued=false;}
        queue(delay);
    }
    private void queue(long delay) {
        if(!busy&&!queued&&prefs!=null&&prefs.getBoolean("running",true)) {
            queued=true;queuedStartup=false;long now=SystemClock.uptimeMillis();queuedAt=now;
            long wait=Math.max(delay,ScanPacing.minimum(urgentWork(now)||now<burstUntil,ScanPacing.opening(enteredAt,now))-(now-lastScan));queuedFor=now+wait;handler.postDelayed(scanTask,wait);
        }
    }
    private void queueStartupSlot(){
        long now=SystemClock.uptimeMillis(),due=startupProbe.scanAt(now,visualReview.requestDelay(now,startupProbe.surfaceRetryPending()));
        if(frameAccess&&due>=0)queueKnownRead(now,due,true);
    }
    private void queueKnownRead(long now,long due,boolean startup){
        if(busy||!acceptingEvents||prefs==null||!prefs.getBoolean("running",true)||!interactive())return;
        if(due<0||queued&&queuedFor<=due)return;
        if(queued)handler.removeCallbacks(scanTask);
        // Use the same scanner timer. The scan revalidates the current owner and evidence.
        queued=true;queuedStartup=startup;queuedAt=now;queuedFor=due;handler.postAtTime(scanTask,due);
    }
    private void cancel(){cancel("设置变更、系统中断或服务关闭");}
    private void cancel(String reason) {
        stopShakeSensor();shake.clear();
        watchBiliPlayback(-1);
        endVisualFollowup("识别停止或设置变化");
        if(wmTouchReview.active())actionStep(visualPackage,"WM_REVIEW_CANCELLED："+reason+"；已尝试="+wmTouchReview.attempts()+"；不代表广告已关闭");
        if(timedClose.active())visualStatus("观察结束：识别取消；"+timedClose.describe(SystemClock.uptimeMillis()));
        adFocus.reset();panelProbes.reset();webOverlayAttempt=-1;webAnchorProbes.reset();webFooterProbes.reset();renderProbes.reset();treeReadGate.reset();forceTreeRead=false;weakStartupEvidenceSeen=false;eventRescan=false;eventRescanWindow=false;pixelOnly=false;
        windowTransition.reset();adResume.clear();verifiedWindow=-1;lastDiscovery=null;flushDiagnostics();negativeFrames.clear();sparseProbeWait=false;reminderIdle=false;adActiveUntil=0;generation++;busy=false;queued=queuedStartup=false;finishPending();gate.observe(java.util.Collections.emptySet());burstUntil=0;resetPixelProofs();
        capturingVisual=false;visualReview.clearScene();timedClose.clear();splashActions.reset();wmTouchReview.reset();delayedWatch.reset();picaSequence=false;visualKind=SplashActions.NONE;visualPackage="";startupProbe.reset(SystemClock.uptimeMillis());
        oopzOrigin.reset();biliScreenWindow=-1;biliNoticeArea=null;verifiedPlayerContext=null;handler.removeCallbacksAndMessages(null);events.clear();scheduleWatch();
    }
    private void finishPending(){if(pending!=null){pending.close();pending=null;}}
    private static String str(CharSequence value) {return value==null?"":value.toString();}
    private boolean interactive() {
        PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
        KeyguardManager lock=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        return power.isInteractive()&&!lock.isKeyguardLocked();
    }
    private void diagnostic(String pkg,String reason) {
        long now=SystemClock.uptimeMillis();String key=pkg+reason;
        if(!key.equals(lastDiagnostic)||now-lastDiagnosticAt>20000) {
            lastDiagnostic=key;lastDiagnosticAt=now;LocalLog.add(this,pkg+"："+reason);
        }
    }
    private void scan() {
        lastScanStarted=SystemClock.uptimeMillis();
        try {if(!runLightProbe())scanInternal();}
        catch(RuntimeException error) {
            busy=false;finishPending();
            String message="读取流程异常："+error.getClass().getSimpleName()+" "+str(error.getMessage());
            if(message.length()>240)message=message.substring(0,240);
            if(!lastRealEventPkg.isEmpty()) {
                traceBase="应用："+lastRealEventPkg;traceInteresting=false;trace(lastRealEventPkg,message,true);diagnostic(lastRealEventPkg,message);
            }
        } finally {
            lastScanFinished=SystemClock.uptimeMillis();
            recoverBiliPauseProbe(lastScanFinished);
            scheduleWatch();
        }
    }
    private static boolean biliRenderedProbe(int lane){
        return lane==BILI_RENDERED_RESTART||lane==BILI_RENDERED_PAIR||lane==BILI_RENDERED_REFRESH||lane==BILI_RENDERED_RETRY;
    }
    private static boolean timedLightProbe(int lane){
        return biliRenderedProbe(lane)||lane==PANEL_OUTCOME||lane==WEB_ANCHOR_PAIR||lane==BILI_NOTICE_PAIR
            ||lane==BILI_NOTICE_REFRESH||lane==MINI_PROGRAM_PAIR||lane==CANVAS_PAIR;
    }
    private boolean runLightProbe(){
        if(lightProbe==null)return false;
        CapturePlan plan=lightProbe;int lane=lightLane;long now=SystemClock.uptimeMillis();
        if(lane==PANEL_OUTCOME&&!visualFollowup.current(plan.pkg,plan.window,now)){
            lightProbe=null;endVisualFollowup("底部面板复查到期");return false;
        }
        // Scheduled pairs still check the live window before asking for a new frame.
        if(forceTreeRead&&!timedLightProbe(lane)||busy||pending!=null||plan.generation!=generation
            ||!plan.pkg.equals(foreground)||!visualEnabled(plan.pkg,plan.splash)){
            lightProbe=null;
            if(biliRenderedProbe(lane)&&plan.pkg.equals(visualPackage)){
                resetPixelProofs();visualStatus("VISUAL_PAIR_CANCELLED：面板复核条件已变化，未点击");
            }
            return false;
        }
        long delay=Math.max(lightProbeAt-now,pixelDelay(now));
        if(delay>0){
            if(timedLightProbe(lane))queueKnownRead(now,now+delay,false);else queue(delay);
            return true;
        }
        lightProbe=null;
        if(!visualWindow(plan)){
            if(lane==JM_CLOCK)timedClose.clear("轻量取帧时窗口或显示区域变化");
            if(biliRenderedProbe(lane))visualStatus("VISUAL_PAIR_CANCELLED："+visualWindowMismatch+"；未点击");
            if(lane==PANEL_OUTCOME)endVisualFollowup(visualWindowMismatch);
            resetPixelProofs();return false;
        }
        now=SystemClock.uptimeMillis();
        if(lane==BILI_RENDERED_REFRESH||lane==BILI_NOTICE_REFRESH||lane==BILI_NOTICE_PAIR){
            boolean notice=lane!=BILI_RENDERED_REFRESH;
            long lastFrame=notice?biliPairProof.lastFrame():renderedPairProof.lastFrame();
            long pairEnd=lastFrame+VisualReview.MAX_PAIR_GAP;
            if(notice?lastFrame<0||now>=pairEnd||!renderProbes.canRefreshNotice(plan.window,now)
                :visualReview.pairedRefreshAt(now,lastFrame)<0){
                resetPixelProofs();visualStatus("画面复核超过配对或倒计时时限；未点击");return false;
            }
        }
        if(biliRenderedProbe(lane))visualStatus("VISUAL_PAIR_CAPTURE：前台窗口已复核，读取新的面板画面");
        lastScan=now;return captureVisual(plan,lane,now);
    }
    private void scheduleLightProbe(CapturePlan plan,int lane,long due,long now){
        // No extra capture budget: use the same scanner queue and the same capture rate limits.
        lightProbe=plan;lightLane=lane;lightProbeAt=due;
        if(timedLightProbe(lane))queueKnownRead(now,due,false);
        else queueWindow(Math.max(0,due-now),false);
    }
    private VisualReview.BiliContext discoveryPanel(CapturePlan plan,VisualFrame.Data frame,
                                                       List<AdMatcher.Node> nodes,long now){
        if(nodes==null||plan.context==null||metadataConfirmedWindow!=plan.window)return null;
        int x=frameX(plan,frame,frame.result.x),y=frameY(plan,frame,frame.result.y);
        int lx=frameX(plan,frame,frame.result.adLabelX),ly=frameY(plan,frame,frame.result.adLabelY);
        long due=visualReview.pairedRequestAt(now,frame.timestamp);
        VisualReview.BiliContext proof=plan.context.bindPanel(frame.timestamp,now,visualWindowRevision,biliLayoutRevision,x,y,lx,ly);
        if(proof==null||!proof.current(due,due+100,visualWindowRevision,biliLayoutRevision,x,y,lx,ly))return null;
        return BiliPanel.drawnTargetProblem(nodes,plan.size.x,plan.size.y,x,y,lx,ly).isEmpty()?proof:null;
    }
    private void prepareNoticePair(CapturePlan plan,int serial,int lane,VisualFrame.Data frame,long now){
        BiliPauseNotice.Area row=BiliPauseNotice.confirmationArea(frame.analysisWidth,frame.analysisHeight,frame.result);
        CapturePlan focused=plan.withReader((screenshot,full,negatives)->
            VisualFrame.analyzeBiliConfirmation(screenshot,negatives,row));
        prepareBiliPair(focused,serial,lane,frame,now);
    }
    private void prepareBiliPair(CapturePlan plan,int serial,int lane,VisualFrame.Data frame,long now){
        boolean notice=lane==BILI_NOTICE_PAIR||lane==BILI_NOTICE_REFRESH;
        long due=visualReview.pairedRequestAt(now,frame.timestamp);
        long deadline=notice?visualReview.biliNoticePrecheckDeadline(now,frame.timestamp,renderProbes.noticeDeadline(plan.window))
            :visualReview.biliPrecheckDeadline(now,frame.timestamp);
        if(deadline-now<30||lane==BILI_NOTICE_PAIR&&plan.context!=null
            &&plan.context.currentNotice(due,due+150,visualWindowRevision,biliLayoutRevision)){
            scheduleLightProbe(plan,lane,due,now);return;
        }
        int x=frameX(plan,frame,frame.result.x),y=frameY(plan,frame,frame.result.y);
        int labelX=frameX(plan,frame,frame.result.adLabelX),labelY=frameY(plan,frame,frame.result.adLabelY);
        CapturePlan reviewPlan=notice?plan.withoutContext():plan;
        busy=true;
        try {
            visionWorker.execute(()->{
                int windowRevision=visualWindowRevision,treeRevision=biliLayoutRevision;
                VisualReview.BiliContext checked=null;
                try {
                    if(plan.generation==generation&&serial==visualSerial&&visualEnabled(plan.pkg,plan.splash)
                        &&visualWindow(reviewPlan,frame,x,y,labelX,labelY,deadline)&&!frame.usedRecentContext
                        &&SystemClock.uptimeMillis()<deadline)
                        checked=checkedBiliAnchors(windowRevision,treeRevision,x,y,labelX,labelY);
                } catch(RuntimeException ignored) { /* The final live check remains available. */ }
                CapturePlan next=checked==null?plan:plan.checkedBili(checked);
                handler.post(()->{
                    if(plan.generation!=generation||serial!=visualSerial)return;
                    busy=false;
                    long ready=SystemClock.uptimeMillis();
                    scheduleLightProbe(next,lane,visualReview.pairedRequestAt(ready,frame.timestamp),ready);
                    scheduleWatch();
                });
            });
        } catch(java.util.concurrent.RejectedExecutionException ignored){
            busy=false;
            scheduleLightProbe(plan,lane,visualReview.pairedRequestAt(now,frame.timestamp),now);
        }
    }
    private VisualReview.BiliContext checkedBiliAnchors(int windowRevision,int treeRevision,int x,int y,int labelX,int labelY){
        return windowRevision==visualWindowRevision&&treeRevision==biliLayoutRevision
            ?new VisualReview.BiliContext(SystemClock.uptimeMillis(),windowRevision,treeRevision,x,y,labelX,labelY):null;
    }
    private void observeForeground(String pkg,int windowId,long now) {
        oopzOrigin.foreground(pkg,now,wmTouchReview.attempts());
        if(!pkg.equals(foreground)) {
            boolean updatePauseEvents="tv.danmaku.bili".equals(pkg)||"tv.danmaku.bili".equals(foreground);
            if(lightProbe!=null&&biliRenderedProbe(lightLane)&&lightProbe.pkg.equals(visualPackage))
                visualStatus("VISUAL_PAIR_CANCELLED：前台切换到 "+pkg+"；未点击");
            biliScreenWindow=-1;
            biliNoticeArea=null;verifiedPlayerContext=null;
            verifiedWindow=-1;lastDiscovery=null;
            watchBiliPlayback(-1);
            adFocus.reset();panelProbes.reset();webOverlayAttempt=-1;webAnchorProbes.reset();webFooterProbes.reset();renderProbes.reset();treeReadGate.reset();weakStartupEvidenceSeen=false;pixelOnly=false;
            windowTransition.reset();
            if(wmTouchReview.active())actionStep(visualPackage,"WM_REVIEW_CANCELLED："+(metadataConfirmedWindow==windowId?"交互元数据确认前台":"未确认的新归属持续超过短暂观察窗口，停止等待；读取由")+foreground+"变为"+pkg+"，当前窗口="+windowId+"；已尝试="+wmTouchReview.attempts()+"；停止复查，不代表广告已关闭");
            endVisualFollowup("真实前台已切换");
            flushDiagnostics();negativeFrames.clear();sparseProbeWait=false;reminderIdle=false;adActiveUntil=0;
            if(timedClose.active())visualStatus("观察结束：前台已切换；"+timedClose.describe(now));
            if(pending!=null){actionStep(pending.pkg,"前台应用变化，停止后续点击");diagnostic(pending.pkg,"前台应用变化，取消后续补点");finishPending();}
            generation++;busy=false;gate.observe(java.util.Collections.emptySet());foreground=pkg;enteredAt=now;resetPixelProofs();
            capturingVisual=false;visualReview.clearScene();timedClose.clear();splashActions.reset();wmTouchReview.reset();delayedWatch.reset();picaSequence=false;visualKind=SplashActions.NONE;visualPackage="";startupProbe.reset(now);
            if(updatePauseEvents)updateEventSubscription();
            douyuAdSeen=false;
            if("air.tv.douyu.android".equals(pkg)) {
                beginAction(pkg,windowId,"\n斗鱼启动采样，尚未提交本应用的点击动作");
                prefs.edit().putString("action_trace",actionDiagnostic).apply();
            }
        }
    }
    private void scanInternal() {
        if(busy||prefs==null||!prefs.getBoolean("running",true)) return;
        if(!interactive())return;
        long now=SystemClock.uptimeMillis();lastScan=now;scanStartedAt=now;rootReadMs=walkMs=matchMs=0;sparseProbeWait=false;
        if(!visualFollowup.active(now))endVisualFollowup("有限复查已到期");
        if(wmTouchReview.expire(now))actionStep(visualPackage,"WM_REVIEW_EXPIRED：有限观察时限已到，停止补点；实际关闭结果未核实");
        boolean oopzRead=WmSplashVisual.applies(foreground)||(WmSplashVisual.applies(lastRealEventPkg)&&now-lastRealEventAt<3000);
        boolean returning=adResume.active(foreground,now)||adResume.active(lastRealEventPkg,now);
        int readRevision=visualWindowRevision,readLayoutRevision=biliLayoutRevision;
        AccessibilityNodeInfo root=readRoot(pending==null&&!oopzRead&&!returning&&!renderProbes.pausePending(now)
            &&biliPlayerReadAt(now)<0&&!treeReadGate.recent(now));
        rootReadMs=SystemClock.uptimeMillis()-now;
        if(root==null) {
            wmTouchReview.pause(SystemClock.uptimeMillis());
            if(!lastRealEventPkg.isEmpty()&&now-lastRealEventAt<2500) {
                traceBase="应用："+lastRealEventPkg;traceInteresting=false;trace(lastRealEventPkg,"收到该应用事件，但窗口内容读取为空",false);
            }
            if(now<burstUntil) queue(250);
            return;
        }
        String pkg=str(root.getPackageName());
        if(!pkg.equals(foreground)&&metadataConfirmedWindow==root.getWindowId()&&!excludedPackage(pkg))
            recordWindow(pkg,root.getWindowId());
        if(deferTransition(root,now)){root.recycle();return;}
        observeForeground(pkg,root.getWindowId(),now);
        if(returnFromShake(pkg,root,now)){root.recycle();queue(120);return;}
        if(!visualFollowup.current(pkg,root.getWindowId(),now))endVisualFollowup("原窗口已变化");
        watchDiagnostic=(watchActive(now)?"启动/广告按需观察":"极省电观察（事件优先，30秒仅核验归属）")+"，窗口="+root.getWindowId()+"，应用="+pkg;
        startupProbe.window(root.getWindowId(),now);
        if(excludedPackage(pkg)||pkg.equals(getPackageName())){root.recycle();return;}
        List<AccessibilityNodeInfo> refs=new ArrayList<>();
        List<AdMatcher.Node> snapshot=new ArrayList<>();
        traceBase="应用："+pkg;traceInteresting=false;
        try {
            if(pending!=null&&probeOriginalTarget(pkg,root.getWindowId()))return;
            Point size=screenSize(root);
            if(size.x<=0||size.y<=0) return;
            if(metadataConfirmedWindow==root.getWindowId()){
                verifiedWindow=root.getWindowId();verifiedDisplay=displayId(root);verifiedSize=size;
            } else verifiedWindow=-1;
            renderProbes.window(root.getWindowId());
            if("tv.danmaku.bili".equals(pkg)){
                if(biliScreenWindow!=root.getWindowId()||metadataConfirmedWindow!=root.getWindowId()
                    ||biliScreen==null||!size.equals(biliScreen)){
                    biliNoticeArea=null;verifiedPlayerContext=null;
                }
                if(metadataConfirmedWindow==root.getWindowId()){
                    biliScreen=size;biliScreenWindow=root.getWindowId();
                } else biliScreenWindow=-1;
                if(biliAudioWindow>=0&&biliAudioWindow!=biliScreenWindow)watchBiliPlayback(-1);
                if(tryResumedBili(pkg,root,size))return;
                VisualReview.Context recentPlayer=verifiedPlayerContext;
                if(recentPlayer!=null&&!recentPlayer.currentNotice(now,now,visualWindowRevision,biliLayoutRevision))
                    recentPlayer=null;
                if(tryBiliPauseFrame(pkg,root,size,recentPlayer,null))return;
                if(!forceTreeRead&&tryBiliPlayerRead(pkg,root,size,null))return;
            } else if(verifiedWindow>=0&&adResume.returning(pkg,verifiedWindow,verifiedDisplay,size.x,size.y,SystemClock.uptimeMillis())){
                announceAdResume(pkg,adResume.consume(pkg));
                forceTreeRead=true;
                if(visualEnabled(pkg,true)&&!splashActions.finished())startupProbe.evidence(SystemClock.uptimeMillis());
            }
            long at=SystemClock.uptimeMillis(),planned=startupProbe.delay(at);
            boolean launchProbing=!splashActions.finished()&&visualEnabled(!"tv.danmaku.bili".equals(pkg));
            long panelRead="tv.danmaku.bili".equals(pkg)?panelProbes.treeDelay(root.getWindowId(),at)
                :WebAnchorVisual.WIKI.equals(pkg)?webFooterProbes.treeDelay(root.getWindowId(),at):-1;
            boolean panelDue=("tv.danmaku.bili".equals(pkg)&&panelProbes.delay(root.getWindowId(),at)==0
                    ||WebAnchorVisual.WIKI.equals(pkg)&&(webAnchorProbes.delay(root.getWindowId(),at)==0
                        ||webFooterProbes.delay(root.getWindowId(),at)==0))
                &&visualEnabled(pkg,false)&&pixelDelay(at)==0;
            boolean jmDue=DelayedAdWatch.jm(pkg)&&timedClose.captionDue(root.getWindowId(),at);
            long treeDelay=treeReadGate.delay(pkg,root.getWindowId(),displayId(root),size.x,size.y,at,forceTreeRead||confirmedWork(at)||launchProbing&&planned==0||panelRead==0||panelDue||jmDue,ScanPacing.opening(enteredAt,at));
            if(treeDelay>0){
                watchDiagnostic="同窗口控件读取已合并，剩余="+treeDelay+"ms；仍核验真实前台；窗口="+root.getWindowId()+"，应用="+pkg;
                queue(treeDelay);
                if(launchProbing&&planned>0)queueStartupSlot();
                if(panelRead>0)queueKnownRead(at,at+panelRead,false);
                return;
            }
            forceTreeRead=false;
            treeReads++;
            // Virtual full-screen parent distinguishes a real dialog window from a whole application page.
            refs.add(null);snapshot.add(new AdMatcher.Node(-1,0,0,size.x,size.y,"",""));
            refs.add(root);snapshot.add(capture(root,0,pkg));
            long walkStarted=SystemClock.uptimeMillis();
            boolean complete=readPage(pkg,size,refs,snapshot,1,Long.MAX_VALUE,false);
            walkMs=SystemClock.uptimeMillis()-walkStarted;
            treeReadGate.readFinished(pkg,root.getWindowId(),displayId(root),size.x,size.y,SystemClock.uptimeMillis());
            if(!complete) {renderProbes.watchUnlabelledPlayer(false,0);watchBiliPlayback(-1);traceBase="应用："+pkg;trace(pkg,"页面控件数达到上限，本次不点击",false);diagnostic(pkg,"页面控件过多，本次未执行点击");return;}
            if(AdMatcher.sensitive(snapshot)) {renderProbes.watchUnlabelledPlayer(false,0);watchBiliPlayback(-1);finishPending();if(wmTouchReview.active())wmTouchReview.stop();resetPixelProofs();endVisualFollowup("当前页面暂停自动处理");traceBase="应用："+pkg;trace(pkg,"检测到密码/付款确认等内容，暂停处理",false);return;}
            now=SystemClock.uptimeMillis();
            long matchStarted=now;
            ModeReminder.Result reminder=prefs.getBoolean("mode_reminder",true)?ModeReminder.find(snapshot,size.x,size.y):ModeReminder.none();
            reminderIdle=reminder.present;
            boolean bili="tv.danmaku.bili".equals(pkg);
            boolean biliAd=bili&&!reminder.present&&prefs.getBoolean("browsing",true);
            boolean visualPanel=biliAd&&visualEnabled(false);
            AdMatcher.Node inlineRow=visualPanel?BiliPanel.inlinePlayerRow(snapshot,size.x,size.y):null;
            boolean newInlineCard=renderProbes.observeInlineCard(inlineRow!=null);
            boolean detailPage=visualPanel&&BiliPanel.videoDetailPage(snapshot,size.x,size.y);
            biliNoticeArea=visualPanel?BiliPanel.pauseNoticeArea(snapshot,size.x,size.y,inlineRow):null;
            int window=root.getWindowId();
            boolean verifiedPlayer=visualPanel&&metadataConfirmedWindow==window&&(biliNoticeArea!=null||detailPage);
            boolean newDetailPage=renderProbes.observeVideoPage(verifiedPlayer);
            boolean drawnSheet=visualPanel&&BiliPanel.hasDrawnSheetCue(snapshot,size.x,size.y);
            if(visualPanel)renderProbes.observeSheet(drawnSheet,now);
            if(bili)watchBiliPlayback(visualPanel&&metadataConfirmedWindow==window?window:-1);
            BiliPauseNotice.Playback playback=verifiedPlayer?BiliPauseNotice.readPlayback(snapshot,size.x,size.y,biliNoticeArea)
                :BiliPauseNotice.Playback.UNKNOWN;
            renderProbes.watchUnlabelledPlayer(verifiedPlayer&&!drawnSheet&&!playback.known()
                &&size.y>=size.x*1.4&&size.y<=size.x*3.0,now);
            if(bili)verifiedPlayerContext=null;
            if(visualPanel&&metadataConfirmedWindow==window){
                int offset=BiliPauseNotice.treeCueOffset(snapshot,size.x,size.y);
                boolean justPaused=renderProbes.playerPaused(window,playback);
                RenderedPanelProbes.PauseSource source=offset>=0?RenderedPanelProbes.PauseSource.COUNTDOWN
                    :justPaused?RenderedPanelProbes.PauseSource.PLAYER_PAUSED
                    :newInlineCard?RenderedPanelProbes.PauseSource.INLINE_CARD:RenderedPanelProbes.PauseSource.VIDEO_PAGE;
                if(offset>=0||justPaused||newInlineCard||newDetailPage)armBiliPause(root.getWindowId(),now-Math.max(0,offset),now,source);
                if(tryNativeBiliNotice(pkg,root,size,snapshot,refs,now))return;
                VisualReview.Context context=readRevision==visualWindowRevision&&readLayoutRevision==biliLayoutRevision
                    ?new VisualReview.Context(now,readRevision,readLayoutRevision):null;
                if(verifiedPlayer)verifiedPlayerContext=context;
                if(tryBiliPauseFrame(pkg,root,size,context,snapshot)||tryBiliPlayerRead(pkg,root,size,context))return;
            }
            BiliPanel.Inspection panelReview=biliAd?BiliPanel.inspect(snapshot,size.x,size.y,visualPanel):BiliPanel.Inspection.NONE;
            BiliPanel.Hint panel=panelReview.hint;
            boolean nativePanelEvidence=panelReview.nativeEvidence;
            boolean drawnPanelContext=panelReview.pixelLabelContext;
            boolean panelEvidence=nativePanelEvidence||drawnPanelContext;
            boolean nativeBlocked=DelayedAdWatch.jm(pkg)||MatchPolicy.requiresVisualSkip(pkg)||oopzOrigin.delegated(pkg,now)||WmSplashVisual.hasControl(snapshot);
            boolean genericPanel=!bili&&!reminder.present&&!nativeBlocked&&visualEnabled(pkg,false)&&!PicaVisual.trusted(pkg);
            boolean blankPanelWindow=visualPanel&&metadataConfirmedWindow==root.getWindowId()&&!startupProbe.active(now);
            int renderedControls=(visualPanel||genericPanel)&&!panelEvidence
                ?RenderedAdPanel.visibleControls(snapshot,size.x,size.y,blankPanelWindow):0;

            int nativePause=biliAd&&!nativeBlocked?BiliPanel.nativePauseClose(snapshot,size.x,size.y):-1;
            NativeSplashSkip.Target splash=!nativeBlocked&&!reminder.present&&nativePause<0
                ?NativeSplashSkip.inspect(snapshot,size.x,size.y,startupProbe.active(now),pkg):NativeSplashSkip.NONE;
            int provenSplash=splash.index;
            if(!shakeDestinations.isEmpty()&&prefs.getBoolean(LocalLog.SHAKE,false)){
                boolean ad=!reminder.present&&(provenSplash>=0||nativePause>=0||panel!=null
                    ||startupProbe.active(now)&&AdSurface.present(snapshot,size.x,size.y));
                if(ad&&metadataConfirmedWindow==root.getWindowId()&&displayId(root)==Display.DEFAULT_DISPLAY)armShake(pkg,root.getWindowId(),now);
                else if(shake.observing(now)){shake.clicked(pkg,now);stopShakeSensor();}
            }
            if(bili&&panelProbes.observe(root.getWindowId(),panelEvidence||panel!=null||nativePause>=0,panel!=null,now)&&!visualFollowup.active(now))visualReview.clearScene();
            if(bili) {
                long panelReadDelay=panelProbes.treeDelay(root.getWindowId(),now);
                if(panelReadDelay>=0)queueKnownRead(now,now+panelReadDelay,false);
            }
            boolean panelAttempted=bili&&panelProbes.attemptedIn(root.getWindowId());
            String focusCue=reminder.present?"":panel!=null&&panelProbes.delay(root.getWindowId(),now)>=0?"panel:"+panel.key()
                :!"tv.danmaku.bili".equals(pkg)&&visualStartup(pkg,now)&&CanvasSkipVisual.nodeAd(snapshot,size.x,size.y)?"startup-ad":"";
            if(!visualEnabled(!"tv.danmaku.bili".equals(pkg)))focusCue="";
            adFocus.observe(pkg,root.getWindowId(),focusCue,now);
            if(reminder.present) {
                resetPixelProofs();endVisualFollowup("当前页面已有模式提醒");
                if(pending!=null&&!pending.reminder){actionStep(pending.pkg,"模式提醒覆盖当前页面，取消旧广告目标复查");finishPending();}
            }
            List<Integer> choices;
            if(reminder.present)choices=reminder.index>=0?java.util.Collections.singletonList(reminder.index):java.util.Collections.emptyList();
            else if(nativeBlocked)choices=java.util.Collections.emptyList();
            else if(nativePause>=0&&(!panelAttempted||pending!=null&&pending.nativePause))choices=java.util.Collections.singletonList(nativePause);
            else {
                choices=AdMatcher.candidates(snapshot,size.x,size.y,startupProbe.active(now),prefs.getBoolean("browsing",true),prefs.getBoolean("enhanced",true),pkg,provenSplash);
                if(biliAd&&!choices.isEmpty())choices.removeIf(i->(i==nativePause||AdMatcher.biliSheetClose(snapshot,i,size.x,size.y))
                    &&(panelAttempted&&pending==null||!verifiedBiliClose(panel,snapshot.get(i))));
            }
            AdRules activeRules=adRules;
            AdRules.Hit extra=null;
            if(choices.isEmpty()&&!reminder.present&&!nativeBlocked&&provenSplash!=NativeSplashSkip.CONFLICT
                &&nativePause<0&&metadataConfirmedWindow==root.getWindowId()&&displayId(root)==Display.DEFAULT_DISPLAY){
                extra=activeRules.find(pkg,snapshot,size.x,size.y,startupProbe.active(now),prefs.getBoolean("browsing",true));
                if(extra!=null)choices=java.util.Collections.singletonList(extra.index);
            }
            matchMs=SystemClock.uptimeMillis()-matchStarted;
            if(reminder.present)adActiveUntil=reminder.index>=0&&prefs.getBoolean("gesture_retry",true)&&gate.allows(fingerprint(pkg,snapshot.get(reminder.index)),now)?now+2000:0;
            else if(pending==null&&!visualFollowup.active(now)&&!pixelPairPending)adActiveUntil=0;
            if("tv.danmaku.bili".equals(pkg)&&AdMatcher.biliAdHint(snapshot)&&!pkg.equals(actionPackage)&&pending==null) {
                beginAction(pkg,root.getWindowId(),"\n读到广告相关内容，尚未提交本应用的点击动作");
                prefs.edit().putString("action_trace",actionDiagnostic).apply();
            }
            traceBase=snapshotTrace(pkg,snapshot,choices,size,startupProbe.active(now),reminder,splash)+"\n当前窗口ID="+root.getWindowId()
                +(bili?"\nB站面板探测：当前证据="+(nativePanelEvidence?"原生广告布局或局部标签":drawnPanelContext?"需画面核对广告字样"
                    :renderedControls>0?"绘制层或无文字窗口，有限取帧核验":"未满足")
                    +"；播放器无状态补查次数="+renderProbes.playerPreviewCount():"")
                +"\n扫描调度：方式="+(scanFromStartup?"开屏探测到点直达":"事件或普通观察")+"，等待="+queueWaitMs+"ms，超过计划="+queueLateMs+"ms；短时广告跟踪="+adFocus.rapid(now)
                +"\n读取耗时：根窗口="+rootReadMs+"ms，遍历="+walkMs+"ms，匹配="+matchMs+"ms，本次已用="+(SystemClock.uptimeMillis()-scanStartedAt)+"ms"
                +(pkg.equals(lastRealEventPkg)?"\n最近事件：产生至到达="+(lastRealEventCreatedAt>0?lastRealEventAt-lastRealEventCreatedAt:-1)
                    +"ms，到达至本次开始="+(scanStartedAt-lastRealEventAt)+"ms（事件年龄，非排队耗时）":"");
            trace(pkg,choices.isEmpty()?"未找到符合规则的按钮":"找到候选，继续校验点击条件",false);
            Pending review=pending;
            boolean targetVisible=gate.observe(snapshot,node->node.visible?fingerprint(pkg,node):null,review==null?null:review.key);
            now=SystemClock.uptimeMillis();
            if(review!=null&&reviewClick(pkg,snapshot,choices,targetVisible,root.getWindowId(),refs,size,provenSplash))return;
            int selected=-1;
            for(int index:choices) if(gate.allows(fingerprint(pkg,snapshot.get(index)),now)) {selected=index;break;}
            if(selected<0) {
                pixelOnly=false;
                if(reminder.present){trace(pkg,"模式提醒："+reminder.reason+"；未重复点击或请求画面",false);return;}
                if(provenSplash==NativeSplashSkip.CONFLICT){resetPixelProofs();trace(pkg,"原生开屏证据冲突或当前页面不适用；不以坐标替代",false);return;}
                if(choices.isEmpty()&&pending==null){
                    if(tryWebAnchor(pkg,root,size,snapshot,readRevision))return;
                    CanvasSkipVisual.LabelHint label=!bili&&!nativeBlocked&&visualEnabled(true)&&metadataConfirmedWindow==root.getWindowId()
                        ?CanvasSkipVisual.labelHint(pkg,visualStartup(pkg,now),snapshot,size.x,size.y):null;
                    if(label==null&&genericPanel&&tryRenderedPanel(pkg,root,size,renderedControls))return;
                    if(tryVisual(pkg,root,size,snapshot,panel,panelEvidence,drawnPanelContext,bili?renderedControls:0,readRevision,readLayoutRevision,label))return;
                }
                if(!choices.isEmpty())trace(pkg,"候选被防重复或频率限制拦截",false);
                if(choices.isEmpty()) for(AdMatcher.Node node:snapshot) if(node.evidence()) {
                    diagnostic(pkg,"发现广告标识，未找到符合条件的跳过或关闭按钮");break;
                }
                return;
            }
            pixelOnly=false;
            AccessibilityNodeInfo target=refs.get(selected);AdMatcher.Node node=snapshot.get(selected);
            boolean webAdClose=AdMatcher.webAdDismissButton(node);
            boolean nativePauseTarget=selected==nativePause;
            boolean biliOwnTarget=nativePauseTarget||biliAd&&verifiedBiliClose(panel,node);
            boolean nativeSplash=!nativePauseTarget&&selected==provenSplash;
            boolean timerGesture=nativeSplash&&splash.timerImage>=0&&!node.clickable;
            boolean gestureAllowed=prefs.getBoolean("gesture_retry",true);
            if(timerGesture&&!gestureAllowed){trace(pkg,"全屏广告倒计时标签需要模拟触摸，但此开关已关闭，未点击",false);return;}
            if((nativeSplash||biliOwnTarget)&&displayId(root)!=Display.DEFAULT_DISPLAY){trace(pkg,"当前显示屏不支持这条原生广告操作，未点击",false);return;}
            if(extra==null&&!targetStillMatches(target,pkg,fingerprint(pkg,node))) {trace(pkg,"候选刷新失败或文字/描述/位置/状态已变化，等待重读",false);return;}
            if(nativeSplash&&(!startupProbe.active(SystemClock.uptimeMillis())||!NativeSplashSkip.currentControl(node,capture(target,0,pkg),size.x,size.y,pkg))){trace(pkg,"原生开屏当前文字、可点击状态或观察阶段复查未通过，未提交点击",false);return;}
            if(biliOwnTarget) {
                AdMatcher.Node refreshed=capture(target,0,pkg);
                if(!(nativePauseTarget?BiliPanel.currentNativePauseControl(refreshed):verifiedBiliClose(panel,refreshed))){
                    trace(pkg,"B站暂停广告关闭按钮刷新后已变化，未点击",false);return;
                }
            }
            Rect current=new Rect();target.getBoundsInScreen(current);
            if(current.left!=node.left||current.top!=node.top||current.right!=node.right||current.bottom!=node.bottom) {trace(pkg,"按钮位置变化，等待重新读取",false);return;}
            if(timerGesture){
                AccessibilityNodeInfo image=refs.get(splash.timerImage);
                if(!image.refresh()||image.getWindowId()!=root.getWindowId()
                    ||!NativeSplashSkip.currentTimerImage(snapshot.get(splash.timerImage),capture(image,0,pkg),node,size.x,size.y,pkg)){
                    trace(pkg,"全屏广告图复查失败，未提交倒计时标签触摸",false);return;
                }
            }
            if(extra==null&&!stillForeground(pkg,root.getWindowId())) {trace(pkg,"前台应用或窗口复查失败，未执行点击",false);return;}
            if(webAdClose&&(metadataConfirmedWindow!=root.getWindowId()||!target.isClickable())){
                trace(pkg,"网页广告关闭控件或前台窗口未通过复查，未点击",false);return;
            }
            if(extra!=null){
                AdMatcher.Node marker=null;
                if(extra.marker>=0){
                    AccessibilityNodeInfo m=refs.get(extra.marker);
                    if(!m.refresh()||m.getWindowId()!=root.getWindowId()||!pkg.equals(str(m.getPackageName()))){
                        trace(pkg,"广告标志已变化，未点击",false);return;
                    }
                    marker=capture(m,0,pkg);
                    if(!fingerprint(pkg,snapshot.get(extra.marker)).equals(fingerprint(pkg,marker))){
                        trace(pkg,"广告标志或位置已变化，未点击",false);return;
                    }
                }
                if(!targetStillMatches(target,pkg,fingerprint(pkg,node))||!pkg.equals(str(target.getPackageName()))
                    ||target.getWindowId()!=root.getWindowId()||!stillForeground(pkg,root.getWindowId())
                    ||metadataConfirmedWindow!=root.getWindowId()||readRevision!=visualWindowRevision||activeRules!=adRules
                    ||!prefs.getBoolean("running",true)||!extra.current(capture(target,0,pkg),marker,size.x,size.y,
                        startupProbe.active(SystemClock.uptimeMillis()),prefs.getBoolean("browsing",true))){
                    trace(pkg,"广告规则或窗口已变化，未点击",false);return;
                }
            }
            boolean dismissMode=reminder.present&&reminder.index==selected;
            if(dismissMode&&!reminderWindow(pkg,root.getWindowId(),size,fingerprint(pkg,node))){trace(pkg,"模式提醒：当前窗口、标题、说明、按钮或模拟触摸开关复查未通过，未操作",false);return;}
            boolean explicitLabel=extra==null&&!nativeSplash&&AdMatcher.explicitSplashSkip(node,size.x,size.y,startupProbe.active(SystemClock.uptimeMillis()));
            if(explicitLabel&&!gestureAllowed) {trace(pkg,"明确跳过广告标签需要模拟触摸，但此开关已关闭，未点击",false);return;}
            now=SystemClock.uptimeMillis();gate.record(fingerprint(pkg,node),now);busy=true;
            pending=new Pending(pkg,fingerprint(pkg,node),traceBase,root.getWindowId(),now,target,dismissMode,nativeSplash,nativePauseTarget,webAdClose);
            beginAction(pkg,root.getWindowId(),"\n目标位置="+current.toShortString());
            if(extra!=null){
                pending.ruleOnly=true;
                actionDiagnostic+="\n目标方式="+extra.source();
            } else if(dismissMode)actionDiagnostic+="\n目标方式=关闭模式提醒弹窗，仅触摸明确中性按钮";
            else if(timerGesture)actionDiagnostic+="\n目标方式=当前全屏广告图与右上角倒计时标签核验，直接触摸标签";
            else if(nativeSplash)actionDiagnostic+="\n目标方式=原生开屏跳过文字、当前按钮和独立开屏证据核验，不等待画面探测，不调用父节点";
            else if(nativePauseTarget)actionDiagnostic+="\n目标方式=B站暂停广告区域内唯一且语义明确的关闭按钮，仅操作按钮本身";
            else if(webAdClose)actionDiagnostic+="\n目标方式=网页广告内语义明确的关闭按钮";
            else if("tv.danmaku.bili".equals(pkg))actionDiagnostic+="\n目标方式="+(AdMatcher.biliCloseControl(node)?"关闭文字或ID语义":"广告面板顶部图标结构推断");
            actionStep(pkg,"识别和前台复查通过；本次读取至动作="+(now-scanStartedAt)+"ms，候选采样距动作="+(now-node.sampledAt)
                +"ms，最近本应用事件到达距动作="+(pkg.equals(lastRealEventPkg)?now-lastRealEventAt:-1)+"ms");
            if(extra!=null){
                boolean accepted=target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                actionStep(pkg,accepted?"NATIVE_ACCEPTED：系统接受按钮点击，等待复查":"NATIVE_REJECTED：按钮拒绝操作，未尝试其他位置");
                if(accepted)clicked(pkg,extra.source());
                else{busy=false;finishPending();trace(pkg,"广告按钮未接受点击",true);}
                return;
            }
            if(dismissMode){trace(pkg,"模式提醒标题、说明与唯一中性按钮复查通过，只关闭提醒",true);tap(pkg,current,"模式提醒关闭");return;}
            if(biliOwnTarget){panelProbes.attempted(root.getWindowId());renderProbes.finishPause();}
            if(nativeSplash){
                resetPixelProofs();visualFollowup.clear();visualPackage=pkg;visualSplash=!"tv.danmaku.bili".equals(pkg);visualInteresting=true;
                visualStatus("原生开屏跳过：当前文字、ID、全屏布局与真实窗口核验通过，本次不请求截图");
            }
            if(timerGesture){
                splashActions.mark(SplashActions.SKIP);
                trace(pkg,"倒计时标签与同窗口全屏广告图均已复查，直接触摸标签中心",true);
                tap(pkg,current,"开屏广告倒计时标签触摸");return;
            }
            if(!webAdClose&&(explicitLabel||MatchPolicy.preferGesture(pkg,node.text,node.desc,node.id,false,gestureAllowed))) {
                if(pending!=null&&!explicitLabel&&!nativeSplash)pending.review.allowNativeFallback();
                if(nativeSplash)splashActions.mark(SplashActions.SKIP);
                trace(pkg,explicitLabel?"明确跳过广告文字与位置复查通过，直接触摸标签，不调用父节点":"识别完成，采用该应用的优先手势策略",true);
                tap(pkg,current,explicitLabel?"跳过广告文字触摸":"优先手势");return;
            }
            boolean accepted=target.isClickable()&&target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            if(!accepted&&!nativeSplash&&!biliOwnTarget&&!webAdClose)accepted=clickParent(target,pkg,current,size);
            actionStep(pkg,accepted?"NATIVE_ACCEPTED：系统接受控件操作，尚未确认跳过":"NATIVE_REJECTED：控件操作未接受");
            if(accepted) {if(nativeSplash)splashActions.mark(SplashActions.SKIP);clicked(pkg,"控件点击");}
            else if(prefs.getBoolean("gesture_retry",true)){if(nativeSplash)splashActions.mark(SplashActions.SKIP);tap(pkg,current,"控件拒绝后的手势");}
            else {busy=false;finishPending();diagnostic(pkg,"控件未接受点击，手势补点已关闭");}
        } catch(RuntimeException error) {
            busy=false;finishPending();
            String message="界面读取中断："+error.getClass().getSimpleName()+" "+str(error.getMessage());
            if(message.length()>240)message=message.substring(0,240);
            trace(pkg,message,true);
            diagnostic(pkg,message);
        } finally {
            if(refs.isEmpty()) root.recycle();
            for(AccessibilityNodeInfo n:refs) if(n!=null) n.recycle();
            if(!busy&&!sparseProbeWait&&SystemClock.uptimeMillis()<burstUntil) queue(ScanPacing.followup(confirmedWork(SystemClock.uptimeMillis())));
        }
    }
    private Point screenSize(AccessibilityNodeInfo root) {
        DisplayManager manager=(DisplayManager)getSystemService(DISPLAY_SERVICE);
        int displayId=Display.DEFAULT_DISPLAY;
        if(Build.VERSION.SDK_INT>=30) {
            AccessibilityWindowInfo window=root.getWindow();
            try {if(window!=null)displayId=window.getDisplayId();}finally {if(window!=null)window.recycle();}
        }
        Display display=manager==null?null:manager.getDisplay(displayId);Point size=new Point();
        if(display!=null)display.getRealSize(size);
        if(size.x<=0||size.y<=0) {Rect b=new Rect();root.getBoundsInScreen(b);size.set(b.right,b.bottom);}
        return size;
    }
    private String snapshotTrace(String pkg,List<AdMatcher.Node> nodes,List<Integer> choices,Point size,boolean startup,ModeReminder.Result reminder,NativeSplashSkip.Target splash) {
        int count=0,ads=0,skip=0,close=0,timedMatches=0,explicitMatches=0,renderers=0,unlabelled=0;StringBuilder buttons=new StringBuilder(),closes=new StringBuilder();
        boolean bili="tv.danmaku.bili".equals(pkg);
        for(AdMatcher.Node n:nodes) {
            if(n.parent>=0&&n.visible) {
                if(n.text.isEmpty()&&n.desc.isEmpty())unlabelled++;
                if(n.className.contains("WebView")||n.className.contains("SurfaceView")||n.className.contains("TextureView")||n.className.contains("Flutter"))renderers++;
            }
            if(AdMatcher.timedSplashSkip(n,size.x,size.y,startup,pkg))timedMatches++;
            if(AdMatcher.explicitSplashSkip(n,size.x,size.y,startup))explicitMatches++;
            if(n.visible&&n.parent>=0)count++;if(n.evidence())ads++;
            boolean textSkip=MatchPolicy.isSkipText(n.text),descSkip=!textSkip&&MatchPolicy.isSkipText(n.desc);
            boolean possible=textSkip||descSkip
                ||(MatchPolicy.isCountdownId(n.id)&&(MatchPolicy.isCountdownText(n.text)||MatchPolicy.isCountdownText(n.desc)));
            if(possible) {
                skip++;
                if(skip<=5) buttons.append("\n按钮 ").append(skip).append("：")
                    .append(textSkip?n.text:descSkip?n.desc:MatchPolicy.isCountdownText(n.text)?n.text:n.desc)
                    .append("，ID=").append(n.id).append("，可见=").append(n.visible).append("，已启用=").append(n.enabled).append("，可点击=").append(n.clickable)
                    .append("，位置=").append(n.left).append(',').append(n.top).append(',').append(n.right).append(',').append(n.bottom);
            }
            if(n.visible&&(bili?AdMatcher.biliCloseControl(n):AdMatcher.closeControl(n))) {
                close++;
                String label=AdMatcher.closeText(n.text)?n.text:AdMatcher.closeText(n.desc)?n.desc:"关闭控件（ID提示）";
                if(close<=5)closes.append("\n关闭 ").append(close).append("：").append(label)
                    .append("，ID=").append(n.id).append("，可点击=").append(n.clickable)
                    .append("，位置=").append(n.left).append(',').append(n.top).append(',').append(n.right).append(',').append(n.bottom);
            }
        }
        traceInteresting=reminder.present||ads>0||skip>0||!choices.isEmpty()||(bili&&AdMatcher.biliAdHint(nodes));
        if("air.tv.douyu.android".equals(pkg)) {
            if(traceInteresting)douyuAdSeen=true;
            // Preserve zero-button startup reads, without overwriting a real ad with the home page.
            if(startup&&!douyuAdSeen)traceInteresting=true;
        }
        return "应用："+pkg+"\n控件="+(nodes.size()-1)+"，可见="+count+"，广告标识="+ads+"，跳过/倒计时="+skip+"，候选="+choices.size()
            +"，关闭控件="+close+"\n无文字控件="+unlabelled+"，网页/绘制容器="+renderers
            +"\n显示尺寸="+size.x+"×"+size.y+"，启动识别窗口="+startup+"，开屏画面观察="+visualStartup(SystemClock.uptimeMillis())+buttons+closes
            +(reminder.present?"\n模式提醒弹窗：候选="+(reminder.index>=0)+"；"+reminder.reason:"")
            +"\n窗口归属："+rootWindowDiagnostic
            +(oopzOrigin.delegated(pkg,SystemClock.uptimeMillis())?"\n广告来源：OOPZ启动后的短时承载窗口；仍以当前真实窗口及广告像素为准":"")
            +(bili?"\n"+AdMatcher.biliSummary(nodes,size.x,size.y)+"\n"+AdMatcher.biliIconTrace(nodes,size.x,size.y):"")
            +(bili?"\nB站绘制广告面板：无文字绘制窗口="+BiliPanel.drawnContext(nodes,size.x,size.y)
                +"；两张画面须同时匹配关闭图形与独立广告标识":"")
            +(bili?"\nB站全屏开屏：无原生标签探测可用="+BiliLaunchVisual.context(pkg,visualStartup(pkg,SystemClock.uptimeMillis()),splashActions.finished(),nodes)
                +"，已尝试="+splashActions.finished()+"，无文字探测="+startupProbe.count()+"/最多8；需平台字标、向上箭头、右下跳过/数字/胶囊及两帧核验":"")
            +(DelayedAdWatch.jm(pkg)?"\nJM流程：仅处理红X广告页，线路手动选择；读到关闭提示="+JmVisual.captionNodes(nodes):"")
            +(VolunteerVisual.applies(pkg)?"\n志愿汇：绘制容器画面观察="+VolunteerVisual.context(pkg,visualStartup(pkg,SystemClock.uptimeMillis()),nodes)+"；隐藏tvSkip不作点击目标，以当前圆环和两字笔画为准":"")
            +(WmSplashVisual.applies(pkg)||WmSplashVisual.hasControl(nodes)?"\nWM开屏流程：禁用控件/父节点点击；有效SDK控件="+(WmSplashVisual.hint(pkg,nodes,size.x,size.y,visualStartup(pkg,SystemClock.uptimeMillis()))!=null)
                +"，OOPZ控件缺失回退可用="+(WmSplashVisual.hint(pkg,nodes,size.x,size.y,visualStartup(pkg,SystemClock.uptimeMillis()))==null&&!wmTouchReview.belongsTo(pkg)&&OopzSurfaceVisual.context(pkg,visualStartup(pkg,SystemClock.uptimeMillis()),nodes)):"")
            +(WmSplashVisual.applies(pkg)||WmSplashVisual.hasControl(nodes)?"\nWM触摸复查：已尝试="+(wmTouchReview.belongsTo(pkg)?wmTouchReview.attempts():0)+"/2，状态="+(!wmTouchReview.belongsTo(pkg)?"尚未操作":wmTouchReview.awaitingTarget()?"当前目标缺失，等待重新确认":wmTouchReview.active()?"等待当前窗口的两帧核验":"已结束")+"，剩余观察="+wmTouchReview.remaining(SystemClock.uptimeMillis())+"ms":"")
            +(WmSplashVisual.applies(pkg)?"\nOOPZ独立跳过标签：有效="+(OopzLeftSkipVisual.hint(pkg,nodes,size.x,size.y,visualStartup(pkg,SystemClock.uptimeMillis()))!=null)+"；支持左上/左下，需当前可见广告标识、两字及倒计时；左下还需菜单":"")
            +(startup?"\n原生布局跳过：当前证据="+(splash.index==NativeSplashSkip.CONFLICT?"目标不唯一或页面不适用"
                :splash.index<0?"未满足":splash.timerImage>=0?"同窗口全屏广告图及可见倒计时标签":"唯一可操作原生按钮")
                +"；无需截图，刷新目标并复查前台窗口":"")
            +(startup?"\n通用绘制跳过：上下文="+CanvasSkipVisual.context(pkg,startup,nodes)+"，当前原生广告标识="+CanvasSkipVisual.nativeAd(nodes)+"；按布局核验，支持跳过与数字两种顺序":"")
            +(startup?"\n通用独立跳过：全屏广告容器="+AdSurface.present(nodes,size.x,size.y)+"；支持独立两字/括号秒数，仍需当前广告证据与两帧":"")
            +(startup&&!CanvasSkipVisual.nativeAd(nodes)?"\n"+AdSurface.trace(nodes,size.x,size.y):"")
            +(startup&&skip>0?"\n通用开屏规则：右上角倒计时跳过匹配="+timedMatches+"，明确跳过广告标签="+explicitMatches+"（不依赖额外广告标识或控件ID）":"");
    }
    private void trace(String pkg,String result,boolean forceSave) {
        if(pkg.isEmpty()||pkg.equals(getPackageName())||excludedPackage(pkg))return;
        long now=SystemClock.uptimeMillis();
        String time=new java.text.SimpleDateFormat("MM-dd HH:mm:ss",java.util.Locale.CHINA).format(new java.util.Date());
        String details=traceBase.startsWith("应用："+pkg+"\n")?traceBase:"应用："+pkg;
        realDiagnostic="采样："+time+"\n采样服务版本："+serviceVersion+"\n"+details+"\n结果："+result;
        if(traceInteresting)adDiagnostic=realDiagnostic;
        readings.note(pkg,realDiagnostic);
        if(forceSave||now-lastTraceSaved>=ScanPacing.RECORD_INTERVAL)flushDiagnostics();
    }
    private void flushDiagnostics() {
        if(prefs==null)return;
        lastTraceSaved=SystemClock.uptimeMillis();recentDiagnostics=readings.encode();
        SharedPreferences.Editor e=prefs.edit().putString("recent_reads",recentDiagnostics).putString("real_trace",realDiagnostic).putString("ad_trace",adDiagnostic);
        if(!visualPackage.isEmpty())e.putString("visual_trace",visualDiagnostic).putString("visual_trace:"+visualPackage,visualDiagnostic);
        e.apply();
    }
    private void beginAction(String pkg,int window,String detail){
        actionPackage=pkg;
        String time=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.CHINA).format(new java.util.Date());
        actionDiagnostic="JUMP "+serviceVersion+"\n应用："+pkg+"，窗口="+window+"\n记录于 "+time+detail;
    }
    private void actionStep(String pkg,String step) {
        if(!pkg.equals(actionPackage)||pkg.equals(getPackageName()))return;
        String time=new java.text.SimpleDateFormat("HH:mm:ss.SSS",java.util.Locale.CHINA).format(new java.util.Date());
        actionDiagnostic+="\n"+time+" "+step;
        if(actionDiagnostic.length()>5000)actionDiagnostic=actionDiagnostic.substring(0,5000);
        prefs.edit().putString("action_trace",actionDiagnostic).apply();
    }
    private boolean clickParent(AccessibilityNodeInfo target,String pkg,Rect child,Point size) {
        AccessibilityNodeInfo parent=target.getParent();
        try {
            for(int depth=0;parent!=null&&depth<4;depth++) {
                AccessibilityNodeInfo node=parent;parent=null;
                try {
                    Rect b=new Rect();node.getBoundsInScreen(b);
                    boolean safe=node.isVisibleToUser()&&node.isEnabled()&&!node.isEditable()&&!node.isCheckable()
                        &&pkg.equals(str(node.getPackageName()))&&b.width()<=size.x*.32&&b.height()<=size.y*.10&&b.contains(child);
                    if(!safe)return false;
                    if(node.isClickable()&&node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
                    parent=node.getParent();
                } finally {node.recycle();}
            }
            return false;
        } finally {if(parent!=null)parent.recycle();}
    }
    private boolean targetStillMatches(AccessibilityNodeInfo target,String pkg,String key) {
        return target.refresh()&&target.isVisibleToUser()&&target.isEnabled()&&!target.isEditable()&&!target.isCheckable()
            &&key.equals(fingerprint(pkg,capture(target,0,pkg)));
    }
    private boolean probeOriginalTarget(String pkg,int windowId) {
        Pending action=pending;
        if(action==null||action.reminder||action.probed||!action.pkg.equals(pkg)||action.windowId!=windowId)return false;
        action.probed=true;long started=SystemClock.uptimeMillis();
        try {
            boolean refreshed=action.originalTarget.refresh();
            AdMatcher.Node current=refreshed?capture(action.originalTarget,0,pkg):null;
            long now=SystemClock.uptimeMillis();
            boolean visible=current!=null&&current.visible;
            boolean sameTarget=visible&&action.key.equals(fingerprint(pkg,current));
            actionStep(pkg,"FAST_PROBE：原节点刷新="+refreshed+"，可见="+visible+"，仍为原目标="+sameTarget
                +"，操作后="+(now-action.createdAt)+"ms，根窗口读取="+rootReadMs+"ms，快速读取耗时="+(now-started)+"ms；仅观察，不据此认定跳过成功");
            if(sameTarget&&action.review.inSettlingTime(now)){queue(180);return true;}
        } catch(RuntimeException error) {actionStep(pkg,"FAST_PROBE：读取异常 "+error.getClass().getSimpleName()+"，改用完整界面复查");}
        return false;
    }
    private boolean reviewClick(String pkg,List<AdMatcher.Node> nodes,List<Integer> choices,boolean targetVisible,int windowId,List<AccessibilityNodeInfo> refs,Point size,int provenSplash) {
        long now=SystemClock.uptimeMillis();
        Pending action=pending;boolean eligible=false;AdMatcher.Node target=null;
        int targetIndex=-1;
        for(int i:choices)if(action.key.equals(fingerprint(pkg,nodes.get(i)))){eligible=true;target=nodes.get(i);targetIndex=i;break;}
        if(eligible&&action.nativeSplash&&(targetIndex!=provenSplash||!startupProbe.active(now)))eligible=false;
        if(eligible&&action.nativePause&&targetIndex!=BiliPanel.nativePauseClose(nodes,size.x,size.y))eligible=false;
        boolean sameApp=action.pkg.equals(pkg),sameWindow=action.windowId==windowId;
        ClickReview.Action decision=action.review.decide(now,sameApp&&sameWindow,targetVisible,eligible,!action.ruleOnly&&prefs.getBoolean("gesture_retry",true));
        String currentTrace=traceBase;
        String detail="同应用="+sameApp+"，同窗口="+sameWindow+"，原按钮仍可见="+targetVisible
            +"，当前符合规则="+eligible+"，当前候选="+choices.size()+"，首次操作真实距今="+(now-action.createdAt)+"ms";
        if(decision==ClickReview.Action.WAIT){
            if(!eligible&&!action.notedUnstable){action.notedUnstable=true;actionStep(pkg,"条件暂时变化，等待重读；"+detail);}
            trace(pkg,"点击复查等待："+detail,false);queue(220);return true;
        }
        if(decision==ClickReview.Action.TRY_GESTURE&&target!=null) {
            if(!targetStillMatches(refs.get(targetIndex),pkg,action.key)||(action.reminder&&!reminderWindow(pkg,windowId,size,action.key))) {
                actionStep(pkg,"手势补点取消：原目标刷新校验未通过");finishPending();return true;
            }
            if(action.nativeSplash&&(!startupProbe.active(SystemClock.uptimeMillis())||!NativeSplashSkip.currentControl(target,capture(refs.get(targetIndex),0,pkg),size.x,size.y,pkg))){actionStep(pkg,"原生开屏补点取消：刷新后的文字、可点击状态或观察阶段已变化");finishPending();return true;}
            if(action.nativePause&&!BiliPanel.currentNativePauseControl(capture(refs.get(targetIndex),0,pkg))){actionStep(pkg,"B站暂停广告补点取消：原关闭控件已变化");finishPending();return true;}
            action.probed=false;
            actionStep(pkg,"复查条件通过，允许补一次手势；"+detail);
            traceBase=currentTrace+"\n首次操作时：\n"+action.traceAtAction;traceInteresting=true;trace(pkg,"原按钮仍在，补一次手势；"+detail,true);
            diagnostic(pkg,"按钮仍在且仍符合广告条件，补一次手势点击");
            tap(pkg,new Rect(target.left,target.top,target.right,target.bottom),"复查补点");return true;
        }
        if(decision==ClickReview.Action.TRY_NATIVE&&targetIndex>0) {
            AccessibilityNodeInfo ref=refs.get(targetIndex);
            if(!targetStillMatches(ref,pkg,action.key)||!stillForeground(pkg,windowId)) {
                actionStep(pkg,"控件补点取消：当前目标或前台校验未通过");finishPending();return true;
            }
            Rect b=new Rect();ref.getBoundsInScreen(b);busy=true;action.probed=false;
            actionStep(pkg,"手势后原按钮仍符合规则，完整界面复查通过，补一次控件点击；"+detail);
            boolean accepted=ref.isClickable()&&ref.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            if(!accepted)accepted=clickParent(ref,pkg,b,size);
            action.review.markNative(SystemClock.uptimeMillis());
            actionStep(pkg,accepted?"NATIVE_FALLBACK_ACCEPTED：系统接受控件补点，实际结果待复查":"NATIVE_FALLBACK_REJECTED：系统未接受控件补点");
            if(accepted)clicked(pkg,"控件补点");else {busy=false;queue(180);}
            return true;
        }
        if(decision==ClickReview.Action.TARGET_GONE)diagnostic(pkg,"完整采样未再读到原跳过/关闭按钮，无法确认广告是否关闭");
        else if(decision==ClickReview.Action.STOP)diagnostic(pkg,"按钮仍存在，停止重复点击");
        else diagnostic(pkg,"界面或识别条件变化，取消后续补点");
        String reason=decision==ClickReview.Action.CANCEL?(!sameApp?"前台应用变化":!sameWindow?"窗口变化":"识别条件持续不满足")
            :decision==ClickReview.Action.TARGET_GONE?"完整采样未再读到原按钮，实际广告状态未知":"不再重复点击";
        traceBase=currentTrace+"\n首次操作时：\n"+action.traceAtAction;traceInteresting=true;
        trace(pkg,"点击复查："+decision+"，原因："+reason+"；"+detail,true);
        actionStep(pkg,"REVIEW_"+decision+"："+reason+"；"+detail);
        if(decision==ClickReview.Action.TARGET_GONE&&action.webAdClose&&WebAnchorVisual.WIKI.equals(pkg)){
            webAnchorProbes.reset();visualReview.clearScene();
        }
        finishPending();return decision!=ClickReview.Action.TARGET_GONE;
    }
    private AccessibilityNodeInfo readRoot(){return readRoot(true);}
    private AccessibilityNodeInfo readRoot(boolean prefetch) {
        int flags=prefetch?AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_BREADTH_FIRST:0;
        AccessibilityNodeInfo root=Build.VERSION.SDK_INT>=33?getRootInActiveWindow(flags):getRootInActiveWindow();
        int framework=root==null?-1:root.getWindowId();metadataConfirmedWindow=-1;
        List<AccessibilityWindowInfo> windows=null;
        try {
            windows=getWindows();List<RootWindows.Window> descriptions=new ArrayList<>();
            for(AccessibilityWindowInfo window:windows)descriptions.add(new RootWindows.Window(window.getId(),window.getLayer(),window.getType()==AccessibilityWindowInfo.TYPE_APPLICATION,window.isActive(),window.isFocused()));
            int chosen=RootWindows.choose(framework,descriptions);
            if(RootWindows.confirmed(chosen,descriptions))metadataConfirmedWindow=chosen;
            rootWindowDiagnostic="系统根窗口="+framework+"，交互窗口核验="+chosen+(chosen==framework?"，归属一致":"，已拒绝复用旧根")+(chosen>=0&&metadataConfirmedWindow==chosen?"，元数据已确认":"，交互元数据未确认");
            if(chosen==framework)return root;
            if(root!=null){root.recycle();root=null;}
            if(chosen<0)return null;
            for(AccessibilityWindowInfo window:windows)if(window.getId()==chosen)return Build.VERSION.SDK_INT>=33?window.getRoot(flags):window.getRoot();
            return null;
        } catch(RuntimeException error){rootWindowDiagnostic="交互窗口核验异常="+error.getClass().getSimpleName()+"；仅保留系统当前根";return root;}
        finally{if(windows!=null)for(AccessibilityWindowInfo window:windows)window.recycle();}
    }
    // Discovery and pre-touch review must traverse the same tree. Discard only invisible
    // leaves on long Wiki pages. Even an invisible parent can have visible descendants.
    private boolean readPage(String pkg,Point size,List<AccessibilityNodeInfo> refs,List<AdMatcher.Node> nodes,
                             int start,long deadline,boolean notice){
        boolean wiki=WebAnchorVisual.WIKI.equals(pkg);
        int inspected=0;
        for(int i=start;i<refs.size();i++){
            if(reviewExpired(deadline,notice))return false;
            AccessibilityNodeInfo parent=refs.get(i);
            int count=parent.getChildCount();
            for(int j=0;j<count;j++){
                if(reviewExpired(deadline,notice)||wiki&&++inspected>1600)return false;
                AccessibilityNodeInfo child=readChild(parent,j,pkg);
                if(child==null)continue;
                AdMatcher.Node item=capture(child,i,pkg);
                if(wiki&&WebAnchorVisual.discardLeaf(item,child.getChildCount())){
                    child.recycle();continue;
                }
                refs.add(child);nodes.add(item);
                if(refs.size()>=1000)return false;
            }
        }
        return !reviewExpired(deadline,notice);
    }

    private AccessibilityNodeInfo readChild(AccessibilityNodeInfo node,int index,String pkg){
        if(Build.VERSION.SDK_INT<33)return node.getChild(index);
        int flags=WmSplashVisual.applies(pkg)?0:index==0?AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_BREADTH_FIRST:AccessibilityNodeInfo.FLAG_PREFETCH_SIBLINGS;
        return node.getChild(index,flags);
    }
    private AdMatcher.Node capture(AccessibilityNodeInfo node,int parent,String pkg) {
        Rect b=new Rect();node.getBoundsInScreen(b);
        AdMatcher.Node n=new AdMatcher.Node(parent,b.left,b.top,b.right,b.bottom,str(node.getText()),node.getViewIdResourceName());
        String owner=str(node.getPackageName());
        n.desc=str(node.getContentDescription());n.className=str(node.getClassName());n.visible=node.isVisibleToUser()&&(owner.isEmpty()||pkg.equals(owner));
        n.enabled=node.isEnabled();n.password=node.isPassword();n.scrollable=node.isScrollable();
        n.editable=node.isEditable();n.checkable=node.isCheckable();n.clickable=node.isClickable();n.sampledAt=SystemClock.uptimeMillis();return n;
    }
    private String fingerprint(String pkg,AdMatcher.Node n) {
        boolean countdown=MatchPolicy.isCountdownId(n.id);
        String text=MatchPolicy.isSkipText(n.text)?"skip":countdown&&MatchPolicy.isCountdownText(n.text)?"countdown":n.text;
        String desc=MatchPolicy.isSkipText(n.desc)?"skip":countdown&&MatchPolicy.isCountdownText(n.desc)?"countdown":n.desc;
        return pkg+"|"+n.id+"|"+text+"|"+desc+"|"+n.left+","+n.top+","+n.right+","+n.bottom
            +("tv.danmaku.bili".equals(pkg)?"|"+n.className+"|"+n.clickable:"");
    }
    private boolean reminderWindow(String pkg,int windowId,Point size,String expected) {
        if(!prefs.getBoolean("running",true)||!prefs.getBoolean("mode_reminder",true)||!prefs.getBoolean("gesture_retry",true)||!interactive())return false;
        AccessibilityNodeInfo root=readRoot(false);if(root==null)return false;
        List<AccessibilityNodeInfo> refs=new ArrayList<>();List<AdMatcher.Node> nodes=new ArrayList<>();
        try {
            if(!pkg.equals(str(root.getPackageName()))||root.getWindowId()!=windowId||displayId(root)!=Display.DEFAULT_DISPLAY)return false;
            Point live=screenSize(root);if(live.x!=size.x||live.y!=size.y)return false;
            refs.add(null);nodes.add(new AdMatcher.Node(-1,0,0,size.x,size.y,"",""));refs.add(root);nodes.add(capture(root,0,pkg));
            for(int i=1;i<refs.size()&&refs.size()<1000;i++)for(int n=0;n<refs.get(i).getChildCount()&&refs.size()<1000;n++) {
                AccessibilityNodeInfo child=readChild(refs.get(i),n,pkg);if(child!=null){refs.add(child);nodes.add(capture(child,i,pkg));}
            }
            ModeReminder.Result r=ModeReminder.find(nodes,size.x,size.y);
            return refs.size()<1000&&r.index>=0&&expected.equals(fingerprint(pkg,nodes.get(r.index)));
        } finally {
            if(refs.isEmpty())root.recycle();else for(AccessibilityNodeInfo ref:refs)if(ref!=null)ref.recycle();
        }
    }
    private boolean stillForeground(String pkg) {
        return stillForeground(pkg,pending==null?-1:pending.windowId);
    }
    private boolean stillForeground(String pkg,int expectedWindowId) {
        if(!interactive()||userExcluded(pkg)) return false;
        AccessibilityNodeInfo root=readRoot(false);if(root==null) return false;
        try {return pkg.equals(str(root.getPackageName()))&&(expectedWindowId<0||expectedWindowId==root.getWindowId());} finally {root.recycle();}
    }
    private void clicked(String pkg,String method) {
        busy=false;
        if(shakeSensors!=null){shake.clicked(pkg,SystemClock.uptimeMillis());stopShakeSensor();}
        LocalLog.recordAction(this,pkg,pending!=null&&pending.reminder?"关闭模式提醒":"广告点击",false);
        LocalLog.add(this,pkg+"：已执行"+method+"，实际效果待确认");
        if(!pkg.equals(getPackageName()))trace(pkg,"系统接受"+method+"，等待复查",true);
        burstUntil=SystemClock.uptimeMillis()+2500;queue(180);
    }
    private void tap(String pkg,Rect b,String purpose) {
        if(!stillForeground(pkg)) {busy=false;finishPending();actionStep(pkg,"手势未提交：前台应用或窗口复查失败");trace(pkg,"手势未提交：前台应用或窗口复查失败",true);return;}
        busy=true;if(pending!=null)pending.review.markGesture(SystemClock.uptimeMillis());
        final int token=generation,serial=++gestureSerial;
        actionStep(pkg,"请求 "+purpose+"，实际按钮中心=("+b.centerX()+","+b.centerY()+")");
        Path path=new Path();path.moveTo(b.exactCenterX(),b.exactCenterY());
        GestureDescription gesture=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path,0,60)).build();
        boolean accepted=dispatchGesture(gesture,new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) {
                if(token==generation&&serial==gestureSerial){actionStep(pkg,"GESTURE_COMPLETED：系统报告手势完成，尚需确认按钮消失");clicked(pkg,"手势点击 GESTURE_COMPLETED");}
            }
            @Override public void onCancelled(GestureDescription g) {
                if(token==generation&&serial==gestureSerial) {
                    actionStep(pkg,"GESTURE_CANCELLED：系统取消手势");
                    busy=false;finishPending();trace(pkg,"GESTURE_CANCELLED：系统取消手势（不同于规则复查 CANCEL）",true);
                    diagnostic(pkg,"系统取消了点击手势");queue(650);
                }
            }
        },handler);
        if(!accepted) {
            busy=false;finishPending();actionStep(pkg,"GESTURE_REJECTED：系统未接受手势请求");
            trace(pkg,"GESTURE_REJECTED：系统未接受手势请求",true);diagnostic(pkg,"系统未接受手势请求");
        } else {
            actionStep(pkg,"GESTURE_SUBMITTED：系统接受手势请求");
            trace(pkg,"GESTURE_SUBMITTED："+purpose+"，位置=("+b.centerX()+","+b.centerY()+")，等待系统回调",true);
            handler.postDelayed(()-> {
                if(token==generation&&serial==gestureSerial&&busy) {
                    gestureSerial++;busy=false;finishPending();
                    actionStep(pkg,"GESTURE_CALLBACK_TIMEOUT：2秒内未收到系统手势回调");
                    trace(pkg,"GESTURE_CALLBACK_TIMEOUT：未确认手势结果，停止本次操作",true);
                }
            },2000);
        }
    }
    private void noticeStatus(int window,String status){
        noticeLogWindow=window;
        noticeLog=new java.text.SimpleDateFormat("HH:mm:ss.SSS",java.util.Locale.CHINA).format(new java.util.Date())+" "+status;
    }
    private void visualStatus(String message) {
        if(!visualPackage.equals(visualHistoryPackage)) {
            visualHistoryPackage=visualPackage;visualSteps.clear();lastVisualStep="";
        }
        if(!message.startsWith("正在请求")&&!message.startsWith("等待画面读取频率")&&!message.equals(lastVisualStep)) {
            lastVisualStep=message;
            String at=new java.text.SimpleDateFormat("HH:mm:ss.SSS",java.util.Locale.CHINA).format(new java.util.Date());
            visualSteps.addLast(at+" "+message.substring(0,Math.min(450,message.length())));
            while(visualSteps.size()>16)visualSteps.removeFirst();
        }
        StringBuilder steps=new StringBuilder();for(String step:visualSteps)steps.append('\n').append(step);
        visualDiagnostic="JUMP "+serviceVersion+" · "+(visualSplash?"开屏画面识别":"本地广告面板识别")+"\n应用："+visualPackage+"\n"+message
            +("tv.danmaku.bili".equals(visualPackage)&&noticeLogWindow>=0&&noticeLogWindow==biliScreenWindow
                ?"\n最近一次暂停预告："+noticeLog:"")+"\n最近画面过程："+steps;
        // Snapshot encoding and persistence are batched by trace; action records stay immediate.
        traceInteresting=visualInteresting;trace(visualPackage,"画面识别："+message,false);
    }
    private int displayId(AccessibilityNodeInfo root) {
        if(Build.VERSION.SDK_INT<30)return Display.DEFAULT_DISPLAY;
        AccessibilityWindowInfo window=root.getWindow();
        try{return window==null?Display.DEFAULT_DISPLAY:window.getDisplayId();}
        finally{if(window!=null)window.recycle();}
    }
    private boolean visualWindow(CapturePlan plan){
        return visualWindow(plan,null,-1,-1,-1,-1,Long.MAX_VALUE);
    }
    private boolean visualWindow(CapturePlan plan,VisualFrame.Data frame,int x,int y,int labelX,int labelY,
                                 long treeDeadline) {
        String pkg=plan.pkg;int windowId=plan.window;Point size=plan.size;
        visualWindowMismatch="";
        if(frame!=null)frame.usedRecentContext=false;
        if(!interactive()||userExcluded(pkg)){visualWindowMismatch="屏幕锁定或应用已排除";return false;}
        boolean miniProgram=frame!=null&&frame.miniProgramSkip;
        boolean jumpPromo=frame!=null&&frame.jumpPromo;
        boolean webAnchor=frame!=null&&frame.webAnchor;
        boolean picaNotice=frame!=null&&frame.kind==SplashActions.PICA_NOTICE;
        boolean needsVerifiedWindow=frame!=null&&(picaNotice||frame.renderedPanel||frame.biliPauseNotice||miniProgram||jumpPromo||webAnchor||frame.canvasLabel!=null);
        boolean notice=frame!=null&&frame.biliPauseNotice;
        boolean recent=(miniProgram||notice||jumpPromo||webAnchor||picaNotice)&&recentVisualContext(plan,frame,notice);
        boolean checkedBili=frame!=null&&(frame.renderedPanel||notice)&&plan.biliContext!=null;
        boolean recentBili=checkedBili&&plan.biliContext.current(frame.timestamp,SystemClock.uptimeMillis(),
            visualWindowRevision,biliLayoutRevision,x,y,labelX,labelY);
        if(reviewExpired(treeDeadline,notice))return false;
        AccessibilityNodeInfo root=readRoot((notice||treeDeadline==Long.MAX_VALUE)&&needsVerifiedWindow&&!recent&&!recentBili);
        if(root==null){visualWindowMismatch="当前根窗口为空或交互窗口有歧义；"+rootWindowDiagnostic;return false;}
        try {
            Point current=screenSize(root);
            visualWindowMismatch=FrameIdentity.mismatch(pkg,windowId,plan.display,size.x,size.y,str(root.getPackageName()),root.getWindowId(),displayId(root),current.x,current.y);
            if(!visualWindowMismatch.isEmpty())return false;
            if(frame==null)return true;
            if(needsVerifiedWindow&&metadataConfirmedWindow!=windowId){visualWindowMismatch="当前窗口的交互元数据未确认";return false;}
            if(notice&&(root.isPassword()||root.isEditable()||!"tv.danmaku.bili".equals(pkg))){
                visualWindowMismatch="当前窗口不适合取消广告预告";return false;
            }
            if(reviewExpired(treeDeadline,notice))return false;
            if(miniProgram&&!MiniProgramSkipVisual.targetPosition(size.x,size.y,x,y,labelX,labelY)){
                visualWindowMismatch="小程序跳过字样和广告标识位置不符";return false;
            }
            if(recentBili&&!root.isPassword()&&!root.isEditable()
                &&plan.biliContext.current(frame.timestamp,SystemClock.uptimeMillis(),visualWindowRevision,biliLayoutRevision,x,y,labelX,labelY)){
                frame.usedRecentContext=true;
                return true;
            }
            if(recent&&metadataConfirmedWindow==windowId&&!root.isPassword()&&!root.isEditable()){
                boolean currentTarget=notice?BiliPauseNotice.targetPosition(size.x,size.y,x,y,frame.biliNoticeArea)
                    :jumpPromo?JumpPromo.targetPosition(size.x,size.y,x,y):webAnchor?WebAnchorVisual.targetPosition(size.x,size.y,x,y)
                    :visualStartup(pkg,SystemClock.uptimeMillis());
                if(currentTarget&&recentVisualContext(plan,frame,notice)){
                    frame.usedRecentContext=true;
                    return true;
                }
            }
            // A scheduled pause frame can arrive without a cached tree. Revalidate it here,
            // bounded by both the screenshot and countdown deadlines.
            // Re-read ad/sensitive context just before touching a screenshot-derived word.
            List<AccessibilityNodeInfo> refs=new ArrayList<>();List<AdMatcher.Node> nodes=new ArrayList<>();
            refs.add(root);nodes.add(capture(root,-1,pkg));
            try {
                if(!readPage(pkg,size,refs,nodes,0,treeDeadline,notice))return false;
                boolean startup=visualStartup(pkg,SystemClock.uptimeMillis());
                if(prefs.getBoolean("mode_reminder",true)&&ModeReminder.find(nodes,size.x,size.y).present){
                    visualWindowMismatch="当前窗口出现模式提醒";return false;
                }
                if(frame.biliLaunch)return refs.size()<1000&&BiliLaunchVisual.context(pkg,startup,false,nodes)
                    &&NativeSplashSkip.find(nodes,size.x,size.y,startup,pkg)!=NativeSplashSkip.CONFLICT;
                if(frame.biliPauseNotice){
                    visualWindowMismatch=BiliPanel.noticeTargetProblem(nodes,size.x,size.y,x,y);
                    return visualWindowMismatch.isEmpty();
                }
                if(webAnchor)return WebAnchorVisual.context(pkg,nodes,size.x,size.y)&&WebAnchorVisual.targetPosition(size.x,size.y,x,y)
                    &&(!frame.webAnchorFooter||WebAnchorVisual.footerClose(nodes,size.x,size.y));
                if(frame.renderedPanel){
                    visualWindowMismatch="tv.danmaku.bili".equals(pkg)
                        ?BiliPanel.drawnTargetProblem(nodes,size.x,size.y,x,y,labelX,labelY)
                        :RenderedAdPanel.targetProblem(nodes,size.x,size.y,x,y,labelX,labelY,RenderedAdPanel.visibleControls(nodes,size.x,size.y)>0);
                    return visualWindowMismatch.isEmpty();
                }
                if("tv.danmaku.bili".equals(pkg))return refs.size()<1000&&BiliPanel.confirmTarget(nodes,size.x,size.y,frame.biliHint,x,y);
                if(jumpPromo)return JumpPromo.OWNER.equals(pkg)&&refs.size()<1000&&!AdMatcher.sensitive(nodes)
                    &&JumpPromo.targetPosition(size.x,size.y,x,y)&&(startup||JumpPromo.visibleCaption(nodes,size.x,size.y));
                if(miniProgram)return MiniProgramSkipVisual.actionContext(pkg,startup,nodes,size.x,size.y);
                if(frame.canvasSkip){
                    if(frame.canvasLabel!=null){
                        CanvasSkipVisual.LabelHint currentLabel=CanvasSkipVisual.labelHint(pkg,startup,nodes,size.x,size.y);
                        if(!frame.canvasLabel.same(currentLabel)||!currentLabel.contains(x,y)){
                            visualWindowMismatch="当前跳过标签位置或全屏广告容器已变化";
                            return false;
                        }
                    }
                    return refs.size()<1000&&!WmSplashVisual.hasControl(nodes)&&CanvasSkipVisual.context(pkg,startup,nodes)&&(!frame.canvasNativeAd||CanvasSkipVisual.nodeAd(nodes,size.x,size.y))
                        &&NativeSplashSkip.find(nodes,size.x,size.y,startup,pkg)!=NativeSplashSkip.CONFLICT;
                }
                if(frame.oopzSurface)return refs.size()<1000&&OopzOrigin.context(pkg,startup,nodes,oopzOrigin.delegated(pkg,SystemClock.uptimeMillis()))
                    &&(frame.oopzLeftHint==null||OopzLeftSkipVisual.same(frame.oopzLeftHint,OopzLeftSkipVisual.hint(pkg,nodes,size.x,size.y,startup)));
                if(frame.volunteer)return refs.size()<1000&&VolunteerVisual.context(pkg,startup,nodes);
                if(frame.wmHint!=null||WmSplashVisual.applies(pkg))return refs.size()<1000&&WmSplashVisual.same(frame.wmHint,WmSplashVisual.hint(pkg,nodes,size.x,size.y,startup));
                boolean timed=frame.timedClose||frame.picaScene||frame.circularSkip;
                return refs.size()<1000&&(!frame.requireCaption||JmVisual.captionNodes(nodes))&&(timed?(SplashVisual.context(pkg,startup,nodes)||JmVisual.context(pkg,startup,nodes))
                    :SplashVisual.context(pkg,startup,nodes));
            } finally {for(int i=1;i<refs.size();i++)refs.get(i).recycle();}
        } finally{root.recycle();}
    }
    private boolean reviewExpired(long deadline,boolean notice){
        if(deadline==Long.MAX_VALUE||SystemClock.uptimeMillis()<deadline)return false;
        if(notice)visualWindowMismatch=NOTICE_REVIEW_TIMEOUT;
        return true;
    }
    private boolean recentVisualContext(CapturePlan plan,VisualFrame.Data frame,boolean notice){
        if(plan.context==null)return false;
        long now=SystemClock.uptimeMillis();
        return notice?plan.context.currentNotice(frame.timestamp,now,visualWindowRevision,biliLayoutRevision)
            :plan.context.current(frame.timestamp,now,visualWindowRevision);
    }
    private boolean visualEnabled(boolean splash){return frameAccess&&visualSelected(splash);}
    private boolean visualEnabled(String pkg,boolean splash){return frameAccess&&visualSelected(pkg,splash);}
    private boolean visualSelected(boolean splash){return visualSelected("tv.danmaku.bili",splash);}
    private boolean visualSelected(String pkg,boolean splash) {
        return prefs!=null&&prefs.getBoolean("running",true)&&prefs.getBoolean("gesture_retry",true)
            &&(splash?prefs.getBoolean("splash_visual",true):prefs.getBoolean("browsing",true)
                &&(!"tv.danmaku.bili".equals(pkg)||prefs.getBoolean("bili_visual",true)));
    }
    private static boolean verifiedBiliClose(BiliPanel.Hint panel,AdMatcher.Node node){
        return panel!=null&&panel.headerPoint((node.left+node.right)/2,(node.top+node.bottom)/2)
            &&BiliPanel.currentScopedCloseControl(node);
    }
    private void endVisualFollowup(String reason){
        if(!visualFollowup.pending())return;
        visualFollowup.clear();
        actionStep(visualPackage,"VISUAL_OUTCOME_UNVERIFIED："+reason+"；实际关闭结果未核实");
    }
    private static int mediaPlayers(List<AudioPlaybackConfiguration> players){
        int count=0;
        for(AudioPlaybackConfiguration player:players){
            int usage=player.getAudioAttributes().getUsage();
            if(usage==AudioAttributes.USAGE_MEDIA||usage==AudioAttributes.USAGE_UNKNOWN)count++;
        }
        return count;
    }
    private void watchBiliPlayback(int window){
        if(biliAudioWindow==window)return;
        if(biliAudio!=null){
            try {biliAudio.unregisterAudioPlaybackCallback(biliPlaybackCallback);}
            catch(RuntimeException ignored){}
            biliAudio=null;biliPlaybackCallback=null;
        }
        biliAudioWindow=window;
        renderProbes.mediaStopped(-1);
        if(window<0)return;
        AudioManager audio=getSystemService(AudioManager.class);
        if(audio==null)return;
        try {
            AudioManager.AudioPlaybackCallback callback=new AudioManager.AudioPlaybackCallback(){
                @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> players){
                    if(this!=biliPlaybackCallback||window!=biliScreenWindow||!visualEnabled(false))return;
                    RenderedPanelProbes.PauseSource source=renderProbes.mediaCue(mediaPlayers(players));
                    long now=SystemClock.uptimeMillis();
                    if(source!=null&&armBiliPause(window,now,now,source))queueBiliPauseProbe(window,now);
                }
            };
            audio.registerAudioPlaybackCallback(callback,handler);
            biliAudio=audio;biliPlaybackCallback=callback;
            renderProbes.mediaStopped(mediaPlayers(audio.getActivePlaybackConfigurations()));
        } catch(RuntimeException ignored){}
    }
    private void queueBiliPauseProbe(int window,long now){
        if(!"tv.danmaku.bili".equals(foreground)||!visualEnabled(false))return;
        if(renderProbes.pauseDue(window,now)>=0)queueKnownRead(now,renderProbes.pauseReadAt(now,pixelDelay(now)),false);
    }
    private void tryCoveredAd(long now){
        if(Build.VERSION.SDK_INT<34||busy||userExcluded(foreground)||visualReview.requestDelay(now)>0)return;
        AdResumeProbe.Interruption interruption=adResume.forCoveredWindow(foreground,now);
        if(interruption==null)return;
        boolean bili="tv.danmaku.bili".equals(interruption.owner);
        CapturePlan plan=lastDiscovery;
        if(!bili&&(plan==null||!plan.pkg.equals(interruption.owner)
            ||!interruption.sameWindow(plan.window,plan.display,plan.size.x,plan.size.y)))return;
        boolean splash=!bili&&plan.splash;
        if(!visualEnabled(interruption.owner,splash))return;
        BiliPauseNotice.Area area=biliNoticeArea;
        FrameReader reader=bili?(shot,full,negatives)->VisualFrame.analyzeBiliPause(shot,negatives,area,false):plan.reader;
        // A modal system sheet can hide the old app window from Android's accessible window list.
        List<AccessibilityWindowInfo> windows=null;
        try {
            windows=getWindows();
            for(AccessibilityWindowInfo window:windows){
                if(window.getId()!=interruption.window||window.getDisplayId()!=interruption.display
                    ||window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;
                AccessibilityNodeInfo covered=window.getRoot(0);
                if(covered==null)return;
                try {
                    if(!interruption.owner.equals(str(covered.getPackageName()))||covered.isPassword()||covered.isEditable())return;
                } finally {covered.recycle();}
                long requestedAt=SystemClock.uptimeMillis();
                if(!interruption.current(requestedAt))return;
                adResume.requested(interruption);
                visualReview.requested(requestedAt);frameRequests++;
                takeScreenshotOfWindow(interruption.window,visionWorker,new TakeScreenshotCallback(){
                    @Override public void onSuccess(ScreenshotResult screenshot){
                        if(!acceptingEvents||!visualEnabled(interruption.owner,splash)){screenshot.getHardwareBuffer().close();return;}
                        VisualFrame.Data frame=reader.read(screenshot,false,new NegativeFrameCache());
                        if(frame.error!=null||!frame.result.found()||frame.width!=interruption.width
                            ||Math.abs(frame.height-interruption.height)>interruption.width*.15)return;
                        handler.post(()->{
                            long checked=SystemClock.uptimeMillis();
                            if(visualEnabled(interruption.owner,splash)&&VisualReview.currentFrame(checked-frame.timestamp,frame.width,frame.height,frame.width,frame.height))
                                adResume.adObserved(interruption,checked);
                        });
                    }
                    @Override public void onFailure(int error){/* Returning to the live window still gets a fresh check. */}
                });
                return;
            }
        } catch(RuntimeException ignored){ /* A covered window may have gone away while Android was switching. */ }
        finally {if(windows!=null)for(AccessibilityWindowInfo window:windows)window.recycle();}
    }

    private boolean tryResumedBili(String pkg,AccessibilityNodeInfo root,Point size){
        long now=SystemClock.uptimeMillis();
        if(!visualEnabled(false)||pending!=null||metadataConfirmedWindow!=root.getWindowId()
            ||!adResume.returning(pkg,root.getWindowId(),verifiedDisplay,size.x,size.y,now))return false;
        long wait=pixelDelay(now);
        if(wait>0){queueKnownRead(now,now+wait,false);return true;}
        announceAdResume(pkg,adResume.consume(pkg));
        BiliPauseNotice.Area area=biliNoticeArea;
        return captureVisual(new CapturePlan(pkg,false,generation,root.getWindowId(),verifiedDisplay,size,false,
            (screenshot,full,negatives)->VisualFrame.analyzeBiliPause(screenshot,negatives,area,false)),FULL,now);
    }
    private void announceAdResume(String pkg,boolean observed){
        visualPackage=pkg;visualSplash=!"tv.danmaku.bili".equals(pkg);visualInteresting=true;
        visualStatus(observed?"遮挡时已识别广告；回到原窗口，重新确认":"回到原应用窗口，重新检查广告");
    }

    private long biliPlayerReadAt(long now){
        if(!"tv.danmaku.bili".equals(foreground)||!visualEnabled(false)||pending!=null||lightProbe!=null
            ||windowTransition.overlay()||visualFollowup.active(now)||biliPairInProgress(biliScreenWindow,now))return -1;
        long at=renderProbes.playerReadAt(biliScreenWindow,now);
        return at<0?-1:Math.max(at,now+pixelDelay(now));
    }

    private boolean tryBiliPlayerRead(String pkg,AccessibilityNodeInfo root,Point size,VisualReview.Context context){
        if(metadataConfirmedWindow!=root.getWindowId()||size.y<size.x*1.4||size.y>size.x*3.0)return false;
        long now=SystemClock.uptimeMillis(),at=biliPlayerReadAt(now);
        if(at<0||at>now)return false;
        BiliPauseNotice.Area area=biliNoticeArea;
        visualPackage=pkg;visualSplash=false;
        return captureVisual(new CapturePlan(pkg,false,generation,root.getWindowId(),displayId(root),size,false,
            (screenshot,full,negatives)->VisualFrame.analyzeBiliPreview(screenshot,negatives,area),context),BILI_NOTICE_PREVIEW,now);
    }

    private void recoverBiliPauseProbe(long now){
        if(busy||pending!=null||lightProbe!=null||windowTransition.overlay()||!renderProbes.pausePending(now)
            ||!"tv.danmaku.bili".equals(foreground)||!visualEnabled(false)||!interactive())return;
        long delay=pixelDelay(now),at=renderProbes.pauseReadAt(now,delay);
        if(at<0||queued&&queuedFor<=at)return;
        queueKnownRead(now,renderProbes.recoverPauseRead(now,delay),false);
    }
    private boolean tryNativeBiliNotice(String pkg,AccessibilityNodeInfo root,Point size,List<AdMatcher.Node> nodes,
                                       List<AccessibilityNodeInfo> refs,long now){
        if(pending!=null||renderProbes.noticeAttempted())return false;
        int[] pair=BiliPauseNotice.nativePair(nodes,size.x,size.y,biliNoticeArea);
        if(pair==null)return false;
        int window=root.getWindowId();
        AccessibilityNodeInfo label=refs.get(pair[0]),button=refs.get(pair[1]);
        String key=fingerprint(pkg,nodes.get(pair[1]));
        if(!gate.allows(key,now)||label.getWindowId()!=window||button.getWindowId()!=window||!label.refresh()
            ||!targetStillMatches(button,pkg,key))return false;
        List<AdMatcher.Node> current=java.util.Arrays.asList(capture(label,0,pkg),capture(button,0,pkg));
        if(BiliPauseNotice.nativePair(current,size.x,size.y,biliNoticeArea)==null||!interactive()
            ||!stillForeground(pkg,window)||metadataConfirmedWindow!=window
            ||!button.performAction(AccessibilityNodeInfo.ACTION_CLICK))return false;
        AdMatcher.Node caption=current.get(0);
        int offset=Math.max(BiliPauseNotice.cueOffset(caption.text,false),BiliPauseNotice.cueOffset(caption.desc,false));
        armBiliPause(window,now-Math.max(0,offset),now,RenderedPanelProbes.PauseSource.COUNTDOWN);
        gate.record(key,now);
        renderProbes.markNoticeAttempt();
        beginAction(pkg,window,"");
        actionStep(pkg,"BILI_NOTICE_NATIVE：当前倒计时和同一行的取消按钮均已刷新，系统接受按钮点击");
        LocalLog.recordAction(this,pkg,"取消视频广告预告",false);
        visualStatus("已提交视频内「取消」点击，等待底部面板复查");
        queueBiliPauseProbe(window,SystemClock.uptimeMillis());
        return true;
    }
    private boolean armBiliPause(int window,long at,long now,RenderedPanelProbes.PauseSource source){
        if((source.provisional()||source==RenderedPanelProbes.PauseSource.AUDIO_HINT)&&biliPairInProgress(window,now))return false;
        if(!renderProbes.pauseCue(window,at,now,source))return false;
        if(!source.provisional())noticeStatus(window,source.label+"，开始检查取消");
        panelProbes.reset();
        visualReview.clearScene();
        return true;
    }
    private boolean biliPairInProgress(int window,long now){
        long stamp=Math.max(renderedPairProof.lastFrame(),biliPairProof.lastFrame());
        return VisualReview.awaitingPair(pixelPairPending,window,captureWindow,stamp,now);
    }
    private boolean tryBiliPauseFrame(String pkg,AccessibilityNodeInfo root,Point size,VisualReview.Context context,List<AdMatcher.Node> discovery){
        int window=root.getWindowId();
        if(!visualEnabled(false)||pending!=null||metadataConfirmedWindow!=window)return false;
        long now=SystemClock.uptimeMillis(),due=renderProbes.pauseDue(window,now);
        if(due<0||biliPairInProgress(window,now))return false;
        long next=Math.max(due,now+pixelDelay(now));
        if(next>now){
            queueBiliPauseProbe(window,now);
            return renderProbes.reservesPauseFrame(window,now,next,forceTreeRead);
        }
        RenderedPanelProbes.PausePhase phase=renderProbes.pausePhase(now);
        BiliPauseNotice.Area area=biliNoticeArea;
        renderProbes.pauseRequested(now);
        visualPackage=pkg;visualSplash=false;visualInteresting=true;
        String scope=phase==RenderedPanelProbes.PausePhase.NOTICE?"优先检查视频内取消"
            :phase==RenderedPanelProbes.PausePhase.NOTICE_OR_PANEL?"同帧检查预告与底部面板":"独立检查底部面板";
        visualStatus("暂停广告取帧："+renderProbes.pauseObservation(now)+"，窗口="+window+"，"+scope);
        return captureVisual(new CapturePlan(pkg,false,generation,window,displayId(root),size,false,
            (screenshot,full,negatives)->phase==RenderedPanelProbes.PausePhase.PANEL?VisualFrame.analyzeRenderedPanel(screenshot,negatives)
                :VisualFrame.analyzeBiliPause(screenshot,negatives,area,phase==RenderedPanelProbes.PausePhase.NOTICE),context),FULL,now,discovery);
    }
    private boolean tryWebAnchor(String pkg,AccessibilityNodeInfo root,Point size,List<AdMatcher.Node> nodes,int readRevision){
        if(!WebAnchorVisual.WIKI.equals(pkg))return false;
        int window=root.getWindowId();
        long now=SystemClock.uptimeMillis();
        boolean eligible=visualEnabled(pkg,false)&&metadataConfirmedWindow==window&&WebAnchorVisual.context(pkg,nodes,size.x,size.y);
        boolean footer=eligible&&WebAnchorVisual.footerClose(nodes,size.x,size.y);
        webFooterProbes.observe(window,footer,false,now);
        webAnchorProbes.observe(window,eligible,false,now);
        long footerTree=webFooterProbes.treeDelay(window,now);
        if(footerTree>0)queueKnownRead(now,now+footerTree,false);
        PanelProbeBudget budget=webAnchorBudget(footer);
        long planned=budget.delay(window,now);
        if(planned<0)return false;
        long wait=Math.max(planned,pixelDelay(now));
        if(wait>0){
            if(budget.delay(window,now+wait)<0)return false;
            queueKnownRead(now,now+wait,false);
            return wait<=500;
        }
        budget.requested(window,now);
        visualPackage=pkg;visualSplash=false;visualInteresting=false;
        VisualReview.Context context=readRevision==visualWindowRevision?new VisualReview.Context(now,readRevision):null;
        return captureVisual(new CapturePlan(pkg,false,generation,window,displayId(root),size,false,
            (shot,full,negatives)->VisualFrame.analyzeWebAnchor(shot,negatives,footer),context),FULL,now);
    }
    private PanelProbeBudget webAnchorBudget(boolean footer){return footer?webFooterProbes:webAnchorProbes;}

    private boolean tryRenderedPanel(String pkg,AccessibilityNodeInfo root,Point size,int renderedControls){
        if(renderedControls<=0)return false;
        long now=SystemClock.uptimeMillis();
        int window=root.getWindowId();
        boolean samePanel=pkg.equals(visualPackage)&&!visualSplash;
        boolean reviewing=samePanel&&visualFollowup.current(pkg,window,now);
        boolean confirming=samePanel&&pixelPairPending;
        if(!reviewing&&!confirming&&!renderProbes.ready(renderedControls,now))return false;
        long delay=pixelDelay(now);
        if(delay>0){
            if(delay>=1500)return false;
            queueKnownRead(now,now+delay,false);
            return true;
        }
        if(!reviewing&&!confirming)renderProbes.requested(renderedControls,now);
        visualPackage=pkg;visualSplash=false;visualInteresting=reviewing||confirming;
        return captureVisual(new CapturePlan(pkg,false,generation,window,displayId(root),size,false,
            (screenshot,full,negatives)->VisualFrame.analyzeRenderedPanel(screenshot,negatives)),FULL,now);
    }
    private boolean tryVisual(String pkg,AccessibilityNodeInfo root,Point size,List<AdMatcher.Node> nodes,BiliPanel.Hint biliHint,boolean panelEvidence,boolean drawnPanelContext,int renderedControls,int readRevision,int readLayoutRevision,CanvasSkipVisual.LabelHint label) {
        final boolean splash=!"tv.danmaku.bili".equals(pkg);
        long now=SystemClock.uptimeMillis();
        if(wmTouchReview.expire(now))actionStep(pkg,"WM_REVIEW_EXPIRED：有限观察时限已到，停止补点；不代表广告已关闭");
        if(wmTouchReview.active()&&!visualStartup(pkg,now))wmTouchReview.stop();
        boolean reviewing=(visualFollowup.current(pkg,root.getWindowId(),now)||wmTouchReview.active()&&wmTouchReview.belongsTo(pkg))&&pkg.equals(visualPackage)&&visualSplash==splash;
        visualPackage=pkg;visualSplash=splash;
        if(!visualSelected(splash)){
            endVisualFollowup("画面识别已关闭");
            visualStatus("未请求画面：对应画面识别、浏览广告或模拟手指点击开关已关闭");return false;
        }
        if(!frameAccess){
            endVisualFollowup("画面读取能力不可用");
            visualStatus(Build.VERSION.SDK_INT<30?"本地画面读取需要 Android 11 及以上":"VISUAL_CAPABILITY_MISSING：系统未授予截图能力，可在系统无障碍中重新启用轻跳");return false;
        }
        boolean startup=visualStartup(pkg,now);
        long panelDelay=!splash&&panelEvidence?panelProbes.delay(root.getWindowId(),now):-1;
        final boolean chargePanel=!splash&&panelEvidence&&!reviewing&&!pixelPairPending&&panelDelay>=0;
        final boolean biliLaunchEligible=!splash&&BiliLaunchVisual.context(pkg,startup,!reviewing&&splashActions.finished(),nodes);
        final boolean renderedContext=renderedControls>0&&(!renderProbes.attempted()||reviewing);
        final boolean lateBiliPanel=!splash&&!startup;
        RenderedPanelProbes.State renderedState=renderProbes.state(renderedControls,now,lateBiliPanel);
        final boolean chargeRendered=renderedContext&&!reviewing&&!pixelPairPending
            &&(renderProbes.freshSheet()||!biliLaunchEligible||startupProbe.delay(now)!=0)
            &&renderedState==RenderedPanelProbes.State.READY;
        final boolean biliPanelContext=chargePanel||chargeRendered
            ||(panelEvidence||renderedContext)&&(reviewing||pixelPairPending);
        final boolean jm=DelayedAdWatch.jm(pkg),jmCaption=jm&&JmVisual.captionNodes(nodes);
        final boolean volunteer=VolunteerVisual.context(pkg,startup,nodes);
        final boolean carrier=oopzOrigin.delegated(pkg,now);
        final WmSplashVisual.Hint wmHint=carrier?null:WmSplashVisual.hint(pkg,nodes,size.x,size.y,startup);
        final boolean oopzSurface=wmHint==null&&!wmTouchReview.belongsTo(pkg)&&OopzOrigin.context(pkg,startup,nodes,carrier);
        final OopzLeftSkipVisual.Hint oopzLeftHint=oopzSurface?OopzLeftSkipVisual.hint(pkg,nodes,size.x,size.y,startup):null;
        if(carrier&&!oopzSurface){resetPixelProofs();visualStatus("OOPZ来源窗口未通过当前页面校验，未请求画面或点击；图片预览、输入页和过期来源均不处理");return false;}
        if(!oopzSurface)surfaceProof.reset();
        if(wmHint==null)wmPairProof.reset();
        final boolean canvasEligible=wmHint==null&&!jm&&!volunteer&&!PicaVisual.trusted(pkg)&&CanvasSkipVisual.context(pkg,startup,nodes);
        final boolean canvasSurface=canvasEligible&&splash&&AdSurface.present(nodes,size.x,size.y);
        final boolean canvasNativeAd=canvasEligible&&(canvasSurface||CanvasSkipVisual.nativeAd(nodes));
        final boolean miniProgramEligible=splash&&wmHint==null&&!oopzSurface
            &&MiniProgramSkipVisual.actionContext(pkg,startup,nodes,size.x,size.y);
        final CanvasSkipVisual.LabelHint canvasLabel=canvasSurface&&!oopzSurface&&!miniProgramEligible?label:null;
        if(splash&&!reviewing&&splashActions.noticeBudget()&&PicaVisual.noticeButtons(pkg,nodes,size.x,size.y))
            startupProbe.skipLabel(now);
        final boolean jump=JumpPromo.OWNER.equals(pkg);
        final boolean jumpCaption=jump&&JumpPromo.visibleCaption(nodes,size.x,size.y);
        final boolean chargeJump=jumpCaption&&!startup&&!reviewing&&!pixelPairPending&&renderProbes.ready(1,now);
        if(canvasSurface)startupProbe.surface(now);
        else if(splash&&canvasNativeAd&&!weakStartupEvidenceSeen){startupProbe.evidence(now);weakStartupEvidenceSeen=true;}
        if(canvasLabel!=null||miniProgramEligible&&MiniProgramSkipVisual.skipHint(nodes,size.x,size.y))
            startupProbe.skipLabel(now);
        boolean slowWatch=!reviewing&&!timedClose.active()&&!jmCaption&&(DelayedAdWatch.active(pkg,splashActions.finished())
            ||picaNoticeWatch(pkg,now)&&(splashActions.finished()||now-enteredAt>=StartupProbe.WINDOW));
        boolean hasAd=SplashVisual.context(pkg,startup,nodes);
        // A label/image is a reason to bring an existing slot forward, not to turn on screen polling.
        boolean budgetedSplash=splash&&!chargeJump&&!slowWatch&&!jm&&wmHint==null&&!volunteer&&!oopzSurface
            &&!reviewing&&!pixelPairPending&&!timedClose.active()&&!picaSequence&&(!hasAd||!PicaVisual.trusted(pkg));
        if(!budgetedSplash||!canvasSurface&&!miniProgramEligible)startupProbe.cancelSurfaceRetry();
        visualInteresting=reviewing||(splash?hasAd||volunteer||oopzSurface:panelEvidence);
        if(!splash&&chargePanel&&panelDelay>0){queueKnownRead(now,now+Math.max(panelDelay,pixelDelay(now)),false);return false;}
        if((WmSplashVisual.applies(pkg)||WmSplashVisual.hasControl(nodes)||wmTouchReview.belongsTo(pkg))&&wmHint==null&&!oopzSurface) {
            boolean alreadyWaiting=wmTouchReview.awaitingTarget();
            if(startup&&wmTouchReview.missing(pkg,displayId(root),size.x,size.y,now)) {
                if(!alreadyWaiting)actionStep(pkg,"WM_REVIEW_GAP：暂未读到SDK按钮，清除旧目标和帧确认；保留剩余一次触摸预算，仅等待当前控件重新出现；不代表广告已关闭");
                visualStatus("WM复查暂停：当前无SDK跳过按钮，未点击；剩余观察="+wmTouchReview.remaining(now)+"ms；重新出现后需两帧核验");
                visualFollowup.clear();burstUntil=Math.max(burstUntil,now+1000);queue(450);return false;
            }
            visualStatus(wmTouchReview.belongsTo(pkg)?"WM开屏：此前已尝试触摸，复查时限或预算已结束；广告是否关闭仍未知":"WM开屏：未取得符合位置、文字和ID要求的SDK跳过控件，不点击");
            endVisualFollowup("当前未读到 SDK 跳过按钮");return false;
        }
        if(jm&&!reviewing&&!splashActions.finished()) {
            timedClose.caption(root.getWindowId(),jmCaption,now);
            if(!ScanPacing.jmNeedsPixels(timedClose.active(),jmCaption,hasAd)) {
                visualStatus("省电等待选线：未读到广告提示，线路由你选择，界面事件到达后重新核验");return false;
            }
            long probeAt=timedClose.active()?timedClose.nextProbeAt(now):jmCaption?timedClose.captionProbeAt(now):-1;
            if(probeAt>now){
                queueKnownRead(now,probeAt,false);
                visualStatus("JM 广告计时：下次核验="+(probeAt-now)+"ms，等待期间暂停取帧");return false;
            }
            // If the X renders late, the existing follow-up lane can check again briefly.
            if(jmCaption&&!timedClose.active()&&probeAt>=0)burstUntil=Math.max(burstUntil,probeAt+TimedClose.LATE_X_WINDOW_MS);
        }
        if(splash) {
            if(!reviewing&&splashActions.finished()&&!picaNoticeWatch(pkg,now)){visualStatus("本次进入应用已尝试开屏画面点击，停止重复操作");return false;}
            if(!reviewing&&!chargeJump&&!(jumpCaption&&pixelPairPending)&&!JmVisual.context(pkg,startup,nodes)){
                visualStatus("未请求画面：当前不在广告观察阶段，或页面内容不适用");return false;
            }
            if(slowWatch&&delayedWatch.delay(now)>0) {
                visualStatus((jm?"等待选线后的广告，线路请手动选择":"等待可能出现的下一条公告")+"；下次探测="+delayedWatch.delay(now)+"ms");
                queue(delayedWatch.delay(now));return false;
            }
            if(budgetedSplash) {
                sparseProbeWait=true;long planned=startupProbe.delay(now);
                if(planned<0){visualStatus("本次启动的画面探测计划已完成，未找到支持的目标");return false;}
                if(planned>0){queueStartupSlot();visualStatus("等待下一次启动画面探测，剩余="+planned+"ms");return false;}
            }
        } else if(!biliPanelContext) {
            if(!biliLaunchEligible){
                resetPixelProofs();endVisualFollowup("当前没有可用的广告面板探测");
                visualStatus(renderedControls>0?renderedPanelWait(renderedState)
                    :panelEvidence?"B站暂停广告：本次面板有限探测结束，等待新广告证据"
                    :"未请求画面：无当前B站广告面板上下文，也不在开屏探测阶段");
                return false;
            }
            if(!reviewing&&!pixelPairPending){
                sparseProbeWait=true;long planned=startupProbe.delay(now);
                if(planned<0){visualStatus("B站开屏有限探测计划已完成，停止无标签画面读取");return false;}
                if(planned>0){queueStartupSlot();visualStatus("B站无标签开屏：等待下一次有限探测，剩余="+planned+"ms");return false;}
            }
        }
        now=SystemClock.uptimeMillis();boolean earlySurface=budgetedSplash&&startupProbe.surfaceRetryPending();
        long delay=earlySurface?visualReview.requestDelay(now,true):pixelDelay(now);
        if(delay>0){
            pixelOnly=true;visualStatus("等待画面读取频率限制，剩余="+delay+"ms");
            if(sparseProbeWait)queueStartupSlot();
            else if(delay<1500&&(now+delay<burstUntil||adFocus.rapid(now)||chargePanel||chargeRendered||chargeJump))queue(delay);
            return false;
        }
        if(budgetedSplash)startupProbe.requested(now);
        if(!splash&&!biliPanelContext&&!reviewing&&!pixelPairPending)startupProbe.requested(now);
        if(chargePanel){if(panelProbes.delay(root.getWindowId(),now)!=0)return false;panelProbes.requested(root.getWindowId(),now);}
        if(chargeRendered)renderProbes.requested(renderedControls,now,lateBiliPanel);
        if(chargeJump)renderProbes.requested(1,now);
        delayedWatch.requested(now);
        visualStatus((canvasLabel==null?"正在请求本地画面":"按当前原生跳过标签请求局部画面核验")+"；本次启动的探测次数="+startupProbe.count());
        int token=generation,windowId=root.getWindowId(),display=displayId(root);
        VisualReview.Context context=null;
        if(metadataConfirmedWindow==windowId&&readRevision==visualWindowRevision){
            if(!splash&&readLayoutRevision==biliLayoutRevision)context=new VisualReview.Context(now,readRevision,readLayoutRevision);
            else if(miniProgramEligible||jump&&(startup||jumpCaption)||PicaVisual.trusted(pkg)&&startup)context=new VisualReview.Context(now,readRevision);
        }
        final String cacheScene=splash&&!earlySurface&&canvasLabel==null&&!confirmedWork(now)&&wmHint==null&&oopzLeftHint==null&&!volunteer&&!PicaVisual.trusted(pkg)&&!jm
            ?pkg+"|"+token+"|"+windowId+"|"+display+"|"+size.x+"x"+size.y+"|"+canvasEligible+"|"+canvasNativeAd+"|"+oopzSurface+"|"+carrier+"|"+miniProgramEligible:null;
        BiliPauseNotice.Area area=splash?null:biliNoticeArea;
        return captureVisual(new CapturePlan(pkg,splash,token,windowId,display,size,budgetedSplash&&canvasSurface,
            (screenshot,full,negatives)->VisualFrame.analyze(screenshot,splash,pkg,jmCaption,wmHint,volunteer,oopzSurface,oopzLeftHint,carrier,canvasEligible,canvasNativeAd,miniProgramEligible,negatives,full?cacheScene:null,biliHint,biliLaunchEligible,biliPanelContext,drawnPanelContext||renderedContext,VisualFrame.Focus.ALL,area,canvasLabel),context),FULL,now,splash?null:nodes);
    }
    private static String renderedPanelWait(RenderedPanelProbes.State state){
        switch(state){
            case ATTEMPTED:return "B站绘制面板：当前窗口已尝试关闭，避免重复触摸";
            case COOLDOWN:return "B站绘制面板：当前有绘制层线索，处于取帧冷却，等待后续界面事件";
            case STABLE:return "B站绘制面板：绘制层线索仍在，布局未明显变化，等待后续界面事件";
            case EXHAUSTED:return "B站绘制面板：当前一轮发现名额已用完";
            default:return "B站绘制面板：本次未取得可用探测机会";
        }
    }
    private boolean captureVisual(CapturePlan plan,int lane,long now){
        return captureVisual(plan,lane,now,null);
    }
    // Only the first callback can consult the discovery snapshot. The scheduled
    // confirmation retains the checked anchors and revisions, never the node list.
    private boolean captureVisual(CapturePlan plan,int lane,long now,List<AdMatcher.Node> discovery){
        int token=plan.generation,serial=++visualSerial,windowId=plan.window,display=plan.display;
        int windowRevision=visualWindowRevision;
        captureWindow=windowId;
        String pkg=plan.pkg;boolean splash=plan.splash;
        if(lane==FULL){lastDiscovery=plan;lastDiscoveryAt=now;}
        if("tv.danmaku.bili".equals(pkg))renderProbes.biliFrameRequested(windowId,now,lane==BILI_NOTICE_PREVIEW);
        visualReview.requested(now);frameRequests++;pixelOnly=true;capturingVisual=true;busy=true;
        try {
            takeScreenshot(display,visionWorker,new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult screenshot) {
                    if(token!=generation||serial!=visualSerial||prefs==null||!prefs.getBoolean("running",true)
                        ||!visualEnabled(pkg,splash)) {screenshot.getHardwareBuffer().close();return;}
                    try {
                        if(!visualWindow(plan)) {
                            String why=visualWindowMismatch;screenshot.getHardwareBuffer().close();handler.post(()->visualCaptureFailed(token,serial,"画面校验取消："+why+"；未读取或点击"));return;
                        }
                        if(lane==PANEL_OUTCOME&&(windowRevision!=visualWindowRevision||metadataConfirmedWindow!=windowId)){
                            screenshot.getHardwareBuffer().close();
                            handler.post(()->visualCaptureFailed(token,serial,"底部广告点击后窗口发生变化，无法复查"));return;
                        }
                    } catch(RuntimeException error) {
                        screenshot.getHardwareBuffer().close();handler.post(()->visualCaptureFailed(token,serial,"画面所属窗口校验异常"));return;
                    }
                    VisualFrame.Data frame=lane==MINI_PROGRAM_PAIR?VisualFrame.analyzeMiniProgramPair(screenshot,negativeFrames)
                        :biliRenderedProbe(lane)||lane==PANEL_OUTCOME&&"tv.danmaku.bili".equals(pkg)?VisualFrame.analyzeRenderedPanel(screenshot,negativeFrames)
                        :plan.reader.read(screenshot,lane==FULL,negativeFrames);
                    handler.post(()-> {
                        try{
                            if(lane==PANEL_OUTCOME&&windowRevision!=visualWindowRevision)
                                visualCaptureFailed(token,serial,"底部广告点击后窗口发生变化，无法复查");
                            else visualFrameReady(plan,serial,lane,frame,discovery);
                        }
                        catch(RuntimeException error){visualCaptureFailed(token,serial,"画面回调处理异常："+error.getClass().getSimpleName());}
                        finally{queueBiliPauseProbe(windowId,SystemClock.uptimeMillis());scheduleWatch();}
                    });
                }
                @Override public void onFailure(int error) {
                    handler.post(()->visualCaptureFailed(token,serial,"SCREENSHOT_ERROR_"+error
                        +(error==6?"：系统保护内容，不读取该画面":error==2?"：系统未授予画面读取能力，请重新开JUMP无障碍":"")));
                }
            });
            handler.postDelayed(()-> {
                if(token==generation&&serial==visualSerial&&capturingVisual) {
                    visualCaptureFailed(token,serial,"VISUAL_CAPTURE_TIMEOUT：2秒内未得到画面，未点击");
                    visualSerial++;
                }
            },2000);
            return true;
        } catch(RuntimeException error) {visualCaptureFailed(token,serial,"画面请求失败："+error.getClass().getSimpleName());return false;}
    }
    private long pixelDelay(long now){return visualReview.requestDelay(now,pixelPairPending);}
    private void queueVisualRetry() {
        long now=SystemClock.uptimeMillis();
        boolean bili="tv.danmaku.bili".equals(foreground);
        if(!visualEnabled(!bili))return;
        long panelDelay=bili?panelProbes.delay(captureWindow,now):-1;
        if(panelDelay>=0)queueKnownRead(now,now+Math.max(panelDelay,pixelDelay(now)),false);
        else if((!splashActions.finished()||wmTouchReview.active()||picaNoticeWatch(foreground,now))&&visualStartup(now))queue(500);
    }
    private void visualCaptureFailed(int token,int serial,String reason) {
        if(token!=generation||serial!=visualSerial)return;
        capturingVisual=false;busy=false;resetPixelProofs();endVisualFollowup("复查画面不可用");visualStatus(reason);queueVisualRetry();
        queueBiliPauseProbe(captureWindow,SystemClock.uptimeMillis());scheduleWatch();
    }
    private void visualFrameReady(CapturePlan plan,int serial,int lane,VisualFrame.Data frame,List<AdMatcher.Node> discovery) {
        String pkg=plan.pkg;boolean splash=plan.splash;int token=plan.generation,windowId=plan.window,display=plan.display;Point size=plan.size;
        if(token!=generation||serial!=visualSerial)return;
        capturingVisual=false;busy=false;
        if(frame.error!=null){resetPixelProofs();endVisualFollowup("复查画面处理失败");visualStatus("画面处理失败："+frame.error);queueVisualRetry();return;}
        long now=SystemClock.uptimeMillis(),age=now-frame.timestamp;
        if(!visualFollowup.current(pkg,windowId,now))endVisualFollowup("原窗口已变化或复查到期");
        if(!VisualReview.currentFrame(age,frame.width,frame.height,size.x,size.y)) {
            resetPixelProofs();endVisualFollowup("复查画面过期或尺寸变化");
            visualStatus("VISUAL_STALE：画面尺寸已变化或帧过期，年龄="+age+"ms，图形分析="+frame.analysisMs+"ms，未点击");queueVisualRetry();return;
        }
        BiliVisual.Result result=frame.result;pixelPairPending=false;
        if(lane==PANEL_OUTCOME){
            if(!visualFollowup.current(pkg,windowId,now))return;
            visualFollowup.clear();
            boolean seen=result.found()||result.partialPanel;
            if(seen&&frame.webAnchor){
                PanelProbeBudget budget=webAnchorBudget(frame.webAnchorFooter);
                if(budget.retryVisible(windowId,now)){
                    resetPixelProofs();
                    queueKnownRead(now,now+budget.delay(windowId,now),false);
                    actionStep(pkg,"网页广告仍在，稍后重新识别一次");
                }
            }
            if(!seen){
                if(frame.webAnchor&&webOverlayAttempt==windowId){
                    webOverlayAttempt=-1;
                    webAnchorProbes.retryVisible(windowId,now);
                    long next=webAnchorProbes.delay(windowId,now);
                    if(next>=0)queueKnownRead(now,now+next,false);
                }
                visualReview.clearScene();
                if("tv.danmaku.bili".equals(pkg))renderProbes.panelGone(windowId,now);
            }
            String outcome=seen?"VISUAL_OUTCOME_PANEL_VISIBLE：点击后同窗口仍看到面板图形"
                :"VISUAL_OUTCOME_PANEL_NOT_SEEN：点击后同窗口未再看到面板图形";
            actionStep(pkg,outcome);visualStatus(outcome);return;
        }
        if(frame.biliPauseChecked&&!frame.biliPauseNotice)renderProbes.observeNoticeGone(now);
        if(frame.biliPauseChecked&&!renderProbes.noticeAttempted()&&renderProbes.canRefreshNotice(windowId,now)){
            if(frame.biliPauseNotice)noticeStatus(windowId,"找到取消，等待两帧确认");
            else if(!result.found()&&lane==FULL)noticeStatus(windowId,"未确认同排倒计时、展示广告和取消");
            else if(lane==BILI_NOTICE_PAIR||lane==BILI_NOTICE_REFRESH)noticeStatus(windowId,"第二帧未再看到完整倒计时");
        }
        if(lane==BILI_NOTICE_PREVIEW&&!result.found())return;
        if(frame.biliPauseNotice){
            if(renderProbes.noticeAttempted()){visualStatus("广告预告：本次已尝试取消，等待检查底部面板");return;}
            if(armBiliPause(windowId,frame.timestamp,now,RenderedPanelProbes.PauseSource.NOTICE_FRAME))renderProbes.pauseRequested(now);
        }
        if(!splash&&!frame.biliLaunch&&!frame.biliPauseNotice&&result.found()&&(panelProbes.attemptedIn(windowId)
            ||frame.renderedPanel&&renderProbes.attempted()&&visualFollowup.current(pkg,windowId,now))){
            resetPixelProofs();endVisualFollowup("复查仍匹配广告面板图形");visualStatus("B站暂停广告：仍匹配面板图形，本次已尝试，停止重复点击");return;
        }
        if(result.found()&&(lane==CANVAS_PAIR&&!frame.canvasSkip||lane==WEB_ANCHOR_PAIR&&!frame.webAnchor||lane==BILI_LAUNCH_PAIR&&!frame.biliLaunch
            ||lane==BILI_PANEL_PAIR&&(frame.biliLaunch||!result.requiresPair)||biliRenderedProbe(lane)&&(!frame.renderedPanel||!result.requiresPair)
            ||lane==BILI_NOTICE_PAIR&&!frame.biliPauseNotice&&!frame.renderedPanel
            ||lane==BILI_NOTICE_REFRESH&&!frame.biliPauseNotice||lane==JM_CLOCK&&!frame.timedClose)){
            resetPixelProofs();visualStatus("轻量复查目标类型已变化，等待完整扫描；未点击");queueVisualRetry();return;
        }
        if(!splash&&result.found()&&result.requiresPair) {
            boolean panel=frame.renderedPanel||frame.webAnchor;
            if(panel||frame.biliPauseNotice)visualInteresting=true;
            CanvasSkipVisual.Proof proof=panel?renderedPairProof:biliPairProof;
            long previousFrame=proof.lastFrame();
            if(panel)biliPairProof.reset();else renderedPairProof.reset();
            if(!proof.confirm(pkg,windowId,display,frame.width,frame.height,result,frame.timestamp,now)) {
                String interval=previousFrame>=0?"，帧间隔="+(frame.timestamp-previousFrame)+"ms":"";
                if(lane==BILI_RENDERED_REFRESH||lane==BILI_RENDERED_RETRY||lane==BILI_NOTICE_REFRESH||lane==WEB_ANCHOR_PAIR){
                    resetPixelProofs();visualStatus("广告按钮补帧未通过位置或时限核验；未点击"+interval);queueVisualRetry();return;
                }
                pixelPairPending=true;visualStatus(result.reason+"；等待同窗口新画面，图形分析="+frame.analysisMs+"ms"+interval);
                burstUntil=Math.max(burstUntil,now+1500);
                if(frame.webAnchor)
                    scheduleLightProbe(plan,WEB_ANCHOR_PAIR,visualReview.pairedRequestAt(now,frame.timestamp),now);
                else if((lane==FULL||lane==BILI_NOTICE_PAIR)&&frame.renderedPanel&&"tv.danmaku.bili".equals(pkg)){
                    VisualReview.BiliContext anchors=discoveryPanel(plan,frame,discovery,now);
                    if(anchors!=null)scheduleLightProbe(plan.checkedBili(anchors),BILI_RENDERED_PAIR,
                        visualReview.pairedRequestAt(now,frame.timestamp),now);
                    else prepareBiliPair(plan,serial,BILI_RENDERED_PAIR,frame,now);
                }
                else if((lane==FULL||lane==BILI_NOTICE_PREVIEW)&&frame.biliPauseNotice)
                    prepareNoticePair(plan,serial,BILI_NOTICE_PAIR,frame,now);
                else if(lane==BILI_RENDERED_RESTART)
                    scheduleLightProbe(plan,BILI_RENDERED_REFRESH,visualReview.pairedRequestAt(now,frame.timestamp),now);
                else if(lane==BILI_RENDERED_PAIR)
                    scheduleLightProbe(plan,BILI_RENDERED_RETRY,visualReview.pairedRequestAt(now,frame.timestamp),now);
                else if(lane==FULL)scheduleLightProbe(plan,frame.biliLaunch?BILI_LAUNCH_PAIR:BILI_PANEL_PAIR,now+Math.max(120,pixelDelay(now)),now);
                else queue(Math.max(120,pixelDelay(now)));return;
            }
        } else {biliPairProof.reset();renderedPairProof.reset();}
        if(result.found()||frame.picaWaiting)adActiveUntil=now+2000;
        if(frame.canvasSkip||frame.biliLaunch)visualInteresting=true;
        // A retry has its own consecutive-frame proof; do not make it wait for two nested pairs.
        if(!frame.wmPair||wmTouchReview.belongsTo(pkg))wmPairProof.reset();
        else if(!wmPairProof.confirm(pkg,windowId,display,frame.width,frame.height,frame.wmHint,result,frame.timestamp,now)) {
            pixelPairPending=true;visualStatus("WM：SDK控件和当前跳过字形已匹配，等待第二张同位置新画面；图形分析="+frame.analysisMs+"ms");
            burstUntil=Math.max(burstUntil,now+1500);queue(Math.max(120,pixelDelay(now)));return;
        }
        if(frame.canvasSkip) {
            if(!result.found())canvasProof.reset();
            else if(!canvasProof.confirm(pkg,windowId,display,frame.width,frame.height,result,frame.timestamp,now,frame.canvasLabel!=null)) {
                pixelPairPending=true;visualInteresting=true;visualStatus((frame.jumpPromo?"Jump 抽奖活动":"通用绘制跳过")
                    +"：等待第二张当前窗口新画面；"+result.reason);
                burstUntil=Math.max(burstUntil,now+1500);
                if(lane==FULL&&frame.miniProgramSkip)
                    scheduleLightProbe(plan,MINI_PROGRAM_PAIR,visualReview.pairedRequestAt(now,frame.timestamp),now);
                else if(lane==FULL&&!WmSplashVisual.applies(pkg)&&!frame.oopzCarrier)
                    scheduleLightProbe(plan,CANVAS_PAIR,visualReview.pairedRequestAt(now,frame.timestamp),now);
                else queue(Math.max(120,pixelDelay(now)));return;
            }
        } else canvasProof.reset();
        if(frame.oopzSurface) {
            if(!result.found())surfaceProof.reset();
            else if(!surfaceProof.confirm(pkg,windowId,display,frame.width,frame.height,result,frame.timestamp,now,frame.oopzCarrier)) {
                pixelPairPending=true;visualStatus((frame.oopzBottom?(frame.oopzLeftHint!=null?"OOPZ左下角：当前广告标识、独立标签、跳过两字、倒计时及菜单已匹配":"OOPZ左下角：当前跳过两字、倒计时、广告徽标及顶部菜单已匹配"):frame.oopzHeader?"OOPZ页头：跳过两字、后缀数字及圆环/圆点菜单已匹配":frame.oopzLeftHint!=null?"OOPZ左上：当前标签、跳过两字和右侧倒计时已匹配":"OOPZ：SDK控件缺失，当前帧已匹配倒计时、分隔线和跳过两字")+"，等待第二张同位置新画面；图形分析="+frame.analysisMs+"ms");
                burstUntil=Math.max(burstUntil,now+1500);queue(Math.max(120,pixelDelay(now)));return;
            }
        }
        if(frame.kind==SplashActions.PICA_NOTICE) {
            splashActions.noticeVisible();
            if(splashActions.allowsNotice(frame.noticeSignature,windowId))visualReview.clearScene();
            else {visualStatus("公告已尝试或本次两条公告预算已用完；已尝试="+splashActions.noticeCount()+"，未重复点击");queueVisualRetry();return;}
        } else if(PicaVisual.trusted(pkg))splashActions.noticeAbsent(now);
        if(frame.picaScene){picaSequence=true;visualInteresting=true;timedClose.clear("已确认其他广告阶段");}
        if(result.found()&&(!splash||frame.timedClose||frame.circularSkip||frame.wmHint!=null||visualInteresting))visualInteresting=true;
        if(frame.kind!=visualKind){visualReview.clearScene();visualKind=frame.kind;}
        if(frame.picaWaiting) {
            if(splashActions.finished()) {
                visualStatus("点击后未再看到左上角X；实际广告状态未知，停止重复操作");endVisualFollowup("当前画面未再次匹配关闭图形");return;
            }
            visualStatus(frame.result.reason+"；约450ms后继续探测，未提交点击");
            burstUntil=Math.max(burstUntil,Math.min(enteredAt+StartupProbe.WINDOW,now+4500));
            queue(450);return;
        }
        int x=frameX(plan,frame,result.x),y=frameY(plan,frame,result.y);
        final int wordX=x,wordY=y;
        if(!frame.jumpPromo&&frame.canvasLabel==null&&(frame.canvasSkip||frame.oopzSurface||frame.biliLaunch)&&result.found())x=Math.round(WmSplashVisual.touchX(result,false)*size.x/(float)frame.analysisWidth);
        boolean wmRetry=false;
        if(frame.wmHint!=null) {
            if(!result.found()&&wmTouchReview.active()) {
                wmTouchReview.pause(now);visualFollowup.clear();
                visualStatus("WM复查暂停：当前帧未看清跳过两字，未点击；剩余观察="+wmTouchReview.remaining(now)+"ms；需重新取得两帧完整目标");
                burstUntil=Math.max(burstUntil,now+1000);queue(450);return;
            }
            else if(result.found()) {
                WmTouchReview.Decision wm=wmTouchReview.observe(pkg,windowId,display,frame.wmHint,wordX,wordY,frame.timestamp,now);
                if(wm==WmTouchReview.Decision.WAIT) {
                    visualStatus("WM复查：当前窗口的SDK按钮和跳过文字已匹配，等待至少1800ms及两张连续新画面后补一次；已尝试="+wmTouchReview.attempts()+"，剩余观察="+wmTouchReview.remaining(now)+"ms");
                    queue(Math.max(120,Math.min(450,Math.max(wmTouchReview.delay(now),pixelDelay(now)))));return;
                }
                if(wm==WmTouchReview.Decision.STOP) {
                    actionStep(pkg,"WM_REVIEW_STOP：重复次数、时限、窗口或目标位置不符合补点条件，不再点击");
                    visualStatus("WM复查结束：停止重复触摸，实际广告状态仍需确认");endVisualFollowup("SDK 的独立复查已结束");return;
                }
                wmRetry=wm==WmTouchReview.Decision.RETRY;
                x=Math.round(WmSplashVisual.sdkTouchX(pkg,result,wmRetry)*size.x/(float)frame.analysisWidth);
            }
        }
        if(frame.timedClose&&!splashActions.finished()) {
            long wait=timedClose.remaining(windowId,x,y,Math.max(3,size.x/100),now);
            boolean jm=DelayedAdWatch.jm(pkg);
            if(wait>0||jm&&!timedClose.readyFrame(frame.timestamp)) {
                visualStatus("已定位红色X，等待广告计时结束；剩余="+wait+"ms；"+timedClose.describe(now));
                burstUntil=Math.max(burstUntil,Math.min(enteredAt+StartupProbe.WINDOW,now+wait+1000));
                if(jm)scheduleLightProbe(plan,JM_CLOCK,Math.max(timedClose.nextProbeAt(now),now+Math.max(120,pixelDelay(now))),now);
                else queue(Math.max(120,Math.min(500,Math.max(wait,pixelDelay(now)))));return;
            }
            visualStatus("广告计时已结束，当前红X已确认，立即校验点击；"+timedClose.describe(now));
        } else if(timedClose.active()) {
            boolean kept=timedClose.missing(windowId,now);
            visualStatus((kept?"本帧未确认红色X，保留计时，禁止按旧画面点击；":"红色X等待已重置；")+timedClose.describe(now));
            if(kept) {visualInteresting=true;burstUntil=Math.max(burstUntil,now+1000);queue(500);return;}
        }
        PanelProbeBudget webBudget=frame.webAnchor?webAnchorBudget(frame.webAnchorFooter):null;
        VisualReview.Action decision=webBudget==null
            ?wmRetry||frame.biliPauseNotice?VisualReview.Action.READY:visualReview.observe(result.found())
            :!result.found()?VisualReview.Action.NO_TARGET
            :webBudget.attemptedIn(windowId)?VisualReview.Action.ALREADY_ATTEMPTED:VisualReview.Action.READY;
        String detail=result.reason+"；画面年龄="+age+"ms，图形分析="+frame.analysisMs+"ms，分析尺寸="+frame.analysisWidth+"×"+frame.analysisHeight
            +(result.found()?"，实际目标中心=("+x+","+y+")":"");
        if(decision==VisualReview.Action.NO_TARGET) {
            boolean wasReview=visualFollowup.pending();
            visualStatus((wasReview?"画面复查未再匹配广告目标，实际关闭结果未核实；":"未定位到目标；")+detail);
            endVisualFollowup("当前画面未再次匹配广告目标");
            if(lane==FULL&&result.partialPanel&&"tv.danmaku.bili".equals(pkg)
                &&renderProbes.retryRenderingPanel(windowId,frame.timestamp,now)){
                visualStatus("BILI_PANEL_LOADING：已识别底部面板，等待广告标识显示；安排一次复查");return;
            }
            if(lane==FULL&&(plan.strongSurfaceDiscovery||frame.miniProgramDisclosure)&&startupProbe.retrySurface(windowId,now)){
                sparseProbeWait=true;queueStartupSlot();
                visualStatus((frame.miniProgramDisclosure?"小程序广告标识和菜单已确认":"当前全屏广告已确认")
                    +"，跳过字形尚未匹配；一次提前复查，使用未用的常规探测名额");return;
            }
            long panelNext=!splash?(webBudget==null?panelProbes:webBudget).delay(windowId,now):-1;
            if(panelNext>=0){
                queueKnownRead(now,now+Math.max(panelNext,pixelDelay(now)),false);
                if(frame.webAnchor&&panelNext>500&&visualEnabled(pkg,true)&&!splashActions.finished())queueStartupSlot();
                return;
            }
            long wait=pixelDelay(now);if(now+wait<burstUntil||adFocus.rapid(now))queue(Math.max(ScanPacing.followup(confirmedWork(now)),wait));return;
        }
        if(decision==VisualReview.Action.ALREADY_ATTEMPTED){
            visualStatus("原广告图形仍在，本次已尝试，停止重复点击；"+detail);
            endVisualFollowup("复查仍匹配广告目标");
            return;
        }
        if((splash||frame.biliLaunch)&&!wmRetry&&!splashActions.allows(frame.kind)) {
            visualStatus("该阶段已经尝试，停止重复点击；"+detail);queueVisualRetry();return;
        }
        long finalCheckStarted=SystemClock.uptimeMillis();
        int labelX=frameX(plan,frame,result.adLabelX),labelY=frameY(plan,frame,result.adLabelY);
        int checkedWindowRevision=visualWindowRevision,checkedTreeRevision=biliLayoutRevision;
        String cancelReason="";
        long noticeEnds=frame.biliPauseNotice?renderProbes.noticeDeadline(windowId):-1;
        long actionDeadline=frame.biliPauseNotice?VisualReview.biliNoticeActionDeadline(frame.timestamp,noticeEnds):Long.MAX_VALUE;
        if(!visualEnabled(pkg,splash))cancelReason="画面处理设置已关闭";
        else if(!visualWindow(plan,frame,x,y,labelX,labelY,actionDeadline))
            cancelReason=visualWindowMismatch.isEmpty()?"当前广告上下文复查未通过":visualWindowMismatch;
        else if(frame.biliPauseNotice&&!frame.usedRecentContext&&(!visualWindow(plan)||metadataConfirmedWindow!=windowId))
            cancelReason=visualWindowMismatch.isEmpty()?"播放器前台窗口未确认":visualWindowMismatch;
        else if((frame.biliPauseNotice||frame.webAnchor||frame.kind==SplashActions.PICA_NOTICE)&&checkedWindowRevision!=visualWindowRevision)
            cancelReason="关闭按钮核验期间窗口已变化";
        else if(frame.biliPauseNotice&&checkedTreeRevision!=biliLayoutRevision)
            cancelReason=NOTICE_CONTEXT_CHANGED;
        else if(frame.biliPauseNotice&&SystemClock.uptimeMillis()>=actionDeadline)
            cancelReason=NOTICE_REVIEW_TIMEOUT;
        else if(!VisualReview.currentFrame(SystemClock.uptimeMillis()-frame.timestamp,frame.width,frame.height,size.x,size.y)){
            cancelReason="最终画面已过期或显示尺寸变化";
            long checkedAt=SystemClock.uptimeMillis();
            if(frame.renderedPanel&&lane!=BILI_RENDERED_REFRESH&&"tv.danmaku.bili".equals(pkg)){
                long due=visualReview.pairedRefreshAt(checkedAt,frame.timestamp);
                boolean restart=due<0;
                if(restart)due=visualReview.panelRestartAt(checkedAt,frame.timestamp,
                    checkedWindowRevision==visualWindowRevision&&metadataConfirmedWindow==windowId,
                    lane==BILI_RENDERED_RESTART);
                if(due>=0){
                    if(restart)resetPixelProofs();
                    pixelPairPending=true;
                    visualStatus(restart?"面板复查耗时"+(checkedAt-frame.timestamp)+"ms，丢弃旧画面，重新确认两帧"
                        :"VISUAL_REFRESH：最终复查通过，原画面已过期（"+(checkedAt-frame.timestamp)+"ms）；补取一次当前窗口新画面");
                    VisualReview.BiliContext checked=frame.usedRecentContext?null
                        :checkedBiliAnchors(checkedWindowRevision,checkedTreeRevision,x,y,labelX,labelY);
                    scheduleLightProbe(checked==null?plan:plan.checkedBili(checked),restart?BILI_RENDERED_RESTART:BILI_RENDERED_REFRESH,due,checkedAt);return;
                }
            }
        }
        if(frame.biliPauseNotice&&lane!=BILI_NOTICE_REFRESH
            &&(NOTICE_REVIEW_TIMEOUT.equals(cancelReason)||NOTICE_CONTEXT_CHANGED.equals(cancelReason))
            &&checkedWindowRevision==visualWindowRevision){
            long checkedAt=SystemClock.uptimeMillis();
            if(visualReview.biliNoticeRefreshAt(checkedAt,frame.timestamp,noticeEnds)>=0){
                pixelPairPending=true;
                visualStatus("VISUAL_REFRESH："+cancelReason+"，先复查播放器，再取一次新画面");
                prepareNoticePair(plan,serial,BILI_NOTICE_REFRESH,frame,checkedAt);return;
            }
        }
        if(!cancelReason.isEmpty()) {
            if(frame.biliPauseNotice){biliPairProof.reset();noticeStatus(windowId,cancelReason+"，未点击");}
            String anchor=frame.renderedPanel?"；关闭=("+x+","+y+")，画面广告标识=("+labelX+","+labelY+")":"";
            visualStatus("VISUAL_CANCELLED："+cancelReason+"；未点击，最终画面年龄="+(SystemClock.uptimeMillis()-frame.timestamp)
                +"ms"+anchor+"；"+rootWindowDiagnostic);return;
        }
        String key=pkg+"|visual|"+x+","+y+(frame.webAnchorFooter?"|web-footer":"")
            +(frame.kind==SplashActions.PICA_NOTICE?"|notice-window="+windowId:"");now=SystemClock.uptimeMillis();
        if(frame.biliPauseNotice&&now>=actionDeadline){
            visualStatus("VISUAL_CANCELLED：上方取消按钮已超过可操作时限，等待底部面板复查");return;
        }
        detail+="；取帧方式="+(lane==BILI_NOTICE_PAIR?"第二张画面局部核验倒计时":lane==FULL?"首次取帧":lane==JM_CLOCK?"按计时点轻量核验后请求":lane==BILI_RENDERED_REFRESH||lane==BILI_NOTICE_REFRESH?"过期后一次新帧复核":"第二帧轻量核验后请求")
            +(frame.usedRecentContext?"，本轮控件复查后以当前窗口核验=":"，最终完整复查=")+(now-finalCheckStarted)+"ms";
        boolean nextNotice=PicaVisual.trusted(pkg)&&frame.kind==SplashActions.PICA_NOTICE&&splashActions.nextNotice(frame.noticeSignature,windowId);
        if(!(nextNotice?gate.allowsNextNotice(key,now):gate.allows(key,now))){visualStatus("视觉目标受到点击频率限制，未点击");queueVisualRetry();return;}
        endVisualFollowup("进入新的动作核验");
        if(frame.biliPauseNotice)renderProbes.markNoticeAttempt();else if(webBudget==null)visualReview.markAttempt();
        if(splash||frame.biliLaunch) {
            if(frame.kind==SplashActions.PICA_NOTICE)splashActions.markNotice(frame.noticeSignature,windowId);else splashActions.mark(frame.kind);
        }gate.record(key,now);busy=true;
        if(webBudget!=null){
            webBudget.attempted(windowId);
            webOverlayAttempt=WebAnchorVisual.overlayPosition(size.x,size.y,x,y)?windowId:-1;
        }
        else if(!splash&&!frame.biliLaunch&&!frame.biliPauseNotice){
            panelProbes.attempted(windowId);
            renderProbes.finishPause();
        }
        if(frame.renderedPanel)renderProbes.markAttempt();
        if(frame.timedClose&&DelayedAdWatch.jm(pkg))timedClose.clear("已提交红X动作，下一帧只作结果观察");
        if(frame.wmHint!=null)wmTouchReview.mark(pkg,windowId,display,frame.wmHint,wordX,wordY,frame.timestamp,now);
        if(!wmRetry) {
            beginAction(pkg,windowId,"\n目标方式="+visualActionDescription(frame,splash)+"\n实际目标中心=("+x+","+y+")");
        }
        if(wmRetry)actionStep(pkg,"WM_RETRY_CONFIRMED：已重新取得当前窗口="+windowId+"的SDK控件和两张连续新画面；剩余预算内补一次触摸，不复用旧窗口目标；位置=("+x+","+y+")");
        actionStep(actionPackage,"VISUAL_CONFIRMED："+(splash?"已复查开屏广告上下文；":frame.biliLaunch?"已复查当前开屏窗口及两帧右下跳过目标；":frame.biliPauseNotice?"已复查当前视频广告预告；":frame.webAnchor?"已复查当前网页广告按钮；":"当前帧广告面板特征匹配，无需等待前往观看；")+detail);
        if(frame.biliPauseNotice)actionStep(pkg,"BILI_NOTICE_CONFIRMED：两张新画面确认当前广告预告的取消按钮；底部广告仍可独立核验");
        else if(!splash&&result.requiresPair&&!frame.renderedPanel&&!frame.webAnchor)actionStep(pkg,frame.biliLaunch?"BILI_LAUNCH_PAIR_CONFIRMED：当前窗口两张新画面的平台字标、向上箭头、右下跳过、倒计时及胶囊均匹配；最终窗口和启动上下文复查通过，只触摸过字内部，无原生/父节点点击":"BILI_PAIR_CONFIRMED：当前窗口两张新画面的X、三点、深色栏及拖动条均匹配；最终当前广告上下文及面板归属复查通过");
        if(frame.renderedPanel)actionStep(pkg,"RENDERED_PANEL_CONFIRMED：两张新画面均匹配面板关闭图形和独立「广告」标识；当前广告窗口与前台归属复查通过");
        if(frame.canvasSkip)actionStep(pkg,"CANVAS_PAIR_CONFIRMED：同一真实窗口的两张新画面已确认广告证据和跳过布局；最终当前页面核验通过；"+result.reason);
        if(frame.wmPair)actionStep(pkg,"WM_PAIR_CONFIRMED：两张独立新画面已确认当前窗口的相同SDK控件及跳过字形；最终SDK位置复查通过");
        if(frame.oopzSurface)actionStep(pkg,"OOPZ_SURFACE_TOUCH_ONLY："+(frame.oopzBottom?(frame.oopzLeftHint!=null?"两帧均确认左下角跳过、后缀数字及顶部菜单，最终真实窗口、当前广告标识与标签位置复查通过":"两帧均确认左下角跳过、后缀数字、广告徽标及顶部菜单，最终真实窗口复查通过"):frame.oopzHeader?"两帧均确认跳过字形、后缀数字及下方菜单；跳过位置一致，最终前台窗口复查通过":frame.oopzLeftHint!=null?"两帧左上跳过字形与倒计时位置一致，最终广告标识和标签位置复查通过":"两帧当前倒计时/分隔线/跳过位置一致")+"，只触摸‘过’字内部；无控件、父节点点击或补点");
        if(frame.wmHint!=null)actionStep(actionPackage,"WM_TOUCH_ONLY：当前SDK控件再次核验通过；"+(wmRetry?"短触‘过’字内部":"短触‘跳’字内部")+"，时长="+WmSplashVisual.sdkTouchDuration(pkg,wmRetry)+"ms，避开字间隙；根读取="+rootReadMs+"ms；第"+wmTouchReview.attempts()+"次；无控件、父节点或原生补点");
        tapVisual(plan,serial,x,y,frame,wmRetry);
    }
    private String visualActionDescription(VisualFrame.Data frame,boolean splash){
        if(frame.webAnchor)return WebAnchorVisual.overlayPosition(frame.analysisWidth,frame.analysisHeight,frame.result.x,frame.result.y)
            ?"网页插屏广告关闭键":"网页底部广告收起键";
        if(frame.biliPauseNotice)return "B站视频广告预告的取消按钮";
        if(frame.jumpPromo)return "Jump 连续登录抽奖活动的不再出现按钮";
        if(frame.biliLaunch)return "B站全屏开屏：两帧核验右下跳过和倒计时";
        if(!splash)return "广告面板关闭按钮";
        if(frame.kind==SplashActions.PICA_NOTICE)return "哔咔第"+splashActions.noticeCount()+"条公告，不再顯示";
        if(frame.kind==SplashActions.PICA_CLOSE)return "哔咔开屏，左上角白色圆圈X已出现";
        if(frame.timedClose)return "广告计时结束后关闭当前红X，不重复等待";
        return frame.circularSkip?"本地匹配当前圆环与跳过两字":"本地匹配开屏‘跳过’字形";
    }
    private static int frameX(CapturePlan plan,VisualFrame.Data frame,int x){
        return x<0?-1:Math.round(x*plan.size.x/(float)frame.analysisWidth);
    }
    private static int frameY(CapturePlan plan,VisualFrame.Data frame,int y){
        return y<0?-1:Math.round(y*plan.size.y/(float)frame.analysisHeight);
    }
    private void tapVisual(CapturePlan plan,int serial,int x,int y,VisualFrame.Data frame,boolean retry) {
        String pkg=plan.pkg;int token=plan.generation,windowId=plan.window,display=plan.display;
        boolean wm=frame.wmHint!=null,surface=frame.oopzSurface;
        Path path=new Path();path.moveTo(x,y);final int gestureToken=++gestureSerial;
        GestureDescription gesture=new GestureDescription.Builder().setDisplayId(display)
            .addStroke(new GestureDescription.StrokeDescription(path,0,wm?WmSplashVisual.sdkTouchDuration(pkg,retry):surface?140:80)).build();
        boolean accepted=dispatchGesture(gesture,new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gesture) {
                if(token!=generation||serial!=visualSerial||gestureToken!=gestureSerial)return;
                long now=SystemClock.uptimeMillis();
                busy=false;visualFollowup.begin(pkg,windowId,now);if(wm)wmTouchReview.completed();
                if(shakeSensors!=null){shake.clicked(pkg,now);stopShakeSensor();}
                LocalLog.recordAction(SkipService.this,pkg,"画面识别点击",false);
                actionStep(pkg,"VISUAL_GESTURE_COMPLETED：系统报告触摸完成，等待画面观察");
                LocalLog.add(SkipService.this,pkg+"：已执行画面目标位置的手势，实际关闭效果待确认");
                if(frame.biliPauseNotice)noticeStatus(windowId,"系统已完成取消手势");
                visualStatus("手势已完成，等待画面复查；窗口="+windowId+"，位置=("+x+","+y+")"
                    +(frame.biliPauseNotice?"；视频内「取消」已点击":""));
                burstUntil=now+(DelayedAdWatch.jm(pkg)?650:3000);
                if(frame.webAnchor||frame.renderedPanel&&"tv.danmaku.bili".equals(pkg))
                    scheduleLightProbe(plan,PANEL_OUTCOME,now+Math.max(350,pixelDelay(now)),now);
                else queue(visualKind==SplashActions.PICA_NOTICE?Math.max(120,pixelDelay(now)):650);
                queueBiliPauseProbe(windowId,now);
            }
            @Override public void onCancelled(GestureDescription gesture) {
                if(token!=generation||serial!=visualSerial||gestureToken!=gestureSerial)return;
                busy=false;if(wm)wmTouchReview.stop();actionStep(pkg,"VISUAL_GESTURE_CANCELLED：系统取消触摸");visualStatus("系统取消视觉目标手势，停止本次点击");
                queueBiliPauseProbe(windowId,SystemClock.uptimeMillis());
            }
        },handler);
        if(!accepted){busy=false;if(wm)wmTouchReview.stop();actionStep(pkg,"VISUAL_GESTURE_REJECTED");visualStatus("系统未接受视觉目标手势");}
        else {
            actionStep(pkg,"VISUAL_GESTURE_SUBMITTED：系统接受画面目标触摸请求");
            handler.postDelayed(()-> {
                if(token==generation&&serial==visualSerial&&gestureToken==gestureSerial&&busy&&!capturingVisual) {
                    gestureSerial++;busy=false;if(wm)wmTouchReview.stop();visualStatus("视觉手势2秒内无回调，停止本次动作");
                }
            },2000);
        }
    }
    @Override public void onInterrupt() {handler.post(()->resetEnvironment("系统中断，重新核验运行环境"));}
    private void resetPixelProofs(){lightProbe=null;pixelPairPending=false;canvasProof.reset();biliPairProof.reset();renderedPairProof.reset();surfaceProof.reset();wmPairProof.reset();wmTouchReview.pause(SystemClock.uptimeMillis());}
    @Override public void onDestroy() {
        stopping=true;acceptingEvents=false;
        if(instance==this){instance=null;connected=false;}
        handler.post(()-> {cancel();scanner.quitSafely();});
        if(prefs!=null) {
            prefs.unregisterOnSharedPreferenceChangeListener(this);
            prefs.edit().putLong("service_ui",SystemClock.elapsedRealtimeNanos()).apply();
            ServiceRecovery.check(this);
        }
        if(receiverRegistered) unregisterReceiver(screenReceiver);
        super.onDestroy();
    }
}
