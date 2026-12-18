package dev.local.qingtiao;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

public final class WebAnchorVisualTest {
    private static int checks;
    private static void check(boolean hit,String why){checks++;if(!hit)throw new AssertionError(why);}

    public static void main(String[] args)throws Exception{
        AdMatcher.Node web=new AdMatcher.Node(-1,0,250,1200,2650,"","");web.className="android.webkit.WebView";
        check(WebAnchorVisual.context(WebAnchorVisual.WIKI,Arrays.asList(web),1200,2670),"the current Wiki WebView corroborates an anchor probe");
        check(!WebAnchorVisual.context("demo.app",Arrays.asList(web),1200,2670),"discovery remains scoped to the verified layout");
        AdMatcher.Node row=new AdMatcher.Node(0,0,2700,1200,3000,"","");
        row.visible=false;row.className="android.view.View";
        check(WebAnchorVisual.discardLeaf(row,0),"omit invisible inert leaf");
        check(!WebAnchorVisual.discardLeaf(row,1),"preserve invisible parent");
        row.visible=true;
        check(!WebAnchorVisual.discardLeaf(row,0),"preserve visible row");
        int kept=0;
        for(int i=0;i<1300;i++){
            row.visible=i<520;
            if(!WebAnchorVisual.discardLeaf(row,i%5==0?1:0))kept++;
        }
        check(kept==676,"long page retains all visible items and invisible parents");
        row.password=true;
        check(!WebAnchorVisual.discardLeaf(row,0),"never compact a password field");
        web.editable=true;
        check(!WebAnchorVisual.context(WebAnchorVisual.WIKI,Arrays.asList(web),1200,2670),"editable WebView rejected");
        AdMatcher.Node close=new AdMatcher.Node(-1,18,2609,75,2669,"","close_button");
        close.clickable=true;
        check(WebAnchorVisual.footerClose(Arrays.asList(close),1200,2670),"reported footer close activates the new check");
        close.top=2100;
        check(!WebAnchorVisual.footerClose(Arrays.asList(close),1200,2670),"a generic close ID away from the bottom edge does not activate it");
        check(!WebAnchorVisual.detect(new int[10],720,1602).found(),"short screenshot strip rejected");
        for(String path:args)replay(new File(path));
        System.out.println("PASS: "+checks+" WebView anchor checks");
    }

    private static void replay(File file)throws Exception{
        BufferedImage input=ImageIO.read(file);
        boolean left=file.getName().contains("3780")||file.getName().contains("4444");
        boolean footer=file.getName().contains("4433");
        boolean ordinaryPage=file.getName().contains("4435");
        for(int w:new int[]{480,575,720,1200}){
            int h=Math.round(w*2670f/1200),top=WebAnchorVisual.cropTop(h);
            BufferedImage frame=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=frame.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(input,0,0,w,h,null);g.dispose();
            int[] header=frame.getRGB(0,0,w,h/5,null,0,w);
            BiliVisual.Result overlay=WebAnchorVisual.overlay(header,w,h);
            if(file.getName().contains("4730")){
                check(overlay.found()&&overlay.requiresPair&&Math.abs(overlay.x-w*.92)<w*.012
                    &&Math.abs(overlay.y-h*.136)<w*.012,"overlay close "+w);
                for(int part:new int[]{0,1,2}){
                    int[] masked=header.clone();
                    erase(masked,w,0,(int)(w*(part==0?.955:part==1?.89:.92)),0,
                        (int)(w*(part==0?1:part==1?.92:.95)),h/5);
                    check(!WebAnchorVisual.overlay(masked,w,h).found(),"missing overlay proof "+part);
                }
                System.out.println("overlay "+w+" => "+overlay.x+","+overlay.y);
                continue;
            }
            check(!overlay.found(),"no interstitial on ordinary page or banner");
            int[] strip=frame.getRGB(0,top,w,h-top,null,0,w);
            BiliVisual.Result either=WebAnchorVisual.detectEither(strip,w,h);
            if(ordinaryPage){
                check(!either.found(),"ordinary PeriLink page has no banner evidence");
                continue;
            }
            BiliVisual.Result match=WebAnchorVisual.detect(strip,w,h,footer);
            check(match.found()&&match.requiresPair&&Math.abs(match.x-w*.069)<w*.011
                &&Math.abs(match.y-h*(file.getName().contains("4731")?.925:left?.88:.846))<h*.011,
                file.getName()+" at "+w+" must match only the actual V; "+match.x+","+match.y+" "+match.reason);
            check(either.found()&&either.x==match.x&&either.y==match.y&&either.adLabelX==match.adLabelX
                &&either.adLabelY==match.adLabelY,"discovery recognizes this banner with or without a native close label");
            check(WebAnchorVisual.targetPosition(w,h,match.x,match.y),"pixel-derived target stays within WebView button bounds");
            CanvasSkipVisual.Proof proof=new CanvasSkipVisual.Proof();
            check(!proof.confirm(WebAnchorVisual.WIKI,335,0,w,h,match,1000,1070)
                &&proof.confirm(WebAnchorVisual.WIKI,335,0,w,h,match,1350,1420),"two fresh independent frames before touch");
            int[] hidden=strip.clone();
            erase(hidden,w,top,(int)(w*.037),match.y-(int)(w*.030),(int)(w*.105),match.y+(int)(w*.028));
            check(!WebAnchorVisual.detect(hidden,w,h,footer).found(),"an ad with a missing chevron is not a touch target");
            if(footer){
                if(w==720)check(!WebAnchorVisual.detect(strip,w,h).found(),"at device analysis resolution the older badge rule misses this footer");
                int[] noTriangle=strip.clone();
                erase(noTriangle,w,top,(int)(w*.071),h-(int)(w*.052),(int)(w*.126),h);
                check(!WebAnchorVisual.detect(noTriangle,w,h,true).found(),"the footer X alone cannot trigger the V");
                int[] noClose=strip.clone();
                erase(noClose,w,top,(int)(w*.018),h-(int)(w*.048),(int)(w*.063),h);
                check(!WebAnchorVisual.detect(noClose,w,h,true).found(),"the triangle alone cannot trigger the V");
                check(WebAnchorVisual.detect(darkUi(strip),w,h,true).found(),"footer evidence also survives a dark surface");
                System.out.println(file.getName()+" "+w+"x"+h+" => "+match.x+","+match.y+" triangle "+match.adLabelX+","+match.adLabelY);
                continue;
            }
            check(!WebAnchorVisual.detect(strip,w,h,true).found(),"previous banner shapes do not activate the new evidence rule");
            int[] noAd=strip.clone();
            erase(noAd,w,top,left?0:(int)(w*.91),match.adLabelY-(int)(w*.020),left?(int)(w*.033):w,
                Math.min(h,match.adLabelY+(int)(w*.026)));
            check(!WebAnchorVisual.detect(noAd,w,h).found(),"plain arrow stays untouched without the advertisement information ring");
            BiliVisual.Result dark=WebAnchorVisual.detect(darkUi(strip),w,h);
            check(dark.found()&&Math.abs(dark.x-match.x)<=w*.009&&Math.abs(dark.y-match.y)<=w*.012,
                "simulated dark banner recognizes the same tab position: "+file.getName()+" "+w);
            check(!WebAnchorVisual.detect(darkUi(noAd),w,h).found(),"dark mode still requires independent ad information");
            System.out.println(file.getName()+" "+w+"x"+h+" => "+match.x+","+match.y+" info "+match.adLabelX+","+match.adLabelY);
        }
    }

    private static void erase(int[] strip,int w,int top,int left,int above,int right,int bottom){
        for(int y=Math.max(above,top);y<bottom;y++)Arrays.fill(strip,(y-top)*w+left,(y-top)*w+right,0xfffafafa);
    }
    private static int[] darkUi(int[] source){
        int[] converted=source.clone();
        for(int i=0;i<converted.length;i++){
            int c=converted[i],r=c>>16&255,g=c>>8&255,b=c&255;
            if(Math.abs(r-g)<=18&&Math.abs(g-b)<=18&&Math.abs(r-b)<=18)converted[i]=c^0x00ffffff;
        }
        return converted;
    }
}
