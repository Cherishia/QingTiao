package dev.local.qingtiao;

/** Pairs an explicit on-screen ad label with a distinct corner skip control. */
final class CornerSplashVisual {
    private static final int COLUMNS=16,ROWS=8,PER_CHAR=COLUMNS*ROWS/2;
    // Only two-character UI lettering, without app logos or ad creative.
    private static final Template CAPSULE_WORD=new Template(.78,.056,.975,.128,35,18,
        "9fb0ada2afb4a59ea2afa09e9dafab9eb2cfd0bcc8ccbba8a3cbb5afadccc7a5"+
        "b1ced4d0d5cfd6aea5b3b7c8c8dad4afabccd2b8d5d2caa2b7d6b2c7b0c2bb9f"+
        "b4cdd7cfdbd3d7afa1ccb1b1b7c3b99db5d1ccc1cbc8c1b2a2d1b3a5bdd5b59f"+
        "beded8d0bcc2cdc2b7d8cfc2cecdbfabadb0aebca3acc0acaeabb1c1c2c2c1ae");
    private static final Template UPGRADE_AD=new Template(.48,.033,.62,.073,33,18,
        "5d595c656b5b5a5a595b605e6a5c5a5c5e696e859e746f645875947b9e746d64"+
        "6aa1969298918f7561979794b48e88726b9a685d5d5d5d5c719f8890ac8c8680"+
        "6d9a645a5b5b5b5b67828a8b8e8b87757599615b5b5b5b5a5c919d8b8b91a073"+
        "8f905d5b5b5b5b5a5c919076777c9f728d725a5a5b5b5b5a5c8d9e8d8c8e9e6f");
    private static final Template RING_WORD=new Template(.80,.035,.975,.103,37,17,
        "c4cbccc1cbd0c9c4c5d0c1bec0d2c5c2c1d8d9d4d4d6d3c7c1dacccccde2d0c3"+
        "c0d7dcd8dcd4e1c5c1cac9d4d1e5d2c4becfdcbfd8d6d8bacbddc3d4c0d8c4c1"+
        "bfd5dbd5e2d5e2c6bbd8c1c7c5dac4c1c0d6d7c5d8ccd0c5bcdac1bcd2dfc2c1"+
        "c6e0e5d7d3cad9d1cce3d9cedad7ccc5c6d0c8d2c4c4d9c8cdc7d0d8d8d8d7c7");
    private static final Template FOOTER_AD=new Template(.866,.954,.983,.992,24,14,
        "534d52605a504f4f546358645a4d5352586872979767665a689d83a787766853"+
        "8bab959e9e948e7591a48fbfa18a7d55918754525254546aa2958db3a08f8e66"+
        "91874e514f4e505b749c9fa2a19e885aa0804c515051504f73a8807d7c988951"+
        "b6664f524e4f4f4f72ae8d8a84ab904f8351504e514e4e52648d7b7875897351");

    private static final class Template {
        final double left,top,right,bottom,aspect,scale;
        final int[] values=new int[COLUMNS*ROWS],sums=new int[2],variances=new int[2];
        Template(double left,double top,double right,double bottom,int width,int height,String hex){
            this.left=left;this.top=top;this.right=right;this.bottom=bottom;
            aspect=width/(double)height;
            scale=height/575.0;
            for(int i=0;i<values.length;i++){
                int part=i/PER_CHAR,source=column(i)+row(i)*COLUMNS;
                int value=Integer.parseInt(hex.substring(source*2,source*2+2),16);
                values[i]=value;
                sums[part]+=value;
                variances[part]+=PER_CHAR*value*value;
            }
            for(int part=0;part<2;part++)variances[part]-=sums[part]*sums[part];
        }
        double score(int[] pixels,int base,int[] offsets,double required,boolean eitherPolarity){
            double worst=1;
            int polarity=1;
            for(int part=0;part<2;part++){
                int sum=0,squares=0,cross=0;
                for(int i=part*PER_CHAR;i<(part+1)*PER_CHAR;i++){
                    int value=SecondsSuffix.light(pixels[base+offsets[i]]);
                    sum+=value;
                    squares+=value*value;
                    cross+=value*values[i];
                }
                int variance=PER_CHAR*squares-sum*sum,covariance=PER_CHAR*cross-sum*sums[part];
                double denominator=(double)variance*variances[part];
                if(part==0&&eitherPolarity&&covariance<0)polarity=-1;
                covariance*=polarity;
                if(variance<85*PER_CHAR*PER_CHAR||covariance<=0||covariance*(double)covariance<required*denominator)return -1;
                worst=Math.min(worst,covariance/Math.sqrt(denominator));
            }
            return worst;
        }
    }
    private static int column(int index){return index/PER_CHAR*(COLUMNS/2)+index%(COLUMNS/2);}
    private static int row(int index){return index%PER_CHAR/(COLUMNS/2);}
    private static final class Word {
        final int x,y,width,height;
        Word(int x,int y,int width,int height){this.x=x;this.y=y;this.width=width;this.height=height;}
        int centerX(){return x+width/2;}
        int centerY(){return y+height/2;}
    }

    static BiliVisual.Result detect(int[] p,int w,int h){
        if(p==null||w<240||h<w*1.4||h>w*3||p.length!=(long)w*h)return none();
        Word ad=find(p,w,h,UPGRADE_AD,.76);
        if(ad!=null&&goldOnDark(p,w,h,ad)){
            Word skip=find(p,w,h,CAPSULE_WORD,.80);
            if(skip!=null&&countdownCapsule(p,w,h,skip))return hit(skip,ad,"顶部「广告」字样及右上「跳过」数字胶囊");
        }
        ad=find(p,w,h,FOOTER_AD,.77);
        if(ad!=null){
            Word skip=find(p,w,h,RING_WORD,.72);
            if(skip!=null&&ring(p,w,h,skip))return hit(skip,ad,"底部「广告」字样及右上进度圆环「跳过」");
        }
        return none();
    }

    static BiliVisual.Result detectNearLabel(int[] p,int w,int h,CanvasSkipVisual.LabelHint hint){
        if(p==null||w<240||h<w*1.4||h>w*3||p.length!=(long)w*h||hint==null)return none();
        CanvasSkipVisual.LabelHint window=hint.project(w,h);
        int padding=Math.max(1,w/160);
        Word word=find(p,w,h,CAPSULE_WORD,.77,Math.max(0,window.left-padding),Math.max(0,window.top-padding),
            Math.min(w,window.right+padding),Math.min(h,window.bottom+padding),true);
        if(word==null||!window.contains(word.centerX(),word.centerY()))
            return new BiliVisual.Result(0,0,0,"跳过标签范围内未确认两字画面");
        return new BiliVisual.Result(word.centerX(),word.centerY(),word.height,
            "全屏广告容器内的原生跳过标签与局部画面两字均匹配；需同窗口两帧确认",true);
    }

    private static Word find(int[] p,int w,int h,Template template,double minimum){
        return find(p,w,h,template,minimum,(int)(w*template.left),(int)(h*template.top),(int)(w*template.right),(int)(h*template.bottom),false);
    }
    private static Word find(int[] p,int w,int h,Template template,double minimum,int left,int top,int right,int bottom,boolean eitherPolarity){
        int referenceHeight=Math.max(7,(int)Math.round(w*template.scale));
        int heightRange=Math.max(2,referenceHeight/6);
        Word best=null;
        double bestScore=minimum;
        int[] offsets=new int[COLUMNS*ROWS];
        double required=minimum*minimum;
        for(int th=referenceHeight-heightRange;th<=referenceHeight+heightRange;th++){
            int expectedWidth=(int)Math.round(th*template.aspect);
            for(int tw=expectedWidth-1;tw<=expectedWidth+1;tw++){
                for(int i=0;i<offsets.length;i++)
                    offsets[i]=(2*row(i)+1)*th/(2*ROWS)*w+(2*column(i)+1)*tw/(2*COLUMNS);
                for(int y=top;y+th<=bottom;y++)for(int x=left;x+tw<=right;x++){
                    double score=template.score(p,y*w+x,offsets,required,eitherPolarity);
                    if(score<0)continue;
                    if(best!=null&&(Math.abs(best.centerX()-x-tw/2)>w*.030
                        ||Math.abs(best.centerY()-y-th/2)>h*.012))return null;
                    if(best==null||score>bestScore){
                        best=new Word(x,y,tw,th);
                        bestScore=score;
                    }
                }
            }
        }
        return best;
    }

    private static boolean goldOnDark(int[] p,int w,int h,Word word){
        if(!FooterSkipVisual.capsuleAt(p,w,h,word.centerX(),word.centerY(),Math.round(word.height*.76f)))return false;
        int colored=0;
        for(int y=word.y;y<word.y+word.height;y++)for(int x=word.x;x<word.x+word.width;x++){
            int c=p[y*w+x],red=c>>16&255,green=c>>8&255,blue=c&255;
            if(red>=145&&green>=105&&red-blue>=22)colored++;
        }
        return colored>=word.width*word.height*.08;
    }

    private static boolean countdownCapsule(int[] p,int w,int h,Word skip){
        int th=skip.height,left=skip.x+skip.width+1,right=Math.min(w,left+(int)(th*1.20));
        if(right<=left||!FooterSkipVisual.capsuleAt(p,w,h,skip.centerX(),skip.centerY(),th)
            ||!FooterSkipVisual.capsuleAt(p,w,h,(left+right)/2,skip.centerY(),th))return false;
        int digits=0;
        for(FooterSkipVisual.Box ink:FooterSkipVisual.components(p,w,left,skip.y,right,skip.y+th,185)){
            if(ink.h()<th*.36||ink.count<th*th*.025)continue;
            if(ink.l<=left||ink.r>=right||ink.w()>th*.75||ink.h()>th*.97||++digits>1)return false;
        }
        return digits==1;
    }

    private static boolean ring(int[] p,int w,int h,Word word){
        for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++)for(int r=128;r<=174;r+=7){
            if(CircularSkipVisual.ring(p,w,h,word.centerX()+x*word.height*.08,
                word.centerY()+y*word.height*.08,word.height*r/100.0)>=0)return true;
        }
        return false;
    }

    private static BiliVisual.Result hit(Word skip,Word ad,String detail){
        return new BiliVisual.Result(skip.centerX(),skip.centerY(),skip.height,
            detail+"均匹配；需同窗口两帧确认",true,ad.centerX(),ad.centerY());
    }
    private static BiliVisual.Result none(){return new BiliVisual.Result(0,0,0,"未确认独立广告字样及右上跳过控件");}
    private CornerSplashVisual(){}
}
