package dev.local.qingtiao;

import java.util.List;
import java.util.Locale;

/** A left disclosure and skip label beside a separate mini-program menu. */
final class MiniProgramSkipVisual {
    static final String WECHAT="com.tencent.mm";
    // White strokes of the two disclosure characters and their downward chevron only.
    private static final long[] DISCLOSURE={
        0x0000000000000000L,0x0000000000000000L,0x0000000180003800L,0x000000018c003800L,
        0x000000018c003c00L,0x0000007ffe0fffe0L,0x0000000182001b60L,0x0000000183000020L,
        0x0000000180000060L,0x000001ffff800060L,0x0c0200e6b4000060L,0x0e06000000000060L,
        0x070c000000000060L,0x0318007ffe000060L,0x01f0006006000020L,0x00e0006006000030L,
        0x0040006006000030L,0x0000003c0e000038L,0x0000007ffe000018L,0x0000007006000000L,
        0x0000000000000000L,0x0000000000000000L
    };
    private static final float[] FONT_SCALES={1f,.92f,1.08f};
    private static final int[] RING_X={100,71,0,-71,-100,-71,0,71};
    private static final int[] RING_Y={0,71,100,71,0,-71,-100,-71};

    static boolean context(String pkg,boolean startup,List<AdMatcher.Node> nodes,int w,int h){
        if(!WECHAT.equals(pkg)||!startup||nodes==null||nodes.isEmpty()||nodes.size()>=1000||AdMatcher.sensitive(nodes))return false;
        for(AdMatcher.Node n:nodes)if(n.visible){
            if((n.editable||n.checkable)&&n.left<w*.36&&n.right>w*.025&&n.top<h*.13&&n.bottom>h*.04)return false;
            String role=((n.className==null?"":n.className)+" "+(n.id==null?"":n.id)).toLowerCase(Locale.ROOT);
            if(role.contains("gallery")||role.contains("imagepreview")||role.contains("image_preview")||role.contains("imageviewer")
                ||role.contains("image_viewer")||"查看原图".equals(n.text)||"保存图片".equals(n.text)
                ||"查看原图".equals(n.desc)||"保存图片".equals(n.desc))return false;
        }
        return true;
    }

    static boolean skipHint(List<AdMatcher.Node> nodes,int w,int h){
        for(AdMatcher.Node n:nodes)if(n.visible&&n.enabled&&!n.editable&&!n.checkable
            &&("跳过".equals(n.text)||"跳过".equals(n.desc))&&n.left>=w*.15&&n.right<=w*.38
            &&n.top>=h*.03&&n.bottom<=h*.14&&n.right>n.left&&n.bottom>n.top)return true;
        return false;
    }

    static boolean actionContext(String pkg,boolean startup,List<AdMatcher.Node> nodes,int w,int h){
        return context(pkg,startup,nodes,w,h)&&!WmSplashVisual.hasControl(nodes)
            &&NativeSplashSkip.find(nodes,w,h,startup,pkg)==NativeSplashSkip.NO_MATCH;
    }
    static boolean targetPosition(int w,int h,int x,int y,int adX,int adY){
        return x>=w*.19&&x<=w*.365&&y>=h*.038&&y<=h*.126
            &&adX>=w*.065&&adX<=w*.135&&x-adX>=w*.095&&Math.abs(y-adY)<=w*.01;
    }

    static final class Detection {
        final BiliVisual.Result target;
        final boolean disclosure;
        Detection(BiliVisual.Result target,boolean disclosure){this.target=target;this.disclosure=disclosure;}
    }

    static Detection analyze(int[] pixels,int w,int h){
        if(pixels==null||w<240||h<w*1.4||h>w*3||pixels.length%w!=0||pixels.length/w<headerRows(h))
            return miss("画面尺寸不适用",false);
        int row=menuRow(pixels,w,h);
        if(row<0)return miss("未确认右侧三点与圆形小程序菜单",false);
        float unit=w/575f;
        int adX=0,adY=0,adRight=0,arrowShift=Math.max(1,Math.round(3*unit));
        double best=0;
        boolean adSeen=false;
        for(float font:FONT_SCALES){
            float scale=unit*font;
            int height=Math.round(DISCLOSURE.length*scale),width=Math.round(64*scale);
            int center=row+Math.round(2*unit)-height/2,margin=Math.max(2,Math.round(6*unit));
            for(int y=center-margin;y<=center+margin;y++){
                for(int x=Math.round(23*unit);x<=Math.round(47*unit);x++){
                    double first=strokeScore(pixels,w,x,y,width,height,2,23);
                    if(first<.52)continue;
                    double second=strokeScore(pixels,w,x,y,width,height,23,43);
                    if(second<.52)continue;
                    adSeen=true;
                    double arrow=strokeScore(pixels,w,x,y,width,height,47,63);
                    if(arrow<.57){
                        arrow=Math.max(arrow,strokeScore(pixels,w,x-arrowShift,y,width,height,47,63));
                        arrow=Math.max(arrow,strokeScore(pixels,w,x+arrowShift,y,width,height,47,63));
                    }
                    if(arrow<.57&&lightChevron(pixels,w,x+Math.round(55*scale),y+Math.round(14*scale),unit))
                        arrow=.58;
                    double total=first+second+arrow;
                    if(arrow>=.57&&total>best){
                        best=total;adX=x+Math.round(21*scale);adY=y+height/2;adRight=x+width;
                    }
                }
            }
        }
        if(adRight==0)return miss(adSeen?"已确认广告两字，未确认下箭头":"右侧小程序菜单已确认，左侧未匹配广告两字",false);
        return skip(pixels,w,adX,adY,adRight,unit);
    }
    static int headerRows(int height){return (int)Math.ceil(height*.15);}

    private static Detection skip(int[] pixels,int w,int adX,int adY,int adRight,float unit){
        // The host can lay out the two labels separately. The gap is not part of either glyph.
        int left=adRight+Math.round(10*unit),right=Math.round(w*.365f),rowSlop=Math.max(2,Math.round(4*unit));
        int commonX=adX+Math.round(67*unit),commonSlop=Math.round(7*unit);
        int bestX=0,bestY=0,bestHeight=0;double best=.85;
        SkipGlyphs.InkWork scratch=new SkipGlyphs.InkWork();
        for(int pass=0;pass<2&&bestHeight==0;pass++){
            int start=pass==0?Math.max(left,commonX-commonSlop):left;
            for(float font:FONT_SCALES){
                int width=Math.round(41*unit*font),height=Math.round(22*unit*font);
                for(int dw=-1;dw<=1;dw++)for(int dh=-2;dh<=2;dh++){
                    int boxW=width+dw,boxH=height+dh;
                    int end=pass==0?Math.min(right-boxW,commonX+commonSlop):right-boxW;
                    for(int cy=adY-rowSlop;cy<=adY+rowSlop;cy++)for(int x=start;x<=end;x++){
                        if(pass!=0&&Math.abs(x-commonX)<=commonSlop)continue;
                        int y=cy-boxH/2;
                        if(SkipGlyphs.coarse(pixels,w,x,y,boxW,boxH)<.64)continue;
                        double score=SkipGlyphs.fine(pixels,w,x,y,boxW,boxH,scratch);
                        if(score>best){best=score;bestX=x+boxW/2;bestY=cy;bestHeight=boxH;}
                    }
                }
            }
        }
        return bestHeight==0?miss("已确认广告字样、下箭头和右侧菜单，未匹配同行跳过两字",true)
            :new Detection(new BiliVisual.Result(bestX,bestY,bestHeight,
                "小程序广告：广告字样、下箭头、跳过两字及右侧三点圆环匹配",true,adX,adY),true);
    }

    // Thin translucent arrows lose contrast during downsampling. Require both arms,
    // a dark inner gap and a clear lower edge beside the two verified characters.
    private static boolean lightChevron(int[] p,int w,int cx,int cy,float unit){
        int delta=Math.max(2,Math.round(3*unit)),arm=Math.round(5*unit);
        for(int y=cy-delta;y<=cy+delta;y++)for(int x=cx-delta;x<=cx+delta;x++){
            int mid=y*w+x;
            if(white(p[mid-arm*w])>100||white(p[mid+3*w])>100||white(p[mid])<115)continue;
            int hits=0;
            for(int i=1;i<=arm;i++){
                int row=mid-i*w;
                if(Math.max(white(p[row-i]),white(p[row-i+w]))>=115
                    &&Math.max(white(p[row+i]),white(p[row+i+w]))>=115)hits++;
            }
            if(hits>=Math.max(3,arm-1))return true;
        }
        return false;
    }

    private static double strokeScore(int[] pixels,int w,int x,int y,int tw,int th,int start,int end){
        int sum=0,squares=0,on=0,ink=0,count=(end-start)*DISCLOSURE.length;
        for(int i=0;i<DISCLOSURE.length;i++)for(int j=start;j<end;j++){
            int sample=Math.max(0,white(pixels[(y+(2*i+1)*th/(2*DISCLOSURE.length))*w+x+(2*j+1)*tw/128])-125);
            sum+=sample;squares+=sample*sample;
            if((DISCLOSURE[i]&(1L<<j))!=0){on++;ink+=sample;}
        }
        double covariance=(double)ink*count-(double)sum*on;
        double variance=(double)squares*count-(double)sum*sum;
        return ink>=on*24&&covariance>0?covariance/Math.sqrt(variance*on*(count-on)):0;
    }

    private static int menuRow(int[] p,int w,int h){
        int left=Math.round(w*.766f),right=Math.round(w*.837f);
        int minGap=Math.max(2,Math.round(w*.010f)),maxGap=Math.round(w*.025f);
        int maxDot=Math.round(w*.023f);
        for(int y=Math.round(h*.045f);y<=h*.118;y++){
            int first=-1,second=-1;
            for(int x=left;x<right;){
                if(white(p[y*w+x])<175){x++;continue;}
                int start=x++;
                while(x<right&&white(p[y*w+x])>=175)x++;
                if(start==left||x==right||x-start>maxDot){first=second=-1;continue;}
                int dot=(start+x)/2,gap=dot-second;
                if(first>=0&&gap>=minGap&&gap<=maxGap&&second-first>=minGap&&second-first<=maxGap
                    &&Math.abs(gap-(second-first))<=w*.008){
                    int cy=ringRow(p,w,dot,y);
                    if(cy>=0)return cy;
                }
                first=second;second=dot;
            }
        }
        return -1;
    }

    private static int ringRow(int[] p,int w,int dot,int row){
        int slop=Math.max(2,Math.round(w*.004f)),minR=Math.round(w*.017f),maxR=Math.round(w*.026f);
        int left=Math.max(Math.round(w*.89f),dot+Math.round(w*.07f));
        int right=Math.min(Math.round(w*.95f),dot+Math.round(w*.13f));
        for(int cy=row-slop;cy<=row+slop;cy++)for(int cx=left;cx<=right;cx++){
            if(white(p[cy*w+cx])<175)continue;
            for(int r=minR;r<=maxR;r++){
                int matches=0;
                for(int i=0;i<RING_X.length;i++){
                    int gap=radial(p,w,cx,cy,i,(r*68+50)/100),rim=0;
                    for(int d=-1;d<=1;d++)rim=Math.max(rim,radial(p,w,cx,cy,i,r+d));
                    if(rim>=180&&rim-gap>=30)matches++;
                }
                if(matches>=6)return cy;
            }
        }
        return -1;
    }

    private static int radial(int[] pixels,int w,int x,int y,int axis,int r){
        int dx=RING_X[axis]*r,dy=RING_Y[axis]*r;
        return white(pixels[(y+Math.round(dy*.01f))*w+x+Math.round(dx*.01f)]);
    }

    private static int white(int color){return Math.min(color>>16&255,Math.min(color>>8&255,color&255));}
    private static Detection miss(String reason,boolean disclosure){
        return new Detection(new BiliVisual.Result(0,0,0,"小程序广告："+reason),disclosure);
    }
    private MiniProgramSkipVisual(){}
}
