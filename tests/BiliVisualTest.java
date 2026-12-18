package dev.local.qingtiao;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.File;
import java.util.Arrays;
import java.util.List;

public final class BiliVisualTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        int w=575,h=1280;
        BiliVisual.Result found=BiliVisual.detect(fixture(w,h,0,true,true,true,.94,.343),w,h);
        check(found.found()&&Math.abs(found.x-w*.94)<3&&Math.abs(found.y-h*.343)<3,"synthetic matching X with all visual context");
        for(int shape=1;shape<=5;shape++)check(!BiliVisual.detect(fixture(w,h,shape,true,true,true,.94,.343),w,h).found(),"non-X shape rejected: "+shape);
        check(BiliVisual.detect(fixture(w,h,0,false,true,true,.94,.343),w,h).found(),"X closes before bottom pink CTA is present");
        int[] noHandle=fixture(w,h,0,false,true,true,.94,.343);
        for(int y=(int)(h*.343-w*.13);y<h*.343-w*.03;y++)Arrays.fill(noHandle,y*w+(int)(w*.4),y*w+(int)(w*.6),0xff17181a);
        check(!BiliVisual.detect(noHandle,w,h).found(),"a right-edge X and menu outside the pictured bottom sheet structure is rejected");
        check(!BiliVisual.detect(fixture(w,h,0,true,false,true,.94,.343),w,h).found(),"X without neighboring three dots rejected");
        check(!BiliVisual.detect(fixture(w,h,0,true,true,false,.94,.343),w,h).found(),"X outside dark header rejected");
        check(!BiliVisual.detect(fixture(w,h,0,true,true,true,.80,.343),w,h).found(),"non-right-edge X rejected");
        check(!BiliVisual.detect(fixture(w,h,0,true,true,true,.94,.12),w,h).found(),"player/status area X rejected");
        check(BiliVisual.detect(fixture(w,h,0,true,true,true,.93,.46),w,h).found(),"live X can move instead of using screenshot fixed coordinates");
        check(!BiliVisual.detect(null,w,h).found()&&!BiliVisual.detect(new int[10],w,h).found(),"invalid pixel payload rejected");
        check(!BiliVisual.detect(new int[1280*575],1280,575).found(),"landscape screenshot rejected");
        int[] two=fixture(w,h,0,true,true,true,.94,.343);symbol(two,w,h,0,.94,.46,true);
        check(!BiliVisual.detect(two,w,h).found(),"two equally valid X patterns are ambiguous");
        check(BiliVisual.detect(fixture(720,1602,0,true,true,true,.94,.343),720,1602).found(),"analysis-size generated frame supported");
        check(!RenderedAdPanel.detect(fixture(w,h,0,true,true,true,.94,.343),w,h).found(),
            "drawn sheet geometry and a pink CTA alone cannot establish an ad");
        AdMatcher.Node root=new AdMatcher.Node(-1,0,0,w,h,"","");
        AdMatcher.Node renderer=new AdMatcher.Node(0,0,65,w,h,"","");
        renderer.className="android.webkit.WebView";
        List<AdMatcher.Node> blankTree=Arrays.asList(root,renderer);
        check(!BiliPanel.canProbe(blankTree,w,h)&&BiliPanel.drawnContext(blankTree,w,h),"unlabelled renderer takes only the drawn discovery path");
        check(BiliPanel.drawnTargetProblem(blankTree,w,h,540,439,-1,-1).isEmpty()&&!BiliPanel.drawnTargetProblem(blankTree,w,h,500,439,-1,-1).isEmpty(),
            "final drawn target must stay within the right edge of the title bar");
        check(!BiliPanel.drawnContext(Arrays.asList(root),w,h),"blank tree without a renderer cannot start a probe");
        renderer.desc="评论";
        check(!BiliPanel.drawnTargetProblem(blankTree,w,h,540,439,-1,-1).isEmpty(),"ordinary accessible sheet cannot use the drawn fallback");
        renderer.desc="";
        renderer.editable=true;
        check(!BiliPanel.drawnTargetProblem(blankTree,w,h,540,439,-1,-1).isEmpty(),"editable renderer cannot authorize a drawn target");
        renderer.editable=false;renderer.scrollable=true;
        java.util.ArrayList<AdMatcher.Node> mixedTree=new java.util.ArrayList<>(blankTree);
        for(int i=1;i<88;i++)mixedTree.add(new AdMatcher.Node(0,20,620,160,680,i<25?"视频简介":"",""));
        check(!BiliPanel.pixelLabelContext(mixedTree,w,h)&&RenderedAdPanel.visibleControls(mixedTree,w,h)==88,
            "mixed labels and scrollable renderer from the reported scan can justify local frames without a native ad label");
        check(RenderedAdPanel.targetProblem(mixedTree,w,h,540,439,-1,-1,true).isEmpty()&&BiliPanel.drawnTargetProblem(mixedTree,w,h,540,439,-1,-1).isEmpty(),
            "both generic and Bili window guards can confirm the same drawn target after pixel proof");
        mixedTree.add(new AdMatcher.Node(0,20,421,160,450,"全部评论",""));
        check(!RenderedAdPanel.targetProblem(mixedTree,w,h,540,439,-1,-1,true).isEmpty(),"a normal panel title at the candidate header prevents a touch");
        mixedTree.remove(mixedTree.size()-1);renderer.visible=false;
        check(RenderedAdPanel.visibleControls(mixedTree,w,h)==0,"no visible renderer means no generic discovery");
        renderer.visible=true;
        List<AdMatcher.Node> unlabelled=new java.util.ArrayList<>();
        AdMatcher.Node viewport=new AdMatcher.Node(-1,0,0,w,h,"","");
        viewport.className="android.widget.FrameLayout";
        unlabelled.add(viewport);
        for(int i=0;i<37;i++)unlabelled.add(new AdMatcher.Node(0,20,620,160,680,"",""));
        for(int i=0;i<4;i++){
            AdMatcher.Node hidden=new AdMatcher.Node(0,20,620,160,680,"","");hidden.visible=false;unlabelled.add(hidden);
        }
        check(RenderedAdPanel.visibleControls(unlabelled,w,h)==0,"renderer-free discovery requires an explicitly verified window");
        check(RenderedAdPanel.visibleControls(unlabelled,w,h,true)==37,"reported 42-node window can use a bounded discovery opportunity after startup");
        check(BiliPanel.drawnTargetProblem(unlabelled,w,h,540,439,49,890).isEmpty(),"current blank viewport can verify window context after the full two-frame pixel match");
        unlabelled.get(1).editable=true;
        check(RenderedAdPanel.visibleControls(unlabelled,w,h,true)==0,"blank input context is ineligible");
        unlabelled.get(1).editable=false;
        viewport.desc="评论";
        check(RenderedAdPanel.visibleControls(unlabelled,w,h,true)==0
            &&!BiliPanel.drawnTargetProblem(unlabelled,w,h,540,439,49,890).isEmpty(),"ordinary labelled content cancels the no-renderer fallback");
        viewport.desc="";viewport.bottom=h/4;
        check(RenderedAdPanel.visibleControls(unlabelled,w,h,true)==0,"small overlay is not a usable viewport");
        VisualReview review=new VisualReview();
        VisualFollowup followup=new VisualFollowup();
        check(!followup.pending()&&!followup.active(1000),"no review before system completes a touch");
        followup.begin("tv.danmaku.bili",2,1000);
        check(followup.current("tv.danmaku.bili",2,1000),"same-window result observation starts on completion");
        check(!followup.current("other",2,1100)&&!followup.current("tv.danmaku.bili",3,1100),"no result observation on changed owner or window");
        check(followup.active(3999)&&!followup.active(4000),"follow-up work has an absolute three second limit");
        check(!followup.active(999),"backwards timestamps cannot extend observation");
        followup.clear();
        check(!followup.pending()&&!followup.current("tv.danmaku.bili",2,1100),"failed or completed observation stops work until a new touch");
        check(review.requestDelay(0)==0,"initial frame can be requested");review.requested(0);
        check(review.requestDelay(100)==350,"capture rate remains bounded during early recognition");
        check(review.requestDelay(450)==0,"fresh frames can be read without old 1200ms polling delay");
        check(review.observe(true)==VisualReview.Action.READY,"first complete fresh panel match permits immediate action");
        review.markAttempt();check(review.observe(true)==VisualReview.Action.ALREADY_ATTEMPTED,"persistent X is never tapped repeatedly");
        check(review.observe(false)==VisualReview.Action.NO_TARGET,"missing visual scene clears attempt state");
        check(review.observe(true)==VisualReview.Action.READY,"new panel can be closed immediately after previous panel disappears");
        review.markAttempt();review.clearScene();check(review.observe(true)==VisualReview.Action.READY,"context cancel releases prior scene");
        review=new VisualReview();for(int i=0;i<60;i++)review.requested(i*450L);
        check(review.requestDelay(28000)>=32000,"per-minute screenshot budget enforced");
        review.clearScene();check(review.requestDelay(28000)>=32000,"scene changes do not bypass screenshot budget");
        check(review.requestDelay(28000,true)>=32000,"pair priority cannot bypass per-minute budget");
        check(review.requestDelay(61000)==0,"screenshot rate budget expires");
        check(VisualReview.currentFrame(180,1200,2670,1200,2670),"current display-sized frame is usable");
        check(!VisualReview.currentFrame(601,1200,2670,1200,2670),"single-frame action rejects stale image");
        check(!VisualReview.currentFrame(-1,1200,2670,1200,2670),"future timestamp is rejected");
        check(!VisualReview.currentFrame(80,720,1602,1200,2670),"source display size change is rejected before coordinates are used");
        VisualReview pair=new VisualReview();pair.requested(1000);
        check(pair.requestDelay(1250,true)==100,"already-matched target can request second frame at 350ms");
        check(pair.requestDelay(1250,false)==200,"ordinary captures keep 450ms floor");
        check(pair.requestDelay(1349,true)==1&&pair.requestDelay(1350,true)==0,"pair capture never goes under 350ms");
        check(pair.requestDelay(1350)==100,"ordinary request is not promoted accidentally");
        VisualReview.BiliContext checkedPanel=new VisualReview.BiliContext(49730,4,21,1128,915,67,1785);
        check(checkedPanel.current(49775,49830,4,21,1127,915,67,1785),
            "an early tree check can cover the following fresh frame from the same panel");
        check(!checkedPanel.current(49720,49830,4,21,1128,915,67,1785),"the cached check cannot validate an older frame");
        check(!checkedPanel.current(49775,49830,5,21,1128,915,67,1785)
            &&!checkedPanel.current(49775,49830,4,22,1128,915,67,1785),"a window or layout update invalidates the tree check");
        check(!checkedPanel.current(49775,49830,4,21,1124,915,67,1785)
            &&!checkedPanel.current(49775,49830,4,21,1128,915,67,1790),"either moved panel anchor requires a full check");
        check(!checkedPanel.current(50270,50331,4,21,1128,915,67,1785),"a valid frame cannot extend the tree freshness window");
        annotatedCountdownRegression();
        serifCountdownRegression();
        themeFontRegression();
        System.out.println("PASS: "+checks+" visual checks");
        for(String path:args) {
            if(path.startsWith("tallNotice:")){
                replayTallNotice(path.substring("tallNotice:".length()));
                continue;
            }
            if(path.startsWith("drawnDownload:")){
                replayDrawn(path.substring("drawnDownload:".length()),850,865,false);
                continue;
            }
            if(path.startsWith("drawnMeituan:")){
                replayDrawn(path.substring("drawnMeituan:".length()),880,894,false);
                continue;
            }
            if(path.startsWith("jumpPromo:")){
                replayJumpPromo(path.substring("jumpPromo:".length()));
                continue;
            }
            if(path.startsWith("pauseNotice:")||path.startsWith("mixedNotice:")){
                replayPauseNotice(path.substring(path.indexOf(':')+1),path.startsWith("mixedNotice:"));
                continue;
            }
            if(path.startsWith("pausePairNotice:")){
                replayPausePairNotice(new File(path.substring("pausePairNotice:".length())));
                continue;
            }
            if(path.startsWith("recordedNotice:")){
                replayRecordedNotice(new File(path.substring("recordedNotice:".length())));
                continue;
            }
            if(path.startsWith("drawnVideo:")){
                replayDrawn(path.substring("drawnVideo:".length()),844,859,false);
                continue;
            }
            if(path.startsWith("drawnResume:")){
                replayDrawn(path.substring("drawnResume:".length()),880,897,true);
                continue;
            }
            if(path.startsWith("drawnGame:")){
                replayDrawn(path.substring("drawnGame:".length()),851,865,false);
                continue;
            }
            if(path.startsWith("drawn:")||path.startsWith("drawnDark:")) {
                boolean dark=path.startsWith("drawnDark:");
                replayDrawn(path.substring(path.indexOf(':')+1),dark?872:880,dark?888:897,false);
                continue;
            }
            boolean expected=!path.startsWith("!");if(!expected)path=path.substring(1);
            BufferedImage image=ImageIO.read(new File(path));int iw=image.getWidth(),ih=image.getHeight();
            int[] p=image.getRGB(0,0,iw,ih,null,0,iw);long begin=System.nanoTime();
            BiliVisual.Result result=BiliVisual.detect(p,iw,ih);
            System.out.println(new File(path).getName()+": "+result.found()+" @ "+result.x+","+result.y+" size="+result.size+" "+result.reason+" "+((System.nanoTime()-begin)/1000000)+"ms");
            if(result.found()!=expected)throw new AssertionError("Unexpected screenshot result: "+path);
            if(expected) {
                int[] early=p.clone();Arrays.fill(early,(int)(ih*.85)*iw,early.length,0xff17181a);
                BiliVisual.Result withoutFooter=BiliVisual.detect(early,iw,ih);
                if(!withoutFooter.found()||withoutFooter.x!=result.x||withoutFooter.y!=result.y)throw new AssertionError("Footer-free scene must keep the same live X: "+path);
                System.out.println("  without footer: "+withoutFooter.found()+" @ "+withoutFooter.x+","+withoutFooter.y);
            }
            if(expected)for(int scaledWidth:new int[]{720,1200}) {
                int scaledHeight=Math.round(ih*(scaledWidth/(float)iw));
                BufferedImage scaled=new BufferedImage(scaledWidth,scaledHeight,BufferedImage.TYPE_INT_RGB);
                Graphics2D g=scaled.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(image,0,0,scaledWidth,scaledHeight,null);g.dispose();
                BiliVisual.Result transformed=BiliVisual.detect(scaled.getRGB(0,0,scaledWidth,scaledHeight,null,0,scaledWidth),scaledWidth,scaledHeight);
                if(!transformed.found()||Math.abs(transformed.x/(double)scaledWidth-result.x/(double)iw)>.01
                    ||Math.abs(transformed.y/(double)scaledHeight-result.y/(double)ih)>.01)throw new AssertionError("Scaled fixture mismatch: "+scaledWidth);
                System.out.println("  scale "+scaledWidth+"x"+scaledHeight+": "+transformed.x+","+transformed.y);
            }
        }
    }
    private static void replayPauseNotice(String path,boolean mixedWords)throws Exception{
        BufferedImage source=ImageIO.read(new File(path));
        for(int w:new int[]{575,720,1200}){
            int h=Math.round(w*2670/1200f);
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics=image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source,0,0,w,h,null);
            graphics.dispose();
            int[] pixels=image.getRGB(0,0,w,h,null,0,w);
            BiliVisual.Result found=BiliPauseNotice.detect(pixels,w,h);
            check(found!=null&&found.requiresPair&&found.x>=w*.31&&found.x<=w*.37&&found.y>=h*.25&&found.y<=h*.28,
                "real pre-ad countdown locates its cancel label");
            BiliVisual.Result preview=previewNotice(pixels,w,h,null);
            check(preview.requiresPair&&preview.x==found.x&&preview.y==found.y,
                "the cropped fallback chooses the same cancel button without a pause event");
            check(BiliVisual.detectScene(pixels,w,h,null,false,false).scene==BiliVisual.Scene.NOTICE,
                "the service's ordinary capture detects the countdown without a native panel or startup hint");
            BiliPauseNotice.Area offsetSurface=BiliPauseNotice.nearPlayerBottom(w,h,0,w,Math.round(h*.43f));
            check(BiliPauseNotice.detect(pixels,w,h,offsetSurface)!=null
                &&BiliPauseNotice.targetPosition(w,h,found.x,found.y,offsetSurface),
                "wrong native viewport cannot crop out the proven standard countdown");
            check(BiliPauseNotice.detect(Arrays.copyOf(pixels,w*h/2),w,h)==null,
                "a truncated capture cannot be used as the input to the shared scene detector");
            check(!RenderedAdPanel.detect(pixels,w,h).found(),"video notice is not a bottom sheet");
            replayMovedNotice(pixels,w,h,found);
            replayBrightNotice(pixels,w,h,found);
            replayCaptionSpacing(pixels,w,h,found);
            if(w==720){
                replayAdaptiveNotice(image,found);
                if(path.contains("3195"))replayShiftedShow(image);
                replayIndependentCaption(image,found);
                if(mixedWords)replayIndependentWords(image,found);
            }
            for(int[] region:new int[][]{{91,125},{127,163},{177,197},{197,216}}){
                int[] missing=pixels.clone();
                for(int y=330*h/1280;y<=350*h/1280;y++)
                    Arrays.fill(missing,y*w+region[0]*w/575,y*w+region[1]*w/575,0xff1b1717);
                check(BiliPauseNotice.detect(missing,w,h)==null&&!previewNotice(missing,w,h,null).found(),
                    "each notice word and each cancel glyph is required in both paths");
            }
        }
        System.out.println("PASS: "+checks+" visual checks including notice replay");
    }
    private static void annotatedCountdownRegression()throws Exception {
        BufferedImage strip=ImageIO.read(new File("tests/fixtures/bili-annotated-countdown.png"));
        int w=720,h=1602;
        BiliPauseNotice.Area player=BiliPauseNotice.nearPlayerBottom(w,h,0,w,486);
        for(int background:new int[]{22,130}){
            BufferedImage frame=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=frame.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(strip,55,400,222,436,0,0,158,34,null);
            g.drawImage(strip,234,400,287,436,158,0,208,34,null);
            g.dispose();
            for(int y=400;y<436;y++)for(int x=55;x<287;x++){
                int c=frame.getRGB(x,y);
                int gray=background+(((c>>16&255)*77+(c>>8&255)*150+(c&255)*29)>>8)*45/100;
                frame.setRGB(x,y,0xff000000|gray*65793);
            }
            BiliVisual.Result found=BiliPauseNotice.analyze(frame.getRGB(0,0,w,h,null,0,w),w,h,player,true);
            check(found.found()&&Math.abs(found.x-256)<=4&&Math.abs(found.y-420)<=4,
                "reduced-contrast scaled caption with extra spacing locates the actual button");
            check(focusedNotice(frame,found,null).found()&&!focusedNotice(frame,found,new int[]{234,400,287,436}).found(),
                "fresh crop requires the separated button in addition to the countdown");
        }
        for(int top:new int[]{400,1086}){
            BufferedImage frame=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=frame.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(strip,23,top,260,43,null);
            g.dispose();
            int[] pixels=frame.getRGB(0,0,w,h,null,0,w);
            BiliVisual.Detection first=BiliVisual.detectScene(pixels,w,h,null,false,true,player,true);
            check(first.scene==BiliVisual.Scene.NOTICE&&first.result.requiresPair
                &&Math.abs(first.result.x-248)<=4&&Math.abs(first.result.y-top-24)<=4,
                "annotated countdown on subtitles must resolve to Cancel at either player height");
            BiliVisual.Result second=focusedNotice(frame,first.result,null);
            check(second.found()&&second.requiresPair&&Math.abs(second.x-first.result.x)<=4
                &&Math.abs(second.y-first.result.y)<=4,"the focused crop independently locates the same button");
            for(int[] word:new int[][]{{53,97},{117,161},{161,205},{226,272}}){
                int[] missing=pixels.clone();
                for(int y=top;y<top+43;y++)Arrays.fill(missing,y*w+word[0],y*w+word[1],0xff181818);
                check(!BiliPauseNotice.analyze(missing,w,h,player,true).found()
                    &&!focusedNotice(frame,first.result,new int[]{word[0],top,word[1],top+43}).found(),
                    "both discovery and confirmation require each word of the annotated countdown");
            }
        }
    }

    // 21 px downsampled from 1200/720 scale and 16 px at native resolution. Fonts stay out of the APK.
    private static void themeFontRegression()throws Exception {
        int w=720,h=1602;
        int[] pixels=new int[w*h];
        for(String font:new String[]{"lxgw","mengshen"})for(String variant:new String[]{"positive","small","similar"}){
            boolean positive=!variant.equals("similar"),small=variant.equals("small");
            // Similar text: 取法 instead of 取消, 跳远 instead of 跳过, 广场 instead of 广告.
            String file="tests/fixtures/theme-"+font+"-"+variant+".png";
            BufferedImage words=ImageIO.read(new File(file));
            Arrays.fill(pixels,0xff181818);
            for(int[] strip:new int[][]{{0,55,360,24,393},{55,110,140,573,71},{110,155,100,0,1070}}){
                for(int y=strip[0];y<strip[1];y++)for(int x=0;x<strip[2];x++){
                    int light=words.getRaster().getSample(x,y,0);
                    pixels[(strip[4]+y-strip[0])*w+strip[3]+x]=0xff000000|light*0x010101;
                }
            }
            Arrays.fill(pixels,1115*w,pixels.length,0xff333333);
            BiliVisual.Result cancel=BiliPauseNotice.analyze(pixels,w,h,null,true);
            BiliVisual.Result skip=PlainSkipVisual.detect(pixels,w,h);
            check(cancel.found()==positive&&(!positive||cancel.requiresPair&&Math.abs(cancel.x-(small?204:246))<5
                &&Math.abs(cancel.y-425)<8),file+" countdown");
            check(skip.found()==positive&&(!positive||Math.abs(skip.x-(small?639:644))<5),file+" standalone skip");
            check((PanelAdLabel.find(pixels,w,h,550)!=null)==positive,file+" card disclosure");
            if(positive){
                BufferedImage frame=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                frame.setRGB(0,0,w,h,pixels,0,w);
                BiliVisual.Result second=focusedNotice(frame,cancel,null);
                check(second.found()&&Math.abs(second.x-cancel.x)<=3&&Math.abs(second.y-cancel.y)<=3,
                    file+" fresh crop confirms the same button");
                check(!focusedNotice(frame,cancel,new int[]{cancel.x-24,393,cancel.x+24,448}).found(),file+" button removed");
            }
        }
    }

    private static void serifCountdownRegression()throws Exception {
        BufferedImage strip=ImageIO.read(new File("tests/fixtures/bili-serif-countdown.png"));
        int w=720,h=1602,left=22;
        BiliPauseNotice.Area shortPlayer=BiliPauseNotice.nearPlayerBottom(w,h,0,w,486);
        // The tree may still describe the short player after switching video formats.
        for(int[] layout:new int[][]{{395,268,58},{720,236,62},{1086,290,52}}){
            int top=layout[0],width=layout[1],height=layout[2];
            BufferedImage frame=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=frame.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(strip,left,top,width,height,null);
            g.dispose();
            int[] pixels=frame.getRGB(0,0,w,h,null,0,w);
            BiliVisual.Result first=BiliPauseNotice.analyze(pixels,w,h,shortPlayer,true);
            int buttonX=left+181*width/strip.getWidth(),buttonY=top+23*height/strip.getHeight();
            check(first.found()&&first.requiresPair&&Math.abs(first.x-buttonX)<=4&&Math.abs(first.y-buttonY)<=4,
                "serif countdown locates Cancel at the current video height");
            BiliVisual.Result second=focusedNotice(frame,first,null);
            check(second.found()&&second.requiresPair&&Math.abs(second.x-first.x)<=4&&Math.abs(second.y-first.y)<=4,
                "focused confirmation reads the entire serif countdown");
            for(int[] word:new int[][]{{26,60},{78,112},{112,146},{164,199}}){
                int x=left+word[0]*width/strip.getWidth(),end=left+word[1]*width/strip.getWidth()+1;
                int[] missing=pixels.clone();
                for(int y=top;y<top+height;y++)Arrays.fill(missing,y*w+x,y*w+end,0xff202020);
                check(!BiliPauseNotice.analyze(missing,w,h,shortPlayer,true).found()
                    &&!focusedNotice(frame,first,new int[]{x,top,end,top+height}).found(),
                    "missing countdown text or missing Cancel must block the click");
            }
        }
    }

    private static void replayPausePairNotice(File file)throws Exception {
        int w=720,h=1602,window=975;
        BufferedImage image=scaleNotice(file,w,h);
        int[] pixels=image.getRGB(0,0,w,h,null,0,w);
        BiliVisual.Detection initial=BiliVisual.detectScene(pixels,w,h,null,false,true,null,true);
        BiliVisual.Result first=initial.result;
        check(initial.scene==BiliVisual.Scene.NOTICE&&first.requiresPair&&first.x>=241&&first.x<=251&&first.y>=421&&first.y<=431,
            "the one-second screenshot finds the real Cancel on a crowded player background: "+first.reason);
        BiliVisual.Result second=focusedNotice(image,first,null);
        check(second.found()&&second.requiresPair&&Math.abs(first.x-second.x)<=4&&Math.abs(first.y-second.y)<=4,
            "the focused frame finds the same one-second Cancel: "+second.reason);
        CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
        check(!proof.confirm("tv.danmaku.bili",window,0,w,h,first,1000,1300)
            &&proof.confirm("tv.danmaku.bili",window,0,w,h,second,1400,1440),
            "only independently recognized frames can confirm the button in the one-second screenshot");
        check(!focusedNotice(image,first,new int[]{159,403,212,445}).found(),
            "the existing Cancel glyph cannot confirm a future frame without the ad caption");
        System.out.println("PASS: "+checks+" visual checks including the one-second screenshot and focused confirmation");
    }
    private static void replayRecordedNotice(File directory)throws Exception {
        int w=720,h=1602,window=282;
        String pkg="tv.danmaku.bili";
        BiliPauseNotice.Area player=BiliPauseNotice.nearPlayerBottom(w,h,0,w,486);
        BiliPauseNotice.SampleRegion region=BiliPauseNotice.previewRegion(w,h,player,true);
        BiliVisual.Result[] results=new BiliVisual.Result[10];
        BiliVisual.Result[] confirmations=new BiliVisual.Result[results.length];
        for(int index=0;index<12;index++){
            File frame=new File(directory,String.format(java.util.Locale.ROOT,"raw-%02d.png",index+1));
            BufferedImage scaled=scaleNotice(frame,w,h);
            int[] crop=scaled.getRGB(0,region.top,region.width,region.height,null,0,region.width);
            BiliVisual.Result found=BiliPauseNotice.analyzePreview(crop,w,h,player,region,true);
            if(index>=results.length){
                check(!found.found(),"the same player background after the countdown supplies no cancel target");
                check(!focusedNotice(scaled,results[results.length-1],null).found(),
                    "the focused frame cannot confirm a Cancel that has already disappeared");
                continue;
            }
            check(found.found()&&found.requiresPair&&found.x>=240&&found.x<=254&&found.y>=422&&found.y<=432,
                "recorded countdown frame "+frame.getName()+" identifies the real Cancel: "+found.reason);
            results[index]=found;
            if(index>=2){
                confirmations[index]=focusedNotice(scaled,results[index-2],null);
                check(confirmations[index].found()&&confirmations[index].requiresPair,
                    "recorded countdown frame "+frame.getName()+" independently confirms Cancel near the first frame: "+confirmations[index].reason);
            }
            if(index==5){
                int[][] words={{49,96},{110,158},{159,204},{222,271}};
                for(int[] word:words){
                    int[] erased=crop.clone();
                    for(int y=405-region.top;y<449-region.top;y++)
                        Arrays.fill(erased,y*region.width+word[0],y*region.width+word[1],0xff242424);
                    check(!BiliPauseNotice.analyzePreview(erased,w,h,player,region,true).found(),
                        "the recorded one-second countdown needs each word and the real cancel button");
                    check(!focusedNotice(scaled,results[index-2],new int[]{word[0],405,word[1],449}).found(),
                        "the focused frame also needs each word and the real cancel button");
                }
            }
        }
        for(int second=2;second<results.length;second++){
            long firstStamp=1000+250L*(second-2),secondStamp=firstStamp+500;
            CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
            check(!proof.confirm(pkg,window,0,w,h,results[second-2],firstStamp,firstStamp+80),
                "a single recording frame alone cannot authorize the touch");
            check(proof.confirm(pkg,window,0,w,h,confirmations[second],secondStamp,secondStamp+80),
                "fresh focused samples 500 ms apart can confirm Cancel, including as the digit changes");
        }
        CanvasSkipVisual.Proof replaced=new CanvasSkipVisual.Proof();
        replaced.confirm(pkg,window,0,w,h,results[2],1500,1580);
        check(!replaced.confirm(pkg,window+1,0,w,h,results[4],2000,2080),
            "the recording target cannot be confirmed by a replacement window");
        System.out.println("PASS: "+checks+" visual checks including the recorded pause countdown");
    }
    private static BufferedImage scaleNotice(File file,int w,int h)throws Exception {
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(ImageIO.read(file),0,0,w,h,null);
        graphics.dispose();
        return image;
    }
    private static BiliVisual.Result focusedNotice(BufferedImage image,BiliVisual.Result first,int[] erased) {
        int w=image.getWidth(),h=image.getHeight();
        BiliPauseNotice.Area area=BiliPauseNotice.confirmationArea(w,h,first);
        BiliPauseNotice.SampleRegion region=BiliPauseNotice.confirmationRegion(w,h,area);
        check(region.height<h*.13,"focused confirmation samples only the band around the first Cancel");
        int[] crop=image.getRGB(0,region.top,region.width,region.height,null,0,region.width);
        if(erased!=null){
            for(int y=Math.max(region.top,erased[1]);y<Math.min(region.top+region.height,erased[3]);y++){
                int start=(y-region.top)*region.width;
                Arrays.fill(crop,start+erased[0],start+Math.min(region.width,erased[2]),0xff242424);
            }
        }
        return BiliPauseNotice.analyzeConfirmation(crop,w,h,area,region);
    }
    private static void replayIndependentWords(BufferedImage source,BiliVisual.Result original){
        int w=source.getWidth(),h=source.getHeight();
        int top=328*h/1280,bottom=351*h/1280;
        BufferedImage modified=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics=modified.createGraphics();
        graphics.drawImage(source,0,0,null);
        graphics.setColor(new java.awt.Color(24,24,24));
        graphics.fillRect(85*w/575,top-8,81*w/575,bottom-top+16);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source,89*w/575,top,120*w/575,bottom,89*w/575,top,126*w/575,bottom,null);
        graphics.drawImage(source,126*w/575,top,164*w/575,bottom,126*w/575,top,164*w/575,bottom,null);
        graphics.dispose();
        int[] pixels=modified.getRGB(0,0,w,h,null,0,w);
        BiliVisual.Result result=BiliPauseNotice.analyze(pixels,w,h,null,true);
        check(result.found()&&result.requiresPair&&Math.abs(result.x-original.x)<=w*.012&&Math.abs(result.y-original.y)<=h*.007,
            "separately spaced and proportioned words must still point to the original cancel button: "+result.reason);
        BiliPauseNotice.SampleRegion region=BiliPauseNotice.previewRegion(w,h,null,true);
        int[] crop=new int[region.width*region.height];
        for(int y=0;y<region.height;y++)System.arraycopy(pixels,(region.top+y)*w,crop,y*region.width,region.width);
        BiliVisual.Result cropped=BiliPauseNotice.analyzePreview(crop,w,h,null,region,true);
        check(cropped.x==result.x&&cropped.y==result.y&&cropped.requiresPair,"packed player region uses the same upper matching and coordinates");
        for(int[] word:new int[][]{{41,75},{89,120},{126,164}}){
            int[] erased=pixels.clone();
            for(int y=top;y<bottom;y++)Arrays.fill(erased,y*w+word[0]*w/575,y*w+word[1]*w/575,0xff181818);
            check(!BiliPauseNotice.analyze(erased,w,h,null,true).found(),"three independently aligned caption pairs remain mandatory");
        }
    }
    private static void replayIndependentCaption(BufferedImage image,BiliVisual.Result original){
        int w=image.getWidth(),h=image.getHeight();
        int left=33*w/575,right=167*w/575,top=328*h/1280,bottom=351*h/1280;
        int newLeft=left+9,newTop=top+3;
        float scale=.84f;
        int newWidth=Math.round((right-left)*scale),newHeight=Math.round((bottom-top)*scale);
        BufferedImage revised=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics=revised.createGraphics();
        graphics.drawImage(image,0,0,null);
        graphics.setColor(new java.awt.Color(24,24,24));
        graphics.fillRect(left,top,right-left,bottom-top);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image,newLeft,newTop,newLeft+newWidth,newTop+newHeight,left,top,right,bottom,null);
        graphics.dispose();
        int[] pixels=revised.getRGB(0,0,w,h,null,0,w);
        for(int y=newTop;y<newTop+newHeight;y++)for(int x=newLeft;x<newLeft+newWidth;x++){
            int index=y*w+x,rgb=pixels[index];
            int gray=((rgb>>16&255)*77+(rgb>>8&255)*150+(rgb&255)*29)>>8;
            int dim=gray*64/100;
            pixels[index]=0xff000000|dim<<16|dim<<8|dim;
        }
        check(!BiliPauseNotice.analyze(pixels,w,h,null).found(),"independently smaller caption exercises the pause-specific path");
        BiliVisual.Result hit=BiliPauseNotice.analyze(pixels,w,h,null,true);
        check(hit.found()&&hit.requiresPair&&Math.abs(hit.x-original.x)<w*.012&&Math.abs(hit.y-original.y)<h*.007,
            "pause-specific path verifies separately sized caption at the real cancel button: "+hit.reason);
        for(int[] removed:new int[][]{{46,76},{94,125},{127,165}}){
            int[] without=pixels.clone();
            int from=newLeft+Math.round((removed[0]*w/575-left)*scale),to=newLeft+Math.round((removed[1]*w/575-left)*scale);
            for(int y=newTop;y<newTop+newHeight;y++)Arrays.fill(without,y*w+from,y*w+to,0xff181818);
            check(!BiliPauseNotice.analyze(without,w,h,null,true).found(),"independent text proof rejects a missing caption pair: "+removed[0]);
        }
    }
    private static void replayBrightNotice(int[] pixels,int w,int h,BiliVisual.Result original){
        int[] bright=pixels.clone();
        for(int y=(int)(h*.244);y<h*.284;y++)for(int x=(int)(w*.026);x<w*.41;x++){
            int i=y*w+x,c=bright[i];
            int r=110+(c>>16&255)/2,g=110+(c>>8&255)/2,b=110+(c&255)/2;
            bright[i]=0xff000000|r<<16|g<<8|b;
        }
        BiliVisual.Result found=BiliPauseNotice.analyze(bright,w,h,null);
        check(found.found()&&Math.abs(found.x-original.x)<=w*.012&&found.reason.contains("秒后"),
            "bright video background must preserve explicit countdown and cancel proof: "+found.reason);
        fillRegion(bright,w,h,.066,.255,.138,.276,0xff858585);
        check(!BiliPauseNotice.analyze(bright,w,h,null).found(),"a bright cancel and advertisement phrase without seconds wording cannot act");
    }
    private static void replayCaptionSpacing(int[] pixels,int w,int h,BiliVisual.Result original){
        int[] shifted=pixels.clone();
        int left=Math.round(w*.058f),right=Math.round(w*.283f);
        int top=Math.round(h*.257f),bottom=Math.round(h*.275f);
        int dx=Math.round(w*.012f),dy=Math.max(1,Math.round(w*.003f));
        for(int y=top;y<bottom+dy;y++)Arrays.fill(shifted,y*w+left-dx,y*w+right,0xff171717);
        for(int y=top;y<bottom;y++)
            System.arraycopy(pixels,y*w+left,shifted,(y+dy)*w+left-dx,right-left);
        BiliVisual.Result found=BiliPauseNotice.analyze(shifted,w,h,null);
        check(found.found()&&found.requiresPair&&Math.abs(found.x-original.x)<=w*.012&&Math.abs(found.y-original.y)<=h*.009,
            "a modest change to caption spacing and baseline must still find the same cancel button: "+found.reason);
        fillRegion(shifted,w,h,.064,.257,.133,.280,0xff171717);
        check(!BiliPauseNotice.analyze(shifted,w,h,null).found(),"relaxed spacing still requires seconds wording");
    }
    private static void replayShiftedShow(BufferedImage image){
        int w=720,h=1602;
        int[] original=image.getRGB(0,0,w,h,null,0,w);
        for(int dy:new int[]{3,4}){
            int[] pixels=original.clone();
            for(int y=405;y<446;y++)Arrays.fill(pixels,y*w+116,y*w+139,0xff252525);
            for(int y=408;y<442;y++)System.arraycopy(original,y*w+117,pixels,(y+dy)*w+117,21);
            BiliPauseNotice.Area area=BiliPauseNotice.nearPlayerBottom(w,h,0,w,486);
            BiliVisual.Result first=BiliPauseNotice.analyze(pixels,w,h,area,true);
            check(first.found()&&first.requiresPair&&Math.abs(first.x-246)<5&&Math.abs(first.y-425)<5,
                "independently shifted 展 still needs the full countdown and Cancel");
            BufferedImage shifted=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            shifted.setRGB(0,0,w,h,pixels,0,w);
            BiliVisual.Result second=focusedNotice(shifted,first,null);
            CanvasSkipVisual.Proof pair=new CanvasSkipVisual.Proof();
            check(!pair.confirm("tv.danmaku.bili",2058,0,w,h,first,1000,1080)
                &&pair.confirm("tv.danmaku.bili",2058,0,w,h,second,1400,1450),
                "focused follow-up agrees with the shifted label");
            for(int[] part:new int[][]{{48,94},{116,138},{139,159},{160,204},{221,271}}){
                int[] removed=pixels.clone();
                for(int y=405;y<446;y++)Arrays.fill(removed,y*w+part[0],y*w+part[1],0xff222222);
                check(!BiliPauseNotice.analyze(removed,w,h,area,true).found()
                    &&!focusedNotice(shifted,first,new int[]{part[0],405,part[1],446}).found(),
                    "either missing show glyph, seconds, ad or cancel must block both passes");
            }
        }
    }

    private static void replayAdaptiveNotice(BufferedImage image,BiliVisual.Result original){
        int w=image.getWidth(),h=image.getHeight();
        int left=Math.round(w*17/575f),right=Math.round(w*233/575f);
        int top=Math.round(h*315/1280f),bottom=Math.round(h*364/1280f);
        int[] dim=image.getRGB(0,0,w,h,null,0,w);
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++){
            int rgb=dim[y*w+x];
            int gray=(rgb>>16&255)*43/100;
            dim[y*w+x]=0xff000000|gray<<16|gray<<8|gray;
        }
        check(!BiliPauseNotice.analyze(dim,w,h,null).found(),"fixed contrast detector cannot see the dim notice");
        BiliVisual.Result dimHit=BiliPauseNotice.analyze(dim,w,h,null,true);
        check(dimHit.found()&&dimHit.requiresPair&&Math.abs(dimHit.x-original.x)<w*.012,
            "pause-specific search accepts low-brightness text with local contrast: "+dimHit.reason);
        check(BiliVisual.detectScene(dim,w,h,null,false,true,null,true).scene==BiliVisual.Scene.NOTICE,
            "the live pause frame still scans for the countdown if no modal is present");

        BufferedImage small=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics=small.createGraphics();
        graphics.drawImage(image,0,0,null);
        graphics.setColor(new java.awt.Color(22,22,22));
        graphics.fillRect(left,top,right-left,bottom-top);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double scale=.81;
        int narrower=left+(int)Math.round((right-left)*scale),shorter=top+(int)Math.round((bottom-top)*scale);
        graphics.drawImage(image,left,top,narrower,shorter,left,top,right,bottom,null);
        graphics.dispose();
        int[] resized=small.getRGB(0,0,w,h,null,0,w);
        BiliVisual.Result hit=BiliPauseNotice.analyze(resized,w,h,null,true);
        check(!BiliPauseNotice.analyze(resized,w,h,null).found()
            &&hit.found()&&Math.abs(hit.x-(left+(original.x-left)*scale))<w*.012,
            "pause-specific search follows the actual text scale: "+hit.reason);
        int start=left+Math.round((w*.065f-left)*(float)scale);
        int end=left+Math.round((w*.135f-left)*(float)scale);
        for(int y=top;y<shorter;y++)Arrays.fill(resized,y*w+start,y*w+end,0xff161616);
        check(!BiliPauseNotice.analyze(resized,w,h,null,true).found(),
            "small cancel and advertising wording still need the matching countdown prefix");
    }
    private static void replayTallNotice(String path)throws Exception{
        BufferedImage source=ImageIO.read(new File(path));
        for(int w:new int[]{480,575,720,1200}){
            int h=Math.round(w*2670/1200f);
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics=image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source,0,0,w,h,null);
            graphics.dispose();
            BiliPauseNotice.Area shortPlayer=BiliPauseNotice.nearPlayerBottom(w,h,0,w,(int)(h*.36));
            int[] full=image.getRGB(0,0,w,h,null,0,w);
            long started=System.nanoTime();
            BiliVisual.Result found=BiliPauseNotice.analyze(full,w,h,shortPlayer);
            long elapsed=(System.nanoTime()-started)/1_000_000L;
            check(found.found()&&found.requiresPair&&found.x>=w*.30&&found.x<=w*.38&&found.y>=h*.68&&found.y<=h*.70,
                "real tall video locates the lower cancel independent of an incorrect short viewport: "+found.reason);
            BiliVisual.Result preview=previewNotice(full,w,h,shortPlayer);
            check(preview.requiresPair&&preview.x==found.x&&preview.y==found.y,
                "cropped fallback still reaches the cancel button on tall videos with short tree bounds");
            BiliPauseNotice.Area tall=BiliPauseNotice.nearPlayerBottom(w,h,(int)(w*.075),(int)(w*.925),(int)(h*.728));
            check(BiliPauseNotice.detect(full,w,h,tall)!=null&&BiliPauseNotice.targetPosition(w,h,found.x,found.y,tall),
                "known tall player can confirm the real target");
            fillRegion(full,w,h,.066,.682,.136,.702,0xff25292b);
            check(BiliPauseNotice.detect(full,w,h,shortPlayer)==null,
                "lower fallback requires seconds wording as well as cancel and ad");
            System.out.println("Tall pause "+w+"x"+h+" => "+found.x+","+found.y+" in "+elapsed+" ms");
        }
        System.out.println("PASS: "+checks+" visual checks including tall notice replay");
    }
    private static BiliVisual.Result previewNotice(int[] full,int w,int h,BiliPauseNotice.Area area){
        BiliPauseNotice.SampleRegion region=BiliPauseNotice.previewRegion(w,h,area);
        int[] crop=new int[region.width*region.height];
        for(int y=0;y<region.height;y++)System.arraycopy(full,(region.top+y)*w,crop,y*region.width,region.width);
        return BiliPauseNotice.analyzePreview(crop,w,h,area,region);
    }
    private static void replayJumpPromo(String path)throws Exception{
        BufferedImage source=ImageIO.read(new File(path));
        for(int w:new int[]{480,575,720,1200}){
            int h=Math.round(w*2670/1200f);
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics=image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source,0,0,w,h,null);
            graphics.dispose();
            int[] pixels=image.getRGB(0,0,w,h,null,0,w);
            BiliVisual.Result hit=JumpPromo.detect(pixels,w,h);
            check(hit!=null&&hit.requiresPair&&JumpPromo.targetPosition(w,h,hit.x,hit.y),
                "actual Jump sheet chooses only the lower left opt-out");
            CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
            check(!proof.confirm(JumpPromo.OWNER,2749,0,w,h,hit,1000,1040)
                &&proof.confirm(JumpPromo.OWNER,2749,0,w,h,hit,1350,1390),
                "the same foreground still needs two fresh frames before touching the opt-out");
            for(int part=0;part<3;part++){
                int[] removed=pixels.clone();
                if(part==0)fillRegion(removed,w,h,.11,.93,.29,.955,0xff050505);
                if(part==1)fillRegion(removed,w,h,.405,.512,.56,.54,pixels[(int)(h*.524)*w+(int)(w*.8)]);
                if(part==2)fillRegion(removed,w,h,.40,.475,.60,.496,pixels[(int)(h*.487)*w+w/3]);
                check(JumpPromo.detect(removed,w,h)==null,"Jump proof requires opt-out and current sheet evidence "+part);
            }
        }
        System.out.println("PASS: "+checks+" visual checks including Jump promotion replay");
    }
    private static void fillRegion(int[] p,int w,int h,double left,double top,double right,double bottom,int color){
        for(int y=(int)(top*h);y<(int)(bottom*h);y++)Arrays.fill(p,y*w+(int)(left*w),y*w+(int)(right*w),color);
    }
    private static void replayMovedNotice(int[] pixels,int w,int h,BiliVisual.Result original){
        int dx=Math.round(w*.145f),dy=Math.round(h*.085f);
        int left=Math.round(w*.027f),right=Math.round(w*.407f);
        int top=Math.round(h*.244f),bottom=Math.round(h*.284f);
        int[] translated=new int[pixels.length];
        Arrays.fill(translated,0xff151515);
        for(int y=top;y<bottom;y++)
            System.arraycopy(pixels,y*w+left,translated,(y+dy)*w+left+dx,right-left);
        BiliPauseNotice.Area moved=BiliPauseNotice.nearPlayerBottom(w,h,dx,w,Math.round(h*.304f)+dy);
        BiliVisual.Result found=BiliPauseNotice.detect(translated,w,h,moved);
        check(found!=null&&Math.abs(found.x-original.x-dx)<=w*.012&&Math.abs(found.y-original.y-dy)<=h*.009,
            "cancel search follows a repositioned player and still returns screen coordinates");
        check(BiliPauseNotice.detect(translated,w,h)==null,"standard screen band cannot see the shifted control");
        check(found!=null&&BiliPauseNotice.targetPosition(w,h,found.x,found.y,moved)
            &&!BiliPauseNotice.targetPosition(w,h,found.x,found.y,null),"final position check follows the verified player");
    }
    static List<AdMatcher.Node> resumedPanelTree(int w,int h) {
        return new java.util.ArrayList<>(Arrays.asList(
            scaledNode(-1,w,h,0,0,1200,2670,""),
            scaledNode(0,w,h,0,809,1200,1001,""),
            scaledNode(1,w,h,930,844,1056,988,""),
            scaledNode(1,w,h,1056,844,1200,988,""),
            scaledNode(0,w,h,42,1838,90,1870,"广告"),
            scaledNode(0,w,h,32,821,180,911,"简介")
        ));
    }
    static List<AdMatcher.Node> playerTreeWithoutDrawnPanel(int w,int h){
        AdMatcher.Node follow=scaledNode(0,w,h,948,968,1164,1040,"关注");
        follow.id="tv.danmaku.bili:id/follow";follow.clickable=true;
        AdMatcher.Node share=scaledNode(0,w,h,938,1271,1164,1445,"分享");
        share.id="tv.danmaku.bili:id/frame_share";share.clickable=true;
        return new java.util.ArrayList<>(Arrays.asList(scaledNode(-1,w,h,0,0,1200,2670,""),
            scaledNode(0,w,h,32,821,180,911,"简介"),follow,share));
    }
    private static AdMatcher.Node scaledNode(int parent,int w,int h,int l,int t,int r,int b,String text){
        AdMatcher.Node node=new AdMatcher.Node(parent,Math.round(l*w/1200f),Math.round(t*h/2670f),
            Math.round(r*w/1200f),Math.round(b*h/2670f),text,"");
        if(parent==1){node.className="android.view.View";node.clickable=true;}
        return node;
    }
    private static void replayDrawn(String path,int labelTop,int cardTop,boolean resumed)throws Exception {
        BufferedImage source=ImageIO.read(new File(path));
        for(int[] display:new int[][]{{575,1280},{720,1602},{1200,2670}}) {
            int w=display[0],h=display[1];
            BufferedImage scaled=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics=scaled.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source,0,0,w,h,null);
            graphics.dispose();
            int[] pixels=scaled.getRGB(0,0,w,h,null,0,w);
            long start=System.nanoTime();
            BiliVisual.Result found=RenderedAdPanel.detect(pixels,w,h);
            check(!previewNotice(pixels,w,h,null).found(),"a bottom sheet never supplies an upper cancel target");
            System.out.println("Drawn panel "+w+"x"+h+": "+found.x+","+found.y+" "+found.reason
                +" in "+(System.nanoTime()-start)/1000000+" ms");
            check(found.found()&&!found.partialPanel&&found.requiresPair&&Math.abs(found.x-w*.94)<w*.009&&Math.abs(found.y-h*.343)<h*.007,
                "label-free real sheet must locate its live close icon and require a pair");
            BiliPanel.Hint inlineScope=new BiliPanel.Hint(scaledNode(0,w,h,0,1031,1200,2670,""),w,h);
            check(!BiliVisual.detect(pixels,w,h,inlineScope).found(),"a separate inline ad scope cannot include the actual close row");
            BiliVisual.Detection independent=BiliVisual.detectScene(pixels,w,h,inlineScope,true,false);
            check(independent.scene==BiliVisual.Scene.DRAWN_PANEL&&independent.result.requiresPair
                &&independent.result.x==found.x&&independent.result.y==found.y,
                "runtime fallback locates the independently verified sheet after a wrong native scope");
            BiliVisual.Detection duringPause=BiliVisual.detectScene(pixels,w,h,null,false,true,null,true);
            check(duringPause.scene==BiliVisual.Scene.DRAWN_PANEL&&duringPause.result.requiresPair
                &&duringPause.result.x==found.x&&duringPause.result.y==found.y,
                "the early countdown probe can recognize a fully rendered ad sheet in the same screenshot");
            if(w==720)replayDrawnPair(pixels,w,h,found);
            java.util.ArrayList<AdMatcher.Node> liveTree=new java.util.ArrayList<>();
            liveTree.add(new AdMatcher.Node(-1,0,0,w,h,"",""));
            AdMatcher.Node renderer=new AdMatcher.Node(0,0,h/3,w,h,"","");renderer.className="android.webkit.WebView";
            liveTree.add(renderer);
            liveTree.add(new AdMatcher.Node(0,w/36,found.y-w/13,w/7,found.y-2,"简介",""));
            for(int i=0;i<12;i++)liveTree.add(new AdMatcher.Node(1,w/10,h/2,w/2,h*3/4,"",""));
            check(BiliPanel.drawnTargetProblem(liveTree,w,h,found.x,found.y,found.adLabelX,found.adLabelY).isEmpty(),
                "current rendered ad and its actual pixel anchors can pass the final title check");
            List<AdMatcher.Node> player=playerTreeWithoutDrawnPanel(w,h);
            check(BiliPanel.drawnTargetProblem(player,w,h,found.x,found.y,found.adLabelX,found.adLabelY).isEmpty(),
                "the same proven ad can sit in front of an ordinary Bili player tree");
            if(resumed){
                List<AdMatcher.Node> tree=resumedPanelTree(w,h);
                check(RenderedAdPanel.visibleControls(tree,w,h,true)==0,"resume recheck models the loss of renderer context");
                check(BiliPanel.drawnTargetProblem(tree,w,h,found.x,found.y,found.adLabelX,found.adLabelY).isEmpty(),
                    "real resume screenshot and reported title control positions pass the final verification");
                tree.get(2).visible=false;
                check(!BiliPanel.drawnTargetProblem(tree,w,h,found.x,found.y,found.adLabelX,found.adLabelY).isEmpty(),
                    "matching screenshots cannot replace the missing corroborating title control");
            }
            for(int glyph=0;glyph<2;glyph++){
                int[] missing=pixels.clone();
                for(int y=h*(labelTop-2)/1280;y<h*cardTop/1280;y++){
                    Arrays.fill(missing,y*w+w*(16+14*glyph)/575,y*w+w*(32+16*glyph)/575,pixels[y*w+w*62/575]);
                }
                BiliVisual.Result partial=RenderedAdPanel.detect(missing,w,h);
                check(!partial.found()&&partial.partialPanel&&partial.adLabelX<0,
                    "each disclosure character is mandatory; a header alone has no touch target: "+glyph);
                if(w==720&&glyph==0){
                    BiliVisual.Result duringPausePartial=BiliVisual.detectScene(missing,w,h,null,false,true,null,true).result;
                    check(!duringPausePartial.found()&&duringPausePartial.partialPanel,
                        "the combined pause scene preserves the non-actionable partial header signal");
                }
            }
            int[] noEdge=pixels.clone();
            for(int y=h*(cardTop-2)/1280;y<h*(cardTop+15)/1280;y++){
                Arrays.fill(noEdge,y*w+w/6,y*w+w*5/6,pixels[(h*(cardTop-3)/1280)*w+w/2]);
            }
            check(!RenderedAdPanel.detect(noEdge,w,h).found(),"label requires the adjacent card boundary");
            int[] noClose=pixels.clone();
            int r=Math.round(w*.021f);
            for(int y=found.y-r;y<=found.y+r;y++){
                Arrays.fill(noClose,y*w+found.x-r,y*w+found.x+r,pixels[y*w+found.x-r-1]);
            }
            BiliVisual.Result missingClose=RenderedAdPanel.detect(noClose,w,h);
            check(!missingClose.found()&&!missingClose.partialPanel,"disclosure without X cannot authorize a touch or header retry");
        }
        System.out.println("PASS: "+checks+" visual checks including drawn panel replay");
    }
    private static void replayDrawnPair(int[] firstFrame,int w,int h,BiliVisual.Result first){
        int[] changedVideo=firstFrame.clone();
        for(int y=h/12;y<h/4;y++)Arrays.fill(changedVideo,y*w+w/3,y*w+w*2/3,0xff364165);
        BiliVisual.Result second=RenderedAdPanel.detect(changedVideo,w,h);
        check(second.found(),"the confirming frame can show different video content above the sheet");

        String owner="tv.danmaku.bili";
        int window=7294;
        long stamp=38556,readAt=38736;
        VisualReview review=new VisualReview();
        review.requested(stamp);
        long next=review.pairedRequestAt(readAt,stamp);
        check(next==38906,"a first matching frame schedules confirmation at the shared capture floor");
        CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
        check(!proof.confirm(owner,window,0,w,h,first,stamp,readAt),"first drawn frame never authorizes a touch");
        check(proof.confirm(owner,window,0,w,h,second,next,next+100),"same-window sheet approves the next fresh frame");
        proof.reset();
        check(!proof.confirm(owner,window,0,w,h,first,stamp,readAt)
            &&!proof.confirm("dev.local.qingtiao",7368,0,w,h,second,next,next+100),
            "the foreground diagnostic app cannot confirm the original ad target");
    }
    private static int[] fixture(int w,int h,int shape,boolean bar,boolean more,boolean dark,double cx,double cy) {
        int[] p=new int[w*h];Arrays.fill(p,dark?0xff17181a:0xffeeeeee);
        if(bar)for(int y=(int)(h*.918);y<(int)(h*.966);y++)for(int x=(int)(w*.13);x<(int)(w*.88);x++)p[y*w+x]=0xffdf477f;
        symbol(p,w,h,shape,cx,cy,more);return p;
    }
    private static void symbol(int[] p,int w,int h,int shape,double rx,double ry,boolean more) {
        int cx=(int)(w*rx),cy=(int)(h*ry),r=Math.max(5,(int)(w*.013));
        int handleY=cy-(int)(w*.066),handleH=Math.max(2,(int)(w*.006));
        for(int y=handleY-handleH/2;y<=handleY+handleH/2;y++)for(int x=(int)(w*.465);x<=(int)(w*.535);x++)
            if(y>=0&&y<h)p[y*w+x]=0xff606367;
        for(int dy=-r;dy<=r;dy++)for(int dx=-r;dx<=r;dx++) {
            boolean on=shape==0?(Math.abs(dx-dy)<=1||Math.abs(dx+dy)<=1):shape==1?(Math.abs(dx)<=1||Math.abs(dy)<=1)
                :shape==2?(Math.abs(dx*dx+dy*dy-r*r)<=r*2):shape==3?Math.abs(dx-dy)<=1:shape==4?Math.abs(dy)<=1:false;
            int x=cx+dx,y=cy+dy;if(on&&x>=0&&x<w&&y>=0&&y<h)p[y*w+x]=0xffa9abad;
        }
        if(more)for(int d=-1;d<=1;d++) {
            int x=cx-(int)(w*.104),y=cy+d*Math.max(4,(int)(w*.0104));
            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)if(dx*dx+dy*dy<=1&&x+dx>=0&&x+dx<w&&y+dy>=0&&y+dy<h)p[(y+dy)*w+x+dx]=0xffa9abad;
        }
    }
}
