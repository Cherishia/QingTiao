package dev.local.qingtiao;

import java.util.List;

/** Recognizes the independent tab and ad controls of the lower WebView banner. */
final class WebAnchorVisual {
    static final String WIKI="wiki.fgo.app";
    private static final int[][] RING_POINTS={{-1,0},{1,0},{0,-1},{0,1},{-1,-1},{-1,1},{1,-1},{1,1}};

    static boolean context(String pkg,List<AdMatcher.Node> nodes,int w,int h){
        if(!WIKI.equals(pkg)||nodes.size()>=1000||AdMatcher.sensitive(nodes))return false;
        for(AdMatcher.Node n:nodes)if(n.visible&&!n.password&&!n.editable&&"android.webkit.WebView".equals(n.className)
            &&n.left<=w*.08&&n.right>=w*.92&&n.top<h*.45&&n.bottom>=h*.92)return true;
        return false;
    }

    static int cropTop(int h){return (int)(h*.78);}
    static boolean targetPosition(int w,int h,int x,int y){
        return overlayPosition(w,h,x,y)||x>=w*.054&&x<=w*.086&&y>=h*.81&&y<=h*.94;
    }

    static boolean discardLeaf(AdMatcher.Node n,int children){
        return children==0&&!n.visible&&!n.password&&!n.editable&&!n.checkable&&!n.clickable;
    }

    static boolean overlayPosition(int w,int h,int x,int y){
        return x>=w*.89&&x<=w*.95&&y>=h*.10&&y<=h*.175;
    }

    // Two 16x16 masks for 关闭. Only search next to a hollow cyan AdChoices triangle.
    private static final int[] CLOSE={0x80c08,0x7f980c18,0x7fb00630,0x440417f8,0x44043ffe,0x5fe400c0,0x5fe400c0,0x470401c0,0x47843fff,0x44c425e2,0xc46401c0,0x447c03e0,0x46140730,0x47840e1c,0x7804380f,0x38042003};
    static BiliVisual.Result overlay(int[] header,int w,int h){
        if(w<240||h<w*1.4||h>w*3L||header==null||header.length<w*(h/5))return miss();
        Pixels p=new Pixels(header,w,h/5);
        int r=Math.round(w*.014f),f=Math.max(1,Math.round(w*.0025f));
        for(int y=h*8/100;y<h*15/100;y++)for(int x=w*95/100;x<w*98/100;x++){
            if(!p.cyan(x,y)||!p.near(x,y-r,f,true,false)||!p.near(x,y+r,f,true,false)
                ||!p.near(x+2*r,y,f,true,false)||!p.near(x+r,y-r/2,f,true,false)
                ||!p.near(x+r,y+r/2,f,true,false)||!p.surface(x+r+r/3,y,false))continue;
            int dx=Math.round(w*.042f),dy=Math.round(w*.04f),slop=Math.round(w*.006f);
            for(int cy=y+dy-slop;cy<=y+dy+slop;cy++)for(int cx=x-dx-slop;cx<=x-dx+slop;cx++){
                if(!overlayPosition(w,h,cx,cy)||!p.surface(cx,cy-r*2,false)||!p.surface(cx,cy+r*2,false))continue;
                if(closeGlyph(p,cx,cy,r,0)&&closeGlyph(p,cx,cy,r,16))
                    return new BiliVisual.Result(cx,cy,r*2,"网页插屏：广告三角标识及关闭两字",true,x,y);
            }
        }
        return miss();
    }

    private static boolean closeGlyph(Pixels p,int cx,int cy,int r,int start){
        int ink=0,blank=0,hits=0,clear=0;
        for(int i=0;i<16;i++)for(int j=start;j<start+16;j++){
            int x=cx-2*r+(2*j+1)*r/16,y=cy-r+(2*i+1)*r/16;
            if((CLOSE[i]&(1<<j))!=0){ink++;if(p.arrow(x,y,false))hits++;}
            else {blank++;if(p.surface(x,y,false))clear++;}
        }
        return hits*100>=ink*58&&clear*100>=blank*58;
    }

    static boolean footerClose(List<AdMatcher.Node> nodes,int w,int h){
        for(AdMatcher.Node n:nodes)if(n.visible&&n.enabled&&n.clickable&&!n.scrollable&&!n.password&&!n.editable&&!n.checkable
            &&"close_button".equals(n.id)&&n.left>=0&&n.right<=w*.085&&n.right-n.left>=w*.024
            &&n.top>=h*.96&&n.bottom>=h*.989&&n.bottom<=h&&n.bottom-n.top>=w*.025&&n.bottom-n.top<=w*.070)return true;
        return false;
    }

    static BiliVisual.Result detect(int[] strip,int w,int h){
        return detect(strip,w,h,false);
    }

    static BiliVisual.Result detect(int[] strip,int w,int h,boolean footer){
        return detect(strip,w,h,footer,!footer);
    }
    static BiliVisual.Result detectEither(int[] strip,int w,int h){
        return detect(strip,w,h,true,true);
    }
    private static BiliVisual.Result detect(int[] strip,int w,int h,boolean checkFooter,boolean checkInfo){
        int top=cropTop(h);
        if(w<240||h<w*1.4||h>w*3.0||strip==null||strip.length!=(long)w*(h-top))return miss();
        Pixels p=new Pixels(strip,w,h-top);
        int min=(int)Math.ceil(w*.061),max=(int)(w*.079);
        for(int tip=(int)Math.ceil(h*.823)-top;tip<(int)(h*.94)-top;tip++){
            int leftTab=(int)(w*.04),rightTab=(int)(w*.105);
            boolean darkTheme=p.surface(leftTab,tip,true)&&p.surface(rightTab,tip,true);
            if(!darkTheme&&(!p.surface(leftTab,tip,false)||!p.surface(rightTab,tip,false)))continue;
            for(int x=min;x<=max;x++){
                if(!p.arrow(x,tip,darkTheme)||!chevron(p,x,tip,darkTheme))continue;
                int edge=bannerEdge(p,tip,darkTheme);
                if(edge<0)continue;
                int disclosure=checkFooter?footerControls(p,edge,darkTheme):-1;
                boolean footer=disclosure>=0;
                if(!footer&&checkInfo)disclosure=adControls(p,edge,darkTheme);
                if(disclosure>=0){
                    int tapY=tip-Math.max(2,Math.round(w*.007f))+top;
                    return new BiliVisual.Result(x,tapY,Math.round(w*.030f),
                        footer?"网页底部广告：已匹配收起标签及下方广告三角标记与关闭图形"
                            :"网页底部广告：已匹配收起标签、向下箭头及广告信息菜单",
                        true,disclosure%w,disclosure/w+top);
                }
            }
        }
        return miss();
    }

    private static int footerControls(Pixels p,int edge,boolean darkTheme){
        int w=p.width,h=p.height;
        int arm=Math.round(w*.010f),fuzz=Math.max(1,Math.round(w*.002f));
        for(int y=Math.max(edge+Math.round(w*.065f),h-Math.round(w*.031f));y<=h-Math.round(w*.020f);y++){
            for(int x=Math.round(w*.032f);x<=Math.round(w*.045f);x++){
                if(!p.cyan(x,y)||!p.surface(x,y-arm,darkTheme)||!p.surface(x,y+arm,darkTheme)
                    ||!p.surface(x-arm,y,darkTheme)||!p.surface(x+arm,y,darkTheme))continue;
                if(!p.near(x-arm,y-arm,fuzz,true,darkTheme)||!p.near(x+arm,y-arm,fuzz,true,darkTheme)
                    ||!p.near(x-arm,y+arm,fuzz,true,darkTheme)||!p.near(x+arm,y+arm,fuzz,true,darkTheme))continue;
                int triangle=footerTriangle(p,x,y,darkTheme);
                if(triangle>=0)return triangle;
            }
        }
        return -1;
    }
    private static int footerTriangle(Pixels p,int closeX,int closeY,boolean darkTheme){
        int w=p.width,r=Math.round(w*.016f),fuzz=Math.max(1,Math.round(w*.003f));
        int left=closeX+Math.round(w*.042f),right=left+Math.round(w*.033f);
        for(int y=closeY-fuzz;y<=closeY+fuzz;y++){
            if(p.near(left,y,fuzz,true,darkTheme)&&p.near(left,y-r,fuzz,true,darkTheme)
                &&p.near(left,y+r,fuzz,true,darkTheme)&&p.near(right,y,fuzz,true,darkTheme)
                &&p.near((left+right)/2,y-r/2,fuzz,true,darkTheme)
                &&p.near((left+right)/2,y+r/2,fuzz,true,darkTheme))return y*w+left;
        }
        return -1;
    }

    private static boolean chevron(Pixels p,int x,int tip,boolean darkTheme){
        int w=p.width,arm=Math.round(w*.015f),rise=Math.round(w*.014f);
        int fuzz=Math.max(1,Math.round(w*.002f));
        if(!p.surface(x,tip-rise,darkTheme)||!p.surface(x,tip+rise,darkTheme)
            ||!p.surface(x-arm-fuzz*2,tip-rise/2,darkTheme)||!p.surface(x+arm+fuzz*2,tip-rise/2,darkTheme))return false;
        int left=0,right=0;
        for(int i=1;i<=5;i++){
            int dx=Math.round(arm*i/5f),y=tip-Math.round(rise*i/5f);
            if(p.near(x-dx,y,fuzz,false,darkTheme))left++;
            if(p.near(x+dx,y,fuzz,false,darkTheme))right++;
        }
        return left>=4&&right>=4;
    }

    private static int bannerEdge(Pixels p,int tip,boolean darkTheme){
        int w=p.width,gap=Math.max(2,Math.round(w*.005f));
        for(int y=tip+Math.round(w*.013f);y<=tip+Math.round(w*.041f);y++){
            int banner=0,transition=0;
            for(int i=2;i<=9;i++){
                int x=w*i/10;
                if(!p.surface(x,y+gap,darkTheme))continue;
                banner++;
                if(!p.surface(x,y-gap,darkTheme))transition++;
            }
            if(banner>=7&&transition>=4)return y;
        }
        return -1;
    }

    private static int adControls(Pixels p,int edge,boolean darkTheme){
        int w=p.width;
        for(boolean left:new boolean[]{false,true}){
            int firstX=(int)(w*(left?.013:.927)),lastX=(int)(w*(left?.031:.958));
            int firstY=left?Math.max(edge+Math.round(w*.045f),p.height-Math.round(w*.094f)):edge+Math.round(w*.018f);
            int lastY=left?p.height-Math.round(w*.036f):Math.min(p.height-1,edge+Math.round(w*.070f));
            for(int y=firstY;y<=lastY;y++)for(int x=firstX;x<=lastX;x++){
                if(!p.near(x,y,1,true,darkTheme)||!infoRing(p,x,y,darkTheme))continue;
                int menuX=left?x:x+Math.round(w*.037f),menuY=left?y+Math.round(w*.037f):y;
                int range=Math.max(1,Math.round(w*.003f));
                for(int dy=-range;dy<=range;dy++)for(int dx=-range;dx<=range;dx++)
                    if(dots(p,menuX+dx,menuY+dy,darkTheme))return y*w+x;
            }
        }
        return -1;
    }

    private static boolean infoRing(Pixels p,int x,int y,boolean darkTheme){
        int r=Math.round(p.width*.013f),diag=Math.round(r*.70f),fuzz=Math.max(1,Math.round(p.width*.003f));
        int hits=0;
        for(int[] direction:RING_POINTS){
            int distance=direction[0]!=0&&direction[1]!=0?diag:r;
            if(p.near(x+direction[0]*distance,y+direction[1]*distance,fuzz,true,darkTheme))hits++;
        }
        return hits>=6&&p.surface(x-r/2,y,darkTheme)&&p.surface(x+r/2,y,darkTheme);
    }

    private static boolean dots(Pixels p,int x,int centerY,boolean darkTheme){
        int spacing=Math.max(2,Math.round(p.width*.009f));
        int fuzz=Math.max(1,Math.round(p.width*.003f));
        return p.near(x,centerY-spacing,fuzz,true,darkTheme)&&p.near(x,centerY,fuzz,true,darkTheme)
            &&p.near(x,centerY+spacing,fuzz,true,darkTheme)&&p.surface(x+spacing,centerY,darkTheme)&&p.surface(x-spacing,centerY,darkTheme);
    }

    private static BiliVisual.Result miss(){return new BiliVisual.Result(0,0,0,"网页底部广告：收起标签或广告信息菜单未匹配");}

    private static final class Pixels {
        final int[] colors;final int width,height;
        Pixels(int[] colors,int width,int height){this.colors=colors;this.width=width;this.height=height;}
        boolean surface(int x,int y,boolean darkTheme){return neutral(x,y,darkTheme?60:218,darkTheme);}
        boolean arrow(int x,int y,boolean darkTheme){return neutral(x,y,darkTheme?125:172,!darkTheme);}
        private boolean neutral(int x,int y,int level,boolean dark){
            int c=color(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
            if(dark&&(Math.abs(r-g)>18||Math.abs(g-b)>18))return false;
            return dark?Math.max(r,Math.max(g,b))<=level:Math.min(r,Math.min(g,b))>=level;
        }
        boolean cyan(int x,int y){int c=color(x,y),r=c>>16&255,g=c>>8&255,b=c&255;return g-r>=28&&b-r>=28&&b>=g-30;}
        boolean near(int x,int y,int range,boolean tint,boolean darkTheme){
            for(int dy=-range;dy<=range;dy++)for(int dx=-range;dx<=range;dx++)
                if(tint?cyan(x+dx,y+dy):arrow(x+dx,y+dy,darkTheme))return true;
            return false;
        }
        private int color(int x,int y){return x>=0&&x<width&&y>=0&&y<height?colors[y*width+x]:0x0000ff;}
    }
    private WebAnchorVisual(){}
}
