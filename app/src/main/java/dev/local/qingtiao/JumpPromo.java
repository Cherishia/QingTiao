package dev.local.qingtiao;

import java.util.List;
import java.util.regex.Pattern;

/** The login-prize sheet has a distinct opt-out separate from its confirmation and any update dialog. */
final class JumpPromo {
    static final String OWNER="com.vgjump.jump";
    private static final Pattern CAPTION=Pattern.compile("连续登[录陆][0-9]{1,2}天[，,]?\\+[0-9]{1,2}抽奖券");
    private static final int COLUMNS=24,ROWS=10;
    // Normalized luminance of the two UI labels only.
    private static final float[] DISMISS=reference(
        "0111111333310041001133304dddd86accb5347281bbcac012491118aa803572a155878000b7102955803bcad1658a8107aaa12cbbb115a6509989814b28684a77a3637283549e702228126c77b5638283898c520028002904a06cdcd38899b2001400140340133351031240000000000000000000000000");
    private static final float[] PRIZE=reference(
        "9efcbfffeaebbffffcf8fbef5dfa9ffe57d5349ff4e5d3ef164324bf7585b68f8452539f4b5988ae82ba44efcb86bbcf484988ac86b47efe7516257e071110affbd7ffffe4af94ef4c5a99ac4431447e3514314e5c5a89affe53beffed3fc5ef3c1111ad827d239fc3aa67ff8d8ccacd6bffdaaf8af88dff");
    private static final float[] PRIZE_DARK=invert(PRIZE);

    static boolean caption(CharSequence value){
        return value!=null&&value.length()<=35&&CAPTION.matcher(MatchPolicy.normalize(value.toString())).matches();
    }
    static boolean visibleCaption(List<AdMatcher.Node> nodes,int w,int h){
        for(AdMatcher.Node n:nodes)if(n.visible&&n.left<w*.20&&n.top>=h*.40&&n.bottom<=h*.69
            &&(caption(n.text)||caption(n.desc)))return true;
        return false;
    }
    static boolean targetPosition(int w,int h,int x,int y){
        return x>=w*.14&&x<=w*.25&&y>=h*.90&&y<=h*.97;
    }

    static BiliVisual.Result detect(int[] p,int w,int h){
        if(p==null||w<240||h<w*1.4||h>w*3||p.length!=(long)w*h)return null;
        int handle=sheetHandle(p,w,h);
        if(handle<0)return null;
        int start=-1,end=-1;
        for(int y=(int)(h*.885);y<h*.986;y++){
            if(buttonsAt(p,w,y)){
                if(start<0)start=y;
                end=y;
            } else if(start>=0){
                if(end-start>=w*.10)break;
                start=end=-1;
            }
        }
        if(start<0||end-start<w*.10||end-start>w*.19)return null;
        int x=Math.round(w*.197f),y=(start+end)/2;
        if(!targetPosition(w,h,x,y)||!word(p,w,x,y,w*.158f,w*.0435f,DISMISS,.78))return null;
        float[] titleTemplate=(p[handle*w+w/3]&255)<100?PRIZE_DARK:PRIZE;
        for(int titleX=(int)(w*.45);titleX<=w*.51;titleX+=Math.max(1,w/250)){
            for(int titleY=handle+(int)(w*.067);titleY<=handle+w*.093;titleY+=Math.max(1,w/250)){
                if(word(p,w,titleX,titleY,w*.141f,w*.047f,titleTemplate,.76))
                    return new BiliVisual.Result(x,y,end-start,"Jump 连续登录抽奖弹层：已确认「不再出现」按钮",true,titleX,titleY);
            }
        }
        return null;
    }
    private static int sheetHandle(int[] p,int w,int h){
        for(int y=(int)(h*.45);y<h*.52;y++){
            int row=y*w,center=p[row+w/2]&255,left=p[row+w/3]&255,right=p[row+w*2/3]&255;
            boolean lightSheet=center>=214&&center<=245&&left>248&&right>248;
            boolean darkSheet=left>=12&&left<=55&&Math.abs(left-right)<=8&&center>=Math.max(left,right)+12&&center<=85;
            if((lightSheet||darkSheet)&&Math.abs((p[row+w*9/20]&255)-center)<=8
                &&Math.abs((p[row+w*11/20]&255)-center)<=8)return y;
        }
        return -1;
    }
    private static boolean buttonsAt(int[] p,int w,int y){
        int row=y*w;
        return dark(p[row+(int)(w*.081)])&&dark(p[row+(int)(w*.29)])
            &&red(p[row+(int)(w*.43)])&&red(p[row+(int)(w*.88)]);
    }
    private static boolean dark(int pixel){return Math.max(pixel>>16&255,Math.max(pixel>>8&255,pixel&255))<70;}
    private static boolean red(int pixel){
        int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
        return r>=200&&r-g>=105&&r-b>=95;
    }
    private static boolean word(int[] p,int w,int x,int y,float nominalWidth,float nominalHeight,float[] template,double limit){
        int slop=Math.max(2,Math.round(w*.006f));
        for(float scale:new float[]{1f,.92f,1.08f}){
            int width=Math.round(nominalWidth*scale),height=Math.round(nominalHeight*scale);
            for(int dy=-slop;dy<=slop;dy++)for(int dx=-slop;dx<=slop;dx++)
                if(SplashVisual.score(p,w,x-width/2+dx,y-height/2+dy,width,height,template,COLUMNS,ROWS)>=limit)return true;
        }
        return false;
    }
    private static float[] reference(String hex){
        float[] values=new float[COLUMNS*ROWS];
        for(int i=0;i<values.length;i++)values[i]=Character.digit(hex.charAt(i),16)*17;
        return values;
    }
    private static float[] invert(float[] template){
        float[] inverted=template.clone();
        for(int i=0;i<inverted.length;i++)inverted[i]=255-inverted[i];
        return inverted;
    }
    private JumpPromo(){}
}
