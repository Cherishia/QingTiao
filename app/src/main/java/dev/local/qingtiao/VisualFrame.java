package dev.local.qingtiao;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.os.SystemClock;
import java.util.Arrays;

/** Holds only geometry/results after the temporary pixel buffers have been released. */
final class VisualFrame {
    enum Focus { ALL, MINI_PROGRAM, BILI_PAUSE, BILI_NOTICE, BILI_PREVIEW, BILI_CONFIRM, WEB_ANCHOR, WEB_ANCHOR_FOOTER }
    static final class Data {
        int width,height,analysisWidth,analysisHeight;
        long timestamp,analysisMs;
        BiliVisual.Result result;
        String error;
        boolean reusedNegative,canvasSkip,canvasNativeAd,miniProgramSkip,miniProgramDisclosure,timedClose,picaScene,picaWaiting,requireCaption,circularSkip,volunteer,oopzSurface,oopzHeader,oopzBottom,oopzCarrier,wmPair,biliLaunch,renderedPanel,biliPauseNotice;
        long noticeSignature;
        boolean biliPauseChecked,usedRecentContext,jumpPromo,webAnchor,webAnchorFooter;
        WmSplashVisual.Hint wmHint;
        BiliPanel.Hint biliHint;
        BiliPauseNotice.Area biliNoticeArea;
        CanvasSkipVisual.LabelHint canvasLabel;
        OopzLeftSkipVisual.Hint oopzLeftHint;
        int kind;
    }
    static Data analyzeRenderedPanel(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives){
        return analyze(screenshot,false,"",false,null,false,false,null,false,false,false,false,
            negatives,null,null,false,false,true,Focus.ALL,null,null);
    }
    static Data analyzeBiliPause(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives,
                                 BiliPauseNotice.Area area,boolean noticeOnly){
        return analyze(screenshot,false,"tv.danmaku.bili",false,null,false,false,null,false,false,false,false,
            negatives,null,null,false,true,true,noticeOnly?Focus.BILI_NOTICE:Focus.BILI_PAUSE,area,null);
    }
    static Data analyzeBiliPreview(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives,
                                   BiliPauseNotice.Area area){
        return analyze(screenshot,false,"tv.danmaku.bili",false,null,false,false,null,false,false,false,false,
            negatives,null,null,false,false,false,Focus.BILI_PREVIEW,area,null);
    }
    static Data analyzeBiliConfirmation(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives,
                                        BiliPauseNotice.Area area){
        return analyze(screenshot,false,"tv.danmaku.bili",false,null,false,false,null,false,false,false,false,
            negatives,null,null,false,false,false,Focus.BILI_CONFIRM,area,null);
    }
    static Data analyzeMiniProgramPair(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives){
        return analyze(screenshot,true,MiniProgramSkipVisual.WECHAT,false,null,false,false,null,false,false,false,true,
            negatives,null,null,false,false,false,Focus.MINI_PROGRAM,null,null);
    }
    static Data analyzeWebAnchor(AccessibilityService.ScreenshotResult screenshot,NegativeFrameCache negatives,boolean footer){
        return analyze(screenshot,false,WebAnchorVisual.WIKI,false,null,false,false,null,false,false,false,false,
            negatives,null,null,false,false,false,footer?Focus.WEB_ANCHOR_FOOTER:Focus.WEB_ANCHOR,null,null);
    }
    static Data analyze(AccessibilityService.ScreenshotResult screenshot,boolean splash,String pkg,boolean jmCaption,WmSplashVisual.Hint wmHint,boolean volunteer,boolean oopzSurface,OopzLeftSkipVisual.Hint oopzLeftHint,boolean carrier,boolean canvasEligible,boolean canvasNativeAd,boolean miniProgramEligible,NegativeFrameCache negatives,String cacheScene,BiliPanel.Hint biliHint,boolean biliLaunchEligible,boolean biliPanelContext,boolean drawnPanelContext,Focus focus,BiliPauseNotice.Area area,CanvasSkipVisual.LabelHint canvasLabel) {
        Data d=new Data();d.timestamp=screenshot.getTimestamp();long started=SystemClock.uptimeMillis();
        d.biliNoticeArea=area;
        HardwareBuffer buffer=screenshot.getHardwareBuffer();Bitmap hardware=null,bitmap=null;int[] pixels=null;NegativeFrameCache.Sample sampled=null;
        try {
            hardware=Bitmap.wrapHardwareBuffer(buffer,screenshot.getColorSpace());
            if(hardware==null){d.error="无法读取图像缓冲";return d;}
            d.width=hardware.getWidth();d.height=hardware.getHeight();
            if(d.width<240||d.height<d.width*1.4||d.height>d.width*3.0||d.width*(long)d.height>16000000){d.error="画面尺寸或方向不适用";return d;}
            bitmap=hardware.copy(Bitmap.Config.ARGB_8888,false);
            if(bitmap==null){d.error="无法转为本地图形数据";return d;}
            hardware.recycle();hardware=null;
            buffer.close();buffer=null;
            int aw=Math.min(720,d.width),ah=Math.round(d.height*(aw/(float)d.width));
            if(aw!=d.width){
                Bitmap scaled=Bitmap.createScaledBitmap(bitmap,aw,ah,true);
                if(scaled!=bitmap){bitmap.recycle();bitmap=scaled;}
            }
            d.analysisWidth=aw;d.analysisHeight=ah;
            boolean noticeOnly=focus==Focus.BILI_NOTICE,confirming=focus==Focus.BILI_CONFIRM;
            BiliPauseNotice.SampleRegion region=confirming?BiliPauseNotice.confirmationRegion(aw,ah,area)
                :noticeOnly||focus==Focus.BILI_PREVIEW?BiliPauseNotice.previewRegion(aw,ah,area,noticeOnly):null;
            d.webAnchorFooter=focus==Focus.WEB_ANCHOR_FOOTER;
            d.webAnchor=focus==Focus.WEB_ANCHOR||d.webAnchorFooter;
            int top=region!=null?region.top:d.webAnchor?WebAnchorVisual.cropTop(ah):0;
            int columns=region!=null?region.width:aw;
            int rows=region!=null?region.height:focus==Focus.MINI_PROGRAM?MiniProgramSkipVisual.headerRows(ah):ah-top;
            pixels=new int[columns*rows];
            if(!d.webAnchor||d.webAnchorFooter)bitmap.getPixels(pixels,0,columns,0,top,columns,rows);
            if(d.webAnchor&&!d.webAnchorFooter){
                // Reuse the bottom-strip buffer for the header. No second full-frame copy.
                bitmap.getPixels(pixels,0,aw,0,0,aw,ah/5);
                d.result=WebAnchorVisual.overlay(pixels,aw,ah);
                if(d.result.found())return d;
                bitmap.getPixels(pixels,0,aw,0,top,aw,rows);
            }
            bitmap.recycle();bitmap=null;
            if(region!=null){
                d.result=confirming?BiliPauseNotice.analyzeConfirmation(pixels,aw,ah,area,region)
                    :BiliPauseNotice.analyzePreview(pixels,aw,ah,area,region,noticeOnly);
                d.biliPauseChecked=true;d.biliPauseNotice=d.result.found();
                return d;
            }
            if(focus==Focus.MINI_PROGRAM){
                d.result=miniProgram(pixels,aw,ah,d);
                return d;
            }
            if(d.webAnchor){
                d.result=d.webAnchorFooter?WebAnchorVisual.detect(pixels,aw,ah,true):WebAnchorVisual.detectEither(pixels,aw,ah);
                return d;
            }
            if(splash&&JumpPromo.OWNER.equals(pkg)){
                BiliVisual.Result promo=JumpPromo.detect(pixels,aw,ah);
                if(promo!=null){
                    d.result=promo;d.jumpPromo=true;d.canvasSkip=true;d.kind=SplashActions.SKIP;
                    return d;
                }
            }
            if(cacheScene!=null) {
                sampled=negatives.sample(cacheScene,pixels,aw,ah,d.timestamp,SystemClock.uptimeMillis());
                if(sampled!=null&&sampled.reason!=null) {
                    d.result=new BiliVisual.Result(0,0,0,"静止画面短时复用未定位结果；"+sampled.reason);d.reusedNegative=true;return d;
                }
            } else negatives.clear();
            String canvasReason="";
            if(miniProgramEligible) {
                BiliVisual.Result mini=miniProgram(pixels,aw,ah,d);
                if(d.miniProgramDisclosure){d.result=mini;return d;}
                canvasReason=mini.reason;
            }
            if(splash&&canvasEligible) {
                if(canvasLabel!=null){
                    BiliVisual.Result guided=CanvasSkipVisual.detectNearLabel(pixels,aw,ah,canvasLabel);
                    if(guided.found()){
                        d.result=guided;d.canvasLabel=canvasLabel;d.canvasSkip=true;d.canvasNativeAd=true;d.kind=SplashActions.SKIP;
                        return d;
                    }
                    canvasReason=canvasReason.isEmpty()?guided.reason:canvasReason+"；"+guided.reason;
                }
                BiliVisual.Result canvas=CanvasSkipVisual.detect(pixels,aw,ah,canvasNativeAd);
                if(canvas.found()){d.result=canvas;d.canvasSkip=true;d.canvasNativeAd=canvasNativeAd;d.kind=SplashActions.SKIP;return d;}
                canvasReason=canvasReason.isEmpty()?canvas.reason:canvasReason+"；"+canvas.reason;
            }
            if(splash&&oopzSurface) {
                d.oopzSurface=true;d.oopzLeftHint=oopzLeftHint;d.oopzCarrier=carrier;
                d.oopzBottom=oopzLeftHint!=null&&oopzLeftHint.footer;
                d.result=carrier?new BiliVisual.Result(0,0,0,"OOPZ广告承载窗口：需当前菜单、广告徽标和跳过字形"):oopzLeftHint==null?OopzSurfaceVisual.detect(pixels,aw,ah):OopzLeftSkipVisual.detect(pixels,aw,ah,oopzLeftHint);
                if(!d.result.found()&&oopzLeftHint==null) {
                    BiliVisual.Result header=carrier&&!MiniAdBadge.detect(pixels,aw,ah)?new BiliVisual.Result(0,0,0,"未确认广告徽标"):OopzHeaderSkipVisual.detect(pixels,aw,ah);
                    if(header.found()){d.result=header;d.oopzHeader=true;}
                    else {
                        BiliVisual.Result bottom=OopzHeaderSkipVisual.detectBottom(pixels,aw,ah);
                        if(bottom.found()){d.result=bottom;d.oopzBottom=true;}
                        else d.result=new BiliVisual.Result(0,0,0,d.result.reason+"；"+header.reason+"；"+bottom.reason);
                    }
                }
                if(d.result.found())d.kind=SplashActions.SKIP;
            } else if(splash&&(wmHint!=null||WmSplashVisual.applies(pkg))) {
                d.wmHint=wmHint;WmSplashVisual.Detection match=WmSplashVisual.analyze(pixels,aw,ah,wmHint);d.result=match.target;d.wmPair=match.requiresPair;
                if(d.result.found())d.kind=SplashActions.SKIP;
            } else if(splash&&DelayedAdWatch.jm(pkg)) {
                d.result=JmVisual.detect(pixels,aw,ah,jmCaption);d.timedClose=d.result.found();
                d.requireCaption=d.timedClose&&jmCaption;if(d.timedClose)d.kind=SplashActions.JM;
            } else if(splash&&volunteer&&VolunteerVisual.applies(pkg)) {
                d.volunteer=true;d.result=VolunteerVisual.detect(pixels,aw,ah);
                if(d.result.found()){d.circularSkip=true;d.kind=SplashActions.SKIP;}
            } else if(splash) {
                PicaVisual.Result pica=PicaVisual.detect(pixels,aw,ah,pkg);
                d.result=pica.target;d.kind=pica.kind;d.picaWaiting=pica.waiting;
                d.picaScene=pica.waiting||pica.kind==SplashActions.PICA_NOTICE||pica.kind==SplashActions.PICA_CLOSE;
                if(pica.kind==SplashActions.PICA_NOTICE)d.noticeSignature=PicaVisual.noticeSignature(pixels,aw,ah);
                if(!d.result.found()&&!d.picaWaiting) {
                    d.result=JmVisual.detect(pixels,aw,ah);d.timedClose=d.result.found();
                    if(d.timedClose)d.kind=SplashActions.JM;
                    else {d.result=SplashVisual.detect(pixels,aw,ah);if(d.result.found())d.kind=SplashActions.SKIP;}
                    if(!d.result.found()) {d.result=CircularSkipVisual.detect(pixels,aw,ah);if(d.result.found()){d.kind=SplashActions.SKIP;d.circularSkip=true;}}
                    if(!d.result.found()&&PicaVisual.trusted(pkg))d.result=pica.target;
                }
            } else {
                d.biliHint=biliHint;
                boolean bili="tv.danmaku.bili".equals(pkg);
                if(bili){
                    BiliVisual.Detection match=BiliVisual.detectScene(pixels,aw,ah,biliHint,biliPanelContext,drawnPanelContext,area,focus==Focus.BILI_PAUSE);
                    d.result=match.result;
                    d.biliPauseChecked=true;
                    d.biliPauseNotice=match.scene==BiliVisual.Scene.NOTICE;
                    d.renderedPanel=match.scene==BiliVisual.Scene.DRAWN_PANEL;
                } else if(drawnPanelContext){
                    d.result=RenderedAdPanel.detect(pixels,aw,ah);
                    d.renderedPanel=d.result.found();
                } else if(biliPanelContext)d.result=BiliVisual.detect(pixels,aw,ah,biliHint);
                else d.result=new BiliVisual.Result(0,0,0,"未读到当前B站底部面板上下文");
                if(!d.result.found()&&biliLaunchEligible) {
                    BiliVisual.Result launch=BiliLaunchVisual.detect(pixels,aw,ah);
                    if(launch.found()){d.result=launch;d.biliHint=null;d.biliLaunch=true;d.kind=SplashActions.SKIP;}
                    else if(bili||drawnPanelContext||biliPanelContext)d.result=d.result.withReason("B站预告及面板未匹配；"+d.result.reason+"；"+launch.reason);
                    else d.result=launch;
                }
            }
            if(!canvasReason.isEmpty()&&!d.result.found())d.result=new BiliVisual.Result(0,0,0,canvasReason+"；"+d.result.reason);
            return d;
        } catch(RuntimeException error){d.error=error.getClass().getSimpleName();return d;}
        catch(OutOfMemoryError error){d.error="画面处理内存不足";return d;}
        finally {
            if(!d.reusedNegative)negatives.remember(sampled,d.result==null?null:d.result.reason,d.error==null&&d.result!=null&&!d.result.found()&&!d.picaScene&&!d.picaWaiting&&!d.timedClose);
            d.analysisMs=SystemClock.uptimeMillis()-started;
            if(pixels!=null)Arrays.fill(pixels,0);
            if(bitmap!=null)bitmap.recycle();
            if(hardware!=null)hardware.recycle();
            if(buffer!=null)buffer.close();
        }
    }
    private static BiliVisual.Result miniProgram(int[] pixels,int w,int h,Data data){
        MiniProgramSkipVisual.Detection match=MiniProgramSkipVisual.analyze(pixels,w,h);
        data.miniProgramDisclosure=match.disclosure;
        if(match.target.found()){
            data.miniProgramSkip=data.canvasSkip=true;
            data.kind=SplashActions.SKIP;
        }
        return match.target;
    }
    private VisualFrame(){}
}
