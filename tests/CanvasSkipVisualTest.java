package dev.local.qingtiao;
import java.awt.*;import java.awt.image.BufferedImage;import java.io.File;import java.util.ArrayList;import javax.imageio.ImageIO;
public final class CanvasSkipVisualTest {
    private static int checks;private static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    private static BiliVisual.Result detect(BufferedImage im,boolean nativeAd){int w=im.getWidth(),h=im.getHeight();return CanvasSkipVisual.detect(im.getRGB(0,0,w,h,null,0,w),w,h,nativeAd);}
    private static BufferedImage copy(BufferedImage s){BufferedImage im=new BufferedImage(s.getWidth(),s.getHeight(),1);Graphics2D g=im.createGraphics();g.drawImage(s,0,0,null);g.dispose();return im;}
    private static void erase(BufferedImage im,int x,int y,int w,int h){Graphics2D g=im.createGraphics();g.setColor(new Color(30,30,30));g.fillRect(Math.round(x*im.getWidth()/575f),Math.round(y*im.getHeight()/1280f),Math.round(w*im.getWidth()/575f),Math.round(h*im.getHeight()/1280f));g.dispose();}
    public static void main(String[] args)throws Exception {
        ArrayList<AdMatcher.Node> nodes=new ArrayList<>();AdMatcher.Node n=new AdMatcher.Node(-1,0,0,1200,2670,"",null);nodes.add(n);
        check(CanvasSkipVisual.context("any.first.app",true,nodes)&&CanvasSkipVisual.context("any.second.app",true,nodes),"no owner allow-list for drawn layout");
        testLabelHint();
        testGuidedWordWithAdjacentDigit();
        check(!CanvasSkipVisual.context("any.app",false,nodes),"startup deadline remains");
        check(!CanvasSkipVisual.context("com.openai.chatgpt",true,nodes),"pasted screenshots are not live ads");
        check(!CanvasSkipVisual.context(null,true,nodes),"known current owner required");
        check(!CanvasSkipVisual.context("any.app",true,new ArrayList<AdMatcher.Node>()),"empty tree rejected");
        n.password=true;check(!CanvasSkipVisual.context("any.app",true,nodes),"sensitive page rejected");n.password=false;
        n.editable=true;check(!CanvasSkipVisual.context("any.app",true,nodes),"chat or input page rejected");n.editable=false;
        n.className="ImagePreview";check(!CanvasSkipVisual.context("any.app",true,nodes),"photo preview cannot authorize a screenshot tap");n.className="";
        n.text="广告";check(CanvasSkipVisual.nativeAd(nodes),"exact visible native ad evidence");n.visible=false;check(!CanvasSkipVisual.nativeAd(nodes),"hidden evidence rejected");n.visible=true;n.text="广告设置";check(!CanvasSkipVisual.nativeAd(nodes),"unrelated settings rejected");
        check(!CanvasSkipVisual.detect(new int[720*1602],720,1602,true).found(),"native evidence without glyphs cannot touch");
        check(!CanvasSkipVisual.detect(null,720,1602,false).found(),"invalid pixels rejected");
        CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();BiliVisual.Result word=new BiliVisual.Result(620,90,24,"current");
        check(!proof.confirm("any.first.app",1,0,720,1602,word,1000,1040),"first frame never authorizes touch");
        check(!proof.confirm("any.first.app",1,0,720,1602,word,1000,1090),"same screenshot cannot count twice");
        check(proof.confirm("any.first.app",1,0,720,1602,word,1350,1390),"two fresh frames can confirm any current owner");
        for(int mode=0;mode<8;mode++){proof.reset();proof.confirm("any.first.app",1,0,720,1602,word,1000,1040);BiliVisual.Result next=mode==5?new BiliVisual.Result(650,90,24,"moved"):word;
            check(!proof.confirm(mode==0?"any.second.app":"any.first.app",mode==1?2:1,mode==2?1:0,mode==3?721:720,mode==4?1603:1602,next,mode==6?2400:1350,mode==7?2000:mode==6?2440:1390),"changed owner/window/display/size/word/gap/stale proof rejected");}
        for(String path:args){
            if(path.startsWith("guided:")){
                replayGuidedLabel(path.substring("guided:".length()));
                continue;
            }
            if(path.startsWith("capsule:")||path.startsWith("ring:")){
                replayCorner(path.substring(path.indexOf(':')+1),path.startsWith("ring:"));
                continue;
            }
            BufferedImage src=ImageIO.read(new File(path));boolean suffix=path.contains("9733");for(int[] size:new int[][]{{575,1280},{720,1602},{1200,2670},{1440,3136}}){int w=size[0],h=size[1];BufferedImage im=new BufferedImage(w,h,1);Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(src,0,0,w,h,null);g.dispose();long start=System.nanoTime();BiliVisual.Result r=detect(im,false);System.out.println(new File(path).getName()+" "+w+"x"+h+" "+r.found()+" @"+r.x+","+r.y+" "+r.reason+" "+(System.nanoTime()-start)/1000000+"ms");
            check(r.found(),"both drawn orders work without SDK or native ad label");check(r.x>w*.78&&r.x<w*.96&&r.y<h*.23,"word geometry follows current upper-right control");
            int x0=Math.round((r.x-r.size*.9f)*575/w),y0=Math.round((r.y-r.size*.45f)*1280/h),sw=Math.max(8,Math.round(r.size*.85f*575/w)),sh=Math.max(10,Math.round(r.size*.9f*1280/h));
            for(int part=0;part<2;part++){BufferedImage missing=copy(im);g=missing.createGraphics();g.setColor(new Color(30,30,30));int gw=Math.round(r.size*1.15f);g.fillRect(part==0?r.x-gw:r.x,r.y-Math.round(r.size*.65f),gw,Math.round(r.size*1.3f));g.dispose();BiliVisual.Result absent=detect(missing,false);check(!absent.found(),"each full skip character is mandatory, part="+part+", original="+r.x+","+r.y+","+r.size+", remaining="+absent.x+","+absent.y);}
            for(int[] rect:suffix?new int[][]{{494,43,11,41},{507,43,22,41},{490,1236,27,30},{516,1234,24,34},{540,1234,25,34}}:new int[][]{{498,185,8,39},{482,185,15,39},{497,1240,26,30},{522,1238,17,30},{539,1238,18,30}}){BufferedImage missing=copy(im);erase(missing,rect[0],rect[1],rect[2],rect[3]);check(!detect(missing,false).found(),"separator/digit/icon/each ad glyph mandatory without native evidence "+java.util.Arrays.toString(rect));}
            for(int digit=0;digit<=9;digit++){BufferedImage countdown=copy(im);erase(countdown,suffix?507:482,suffix?43:185,suffix?22:15,39);g=countdown.createGraphics();g.setColor(Color.WHITE);g.setFont(new Font("Microsoft YaHei",Font.PLAIN,Math.round((suffix?20:18)*w/575f)));g.drawString(Integer.toString(digit),Math.round((suffix?512:485)*w/575f),Math.round((suffix?74:213)*h/1280f));g.dispose();check(detect(countdown,false).found(),"changing countdown digit "+digit);}
            for(String other:new String[]{"领取","登录"}){BufferedImage text=copy(im);erase(text,suffix?507:457,suffix?43:185,suffix?65:40,39);g=text.createGraphics();g.setColor(Color.WHITE);g.setFont(new Font("Microsoft YaHei",Font.PLAIN,Math.round((suffix?20:18)*w/575f)));g.drawString(other,Math.round((suffix?512:458)*w/575f),Math.round((suffix?74:213)*h/1280f));g.dispose();check(!detect(text,false).found(),"neighboring words are not an isolated countdown");}
            BufferedImage noAd=copy(im);erase(noAd,480,1225,95,55);check(!detect(noAd,false).found()&&detect(noAd,true).found(),"bitmap ad evidence can be replaced only by independently current native evidence");
            BufferedImage body=copy(im);erase(body,0,300,575,850);check(detect(body,false).found(),"creative is not a template");
        }}
        System.out.println("PASS: "+checks+" generic drawn skip checks");
    }
    private static ArrayList<AdMatcher.Node> labelScene(){
        ArrayList<AdMatcher.Node> nodes=new ArrayList<>();
        nodes.add(new AdMatcher.Node(-1,0,0,1200,2670,"","example.app:id/root_view"));
        nodes.add(new AdMatcher.Node(0,0,0,1200,2370,"","example.app:id/splash_ad_container"));
        nodes.add(new AdMatcher.Node(1,1021,216,1093,270,"跳过",null));
        return nodes;
    }
    private static CanvasSkipVisual.LabelHint labelHint(ArrayList<AdMatcher.Node> nodes){
        return CanvasSkipVisual.labelHint("example.app",true,nodes,1200,2670);
    }
    private static void testLabelHint(){
        CanvasSkipVisual.LabelHint first=labelHint(labelScene());
        check(first!=null&&first.contains(1057,243)&&first.same(labelHint(labelScene())),
            "the reported bounds can guide a current-frame lookup");
        check(CanvasSkipVisual.labelHint("example.app",false,labelScene(),1200,2670)==null,"the guide expires after startup");
        for(int i=0;i<7;i++){
            ArrayList<AdMatcher.Node> nodes=labelScene();
            if(i==0)nodes.get(1).id="example.app:id/rootLayout";
            if(i==1)nodes.get(1).visible=false;
            if(i==2)nodes.get(1).top=500;
            if(i==3)nodes.get(2).desc="会员去广告";
            if(i==4)nodes.get(2).enabled=false;
            if(i==5)nodes.add(new AdMatcher.Node(1,910,210,990,262,"跳过 2",null));
            if(i==6)nodes.get(0).className="ImagePreview";
            check(labelHint(nodes)==null,"weak or conflicting current evidence must not guide a click: "+i);
        }
        ArrayList<AdMatcher.Node> moved=labelScene();
        moved.get(2).top+=10;
        check(!first.same(labelHint(moved)),"even a small label movement invalidates the old action coordinate");
        CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
        BiliVisual.Result target=new BiliVisual.Result(1057,243,35,"current",true);
        check(!proof.confirm("example.app",1,0,1200,2670,target,1000,1040,true)
            &&!proof.confirm("example.app",1,0,1200,2670,target,1350,1390,false)
            &&!proof.confirm("example.app",1,0,1200,2670,target,1700,1740,true)
            &&proof.confirm("example.app",1,0,1200,2670,target,2050,2090,true),
            "guided and general detection cannot supply each other's second frame");
    }
    private static void testGuidedWordWithAdjacentDigit(){
        int w=720,h=1602,x=616,y=138,glyphWidth=34,glyphHeight=17;
        int[] pixels=new int[w*h];
        java.util.Arrays.fill(pixels,0xff383838);
        float[] glyphs=SkipGlyphs.reference(2,40,20);
        for(int row=0;row<glyphHeight;row++)for(int col=0;col<glyphWidth;col++){
            int gray=Math.round(glyphs[row*20/glyphHeight*40+col*40/glyphWidth]);
            gray=Math.min(255,gray*2-25);
            pixels[(y+row)*w+x+col]=0xff000000|gray<<16|gray<<8|gray;
        }
        for(int row=y+3;row<y+glyphHeight-2;row++)
            java.util.Arrays.fill(pixels,row*w+655,row*w+659,0xffeeeeee);
        CanvasSkipVisual.LabelHint hint=labelHint(labelScene());
        check(!CornerSplashVisual.detectNearLabel(pixels,w,h,hint).found(),"the single capsule reference misses this alternate skip word");
        BiliVisual.Result unconstrained=PlainSkipVisual.detect(pixels,w,h);
        check(!unconstrained.found()&&unconstrained.reason.matches(".*最高分=(?:9[0-9]|100)%$"),
            "unconstrained recognition sees the letters but rejects the adjacent digit: "+unconstrained.reason);
        BiliVisual.Result hit=CanvasSkipVisual.detectNearLabel(pixels,w,h,hint);
        check(hit.found()&&hit.requiresPair&&hint.project(w,h).contains(hit.x,hit.y),"the native guide reuses both complete alternate glyphs");
        for(int row=y;row<y+glyphHeight;row++)
            java.util.Arrays.fill(pixels,row*w+x,row*w+x+glyphWidth/2,0xff383838);
        check(!CanvasSkipVisual.detectNearLabel(pixels,w,h,hint).found(),"a missing skip character is rejected even with live native ad evidence");
    }
    private static void replayGuidedLabel(String path)throws Exception{
        BufferedImage source=ImageIO.read(new File(path));
        CanvasSkipVisual.LabelHint hint=labelHint(labelScene());
        for(int w:new int[]{575,720,1200}){
            int h=Math.round(w*2670f/1200);
            BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(source,0,0,w,h,null);
            g.dispose();
            erase(im,212,48,152,40);
            erase(im,526,109,14,17);
            int[] pixels=im.getRGB(0,0,w,h,null,0,w);
            long start=System.nanoTime();
            BiliVisual.Result hit=CanvasSkipVisual.detectNearLabel(pixels,w,h,hint);
            System.out.printf("Guided %s %dx%d => %d,%d in %.1f ms%n",new File(path).getName(),w,h,hit.x,hit.y,(System.nanoTime()-start)/1e6);
            check(hit.found()&&hit.requiresPair&&hint.contains(Math.round(hit.x*1200f/w),Math.round(hit.y*2670f/h)),
                "native full-screen evidence supports the exact skip word even when the rendered badge or suffix disappears");
            CanvasSkipVisual.LabelHint region=hint.project(w,h);
            int[] darkLabel=pixels.clone();
            for(int y=region.top;y<region.bottom;y++)for(int x=region.left;x<region.right;x++)darkLabel[y*w+x]^=0x00ffffff;
            BiliVisual.Result alternative=CanvasSkipVisual.detectNearLabel(darkLabel,w,h,hint);
            check(alternative.found()&&alternative.requiresPair&&region.contains(alternative.x,alternative.y),
                "a positively verified native label can guide either glyph contrast polarity");
            for(int y=region.top;y<region.bottom;y++)
                java.util.Arrays.fill(darkLabel,y*w+region.left,y*w+alternative.x,0xffeeeeee);
            check(!CanvasSkipVisual.detectNearLabel(darkLabel,w,h,hint).found(),"the opposite polarity still requires both glyphs");
            erase(im,489,108,17,18);
            check(!CanvasSkipVisual.detectNearLabel(im.getRGB(0,0,w,h,null,0,w),w,h,hint).found(),
                "a native label cannot authorize an invisible visual target");
        }
    }
    private static void replayCorner(String path,boolean ring)throws Exception{
        BufferedImage src=ImageIO.read(new File(path));
        for(int w:new int[]{575,720,1200}){
            int h=Math.round(w*2670f/1200);
            BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src,0,0,w,h,null);
            g.dispose();
            long start=System.nanoTime();
            BiliVisual.Result r=detect(im,false);
            System.out.printf("%s %dx%d => %d,%d in %.1f ms%n",new File(path).getName(),w,h,r.x,r.y,(System.nanoTime()-start)/1e6);
            check(r.found()&&r.requiresPair&&r.adLabelX>=0&&r.adLabelY>=0,"current pixel ad proof and skip must both match");
            check(Math.abs(r.x/(double)w-(ring?.919:.881))<.012&&Math.abs(r.y/(double)h-(ring?.065:.091))<.008,
                "click is in the observed control");
            CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
            check(!proof.confirm("example.app",1,0,w,h,r,1000,1040)&&proof.confirm("example.app",1,0,w,h,r,1350,1390),
                "the new layout uses the existing two-fresh-frame gate");
            for(int[] rect:ring?new int[][]{{529,1242,24,16},{510,75,18,18},{528,75,19,18}}
                :new int[][]{{303,57,35,20},{489,108,17,18},{506,108,18,18},{528,108,11,18}}){
                BufferedImage missing=copy(im);
                erase(missing,rect[0],rect[1],rect[2],rect[3]);
                check(!detect(missing,false).found(),"missing label, character or countdown must reject the target: "+java.util.Arrays.toString(rect));
            }
            if(ring){
                BufferedImage missing=copy(im);
                g=missing.createGraphics();
                g.setColor(new Color(159,207,230));
                int left=Math.round(w*510/575f),top=Math.round(h*75/1280f);
                int right=Math.round(w*547/575f),bottom=Math.round(h*92/1280f);
                g.fillRect(Math.round(w*499/575f),Math.round(h*53/1280f),Math.round(w*61/575f),Math.round(h*58/1280f));
                g.drawImage(im,left,top,right,bottom,left,top,right,bottom,null);
                g.dispose();
                check(!detect(missing,false).found(),"bare skip word and footer ad do not prove a circular control");
            }
        }
    }
}
