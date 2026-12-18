package dev.local.qingtiao;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local recognition of the countdown banner displayed over the video. */
final class BiliPauseNotice {
    private static final Pattern COUNTDOWN=Pattern.compile("([0-9]{1,2})秒[后後][将將]展示[广廣]告");
    private static final int COLUMNS=12,ROWS=8,HALF=COLUMNS*ROWS/2;
    // Normalized luminance samples of adjacent characters in the countdown banner.
    private static final GlyphPair SHOW=new GlyphPair("4666654444434a998b3677754a99b74777774aaac8477b765abbb83469744998a739393958b88b248a23444333223222",.77);
    private static final GlyphPair AD=new GlyphPair("222622232612278b87288b7429222238493328221248898729221126988239222128336356222219aab4222222231232",.78);
    private static final GlyphPair CANCEL=new GlyphPair("3442223435334bba9a3889853cb95956abb739a78537b8983bb5c316a7885bc7c329a998229a4b6792c7223211123232",.80);
    private static final GlyphPair SECONDS_AFTER=new GlyphPair("2333311233433a47832977634c88791a99971b85671944323c849528aaa459257138825418781275bab5133111322221",.75);
    // Body strokes below the phonetic annotations. The tiny annotations vary with text scaling.
    private static final GlyphPair PINYIN_SECONDS=new GlyphPair("0221100011203a22710677615b78890977842e72720844414c403609bab467017218513507193045a9a4021300111111",.75);
    private static final GlyphPair PINYIN_SHOW=new GlyphPair("02222101110009899903777109899505443207acc3067c75088bb71629421777a5061926266857004a00111102000200",.77);
    private static final GlyphPair PINYIN_AD=new GlyphPair("021310031110077a76049b601700000538001600002abdb82500000399914300000441625100000498a1100000013330",.78);
    private static final String PINYIN_BUTTON="0131000000314aa6432643740cb2571234840aa683174ca80984b1014a973aa695144a87226514273747001000111112";
    private static final GlyphPair PINYIN_CANCEL=new GlyphPair(PINYIN_BUTTON,.80);
    // Smoothing reduces differences between similar endings (e.g. 取消 and 取法).
    private static final GlyphPair FILTERED_CANCEL=new GlyphPair(PINYIN_BUTTON,.88);

    // Normalized body strokes from the compact serif countdown on the short player.
    private static final GlyphPair SERIF_SECONDS=new GlyphPair("1011211000102743810468715a4ba60942326d88891aa9972e829709444169319228a592182a4062b9b2057210207321",.75);
    private static final GlyphPair SERIF_SHOW=new GlyphPair("0111110010101988911577711bab811232322abb816abba729ac83166761499b922956577596a353a613334127106411",.77);
    private static final GlyphPair SERIF_AD=new GlyphPair("102011011111048a530278211b654206cd921811111869441811104a99973611101587a16211110598b1400000035430",.78);
    private static final GlyphPair SERIF_CANCEL=new GlyphPair("1111111112115895211756553aaab63479a33aa864478aa72ba6b215a9975aa4b218988721992a658067116101114034",.80);

    static int cueOffset(CharSequence raw,boolean clicked){
        if(raw==null||raw.length()>44)return -1;
        Matcher countdown=COUNTDOWN.matcher(MatchPolicy.normalize(raw.toString()));
        if(countdown.find())return Math.max(0,3-Integer.parseInt(countdown.group(1)))*1000;
        return clicked&&playbackState(raw).known()?0:-1;
    }

    enum Playback {
        UNKNOWN, UNLABELLED, PLAYING, PAUSED;
        boolean known(){return this==PLAYING||this==PAUSED;}
    }
    private static Playback playbackState(CharSequence raw){
        if(raw==null||raw.length()>20)return Playback.UNKNOWN;
        String text=MatchPolicy.normalize(raw.toString()).toLowerCase(java.util.Locale.ROOT);
        switch(text){
            case "暂停":case "暫停":case "暂停播放":case "暫停播放":case "pause":
                return Playback.PLAYING;
            case "播放":case "继续播放":case "繼續播放":case "play":case "resume":
                return Playback.PAUSED;
            default:return Playback.UNKNOWN;
        }
    }
    static Playback playbackState(CharSequence text,CharSequence description){
        Playback word=playbackState(text),desc=playbackState(description);
        if(word.known()&&desc.known()&&word!=desc)return Playback.UNKNOWN;
        return word.known()?word:desc;
    }

    static final class Area {
        final double left,top,right,bottom;
        Area(double left,double top,double right,double bottom){
            this.left=left;this.top=top;this.right=right;this.bottom=bottom;
        }
        boolean contains(int w,int h,int x,int y){
            return x>=w*left&&x<=w*right&&containsRow(h,y);
        }
        boolean containsRow(int h,int y){return y>=h*top&&y<=h*bottom;}
    }
    private static final Area STANDARD=new Area(.265,.21,.438,.34);
    private static final Area STANDARD_BANNER_ROW=new Area(.265,.240,.438,.294);
    // A portrait video can extend well below the standard player or the bounds reported by the tree.
    private static final Area TALL_PLAYER=new Area(.265,.34,.438,.84);
    private static final Area NOTICE_BAND=new Area(.22,.185,.46,.84);

    static Area nearPlayerBottom(int w,int h,int left,int right,int bottom){
        int width=right-left;
        return new Area((left+width*.235)/w,(bottom-w*.17)/h,
            (left+width*.49)/w,(bottom-w*.023)/h);
    }
    static boolean targetPosition(int w,int h,int x,int y,Area area){
        return knownPosition(w,h,x,y,area)||NOTICE_BAND.contains(w,h,x,y);
    }
    private static boolean knownPosition(int w,int h,int x,int y,Area area){
        return STANDARD.contains(w,h,x,y)||area!=null&&area.contains(w,h,x,y);
    }
    static int[] nativePair(List<AdMatcher.Node> nodes,int w,int h,Area area){
        int button=-1,caption=-1;
        for(int i=0;i<nodes.size();i++){
            AdMatcher.Node candidate=nodes.get(i);
            int x=(candidate.left+candidate.right)/2,y=(candidate.top+candidate.bottom)/2;
            if(!nativeVisible(candidate)||!candidate.clickable||candidate.right-candidate.left>w*.16
                ||!targetPosition(w,h,x,y,area)
                ||!("取消".equals(MatchPolicy.normalize(candidate.text))||"取消".equals(MatchPolicy.normalize(candidate.desc))))continue;
            for(int j=0;j<nodes.size();j++){
                AdMatcher.Node label=nodes.get(j);
                if(i==j||!nativeVisible(label)||label.right>candidate.left+w*.025||candidate.left-label.right>w*.13
                    ||Math.abs((label.top+label.bottom)/2-y)>w*.028
                    ||!(COUNTDOWN.matcher(MatchPolicy.normalize(label.text)).matches()
                        ||COUNTDOWN.matcher(MatchPolicy.normalize(label.desc)).matches()))continue;
                if(button>=0&&button!=i)return null;
                button=i;caption=j;
            }
        }
        return button<0?null:new int[]{caption,button};
    }
    private static boolean nativeVisible(AdMatcher.Node n){
        return n.visible&&n.enabled&&!n.password&&!n.editable&&!n.checkable&&!n.scrollable
            &&n.right>n.left&&n.bottom>n.top;
    }
    static boolean playerButtonBounds(int w,int h,int left,int top,int right,int bottom){
        return playerButtonBounds(w,h,left,top,right,bottom,null);
    }
    static boolean playerButtonBounds(int w,int h,int left,int top,int right,int bottom,Area area){
        double playerBottom=area==null?h*.31:Math.max(h*.31,Math.min(h*.88,h*area.bottom+w*.023));
        return w>0&&h>=w*1.4&&h<=w*3.0&&left>=0&&right<=w&&top>=h*.07&&bottom<=playerBottom
            &&right-left>=w*.025&&right-left<=w*.19&&bottom-top>=w*.025&&bottom-top<=w*.19;
    }
    static boolean playerSurfaceBounds(int w,int h,int left,int top,int right,int bottom){
        return w>0&&h>=w*1.4&&h<=w*3.0&&left>=0&&right<=w&&right-left>=w*.70
            &&top>=0&&top<=h*.13&&bottom>=h*.24&&bottom<=h*.88;
    }
    static boolean renderer(String type){
        return type!=null&&(type.endsWith("SurfaceView")||type.endsWith("TextureView"));
    }
    static boolean playerSurfaceClick(String type,int w,int h,int left,int top,int right,int bottom,Area area){
        if(!playerSurfaceBounds(w,h,left,top,right,bottom))return false;
        if(renderer(type))return true;
        if(area==null||!("android.view.View".equals(type)||"android.view.ViewGroup".equals(type)
            ||"android.widget.FrameLayout".equals(type)))return false;
        return Math.abs(bottom-(h*area.bottom+w*.023))<=w*.04;
    }

    static Playback readPlayback(List<AdMatcher.Node> nodes,int w,int h,Area area){
        Playback state=Playback.UNKNOWN;
        for(AdMatcher.Node node:nodes){
            if(!nativeVisible(node)||!node.clickable||!playerButtonBounds(w,h,node.left,node.top,node.right,node.bottom,area))continue;
            Playback current=playbackState(node.text,node.desc);
            if(!current.known())continue;
            if(state.known()&&state!=current)return Playback.UNKNOWN;
            state=current;
        }
        return state;
    }

    static int treeCueOffset(List<AdMatcher.Node> nodes,int w,int h){
        for(AdMatcher.Node n:nodes){
            if(!n.visible||!n.enabled||n.left<0||n.left>w*.19||n.right>w*.52||n.top<h*.19||n.bottom>h*.84
                ||n.bottom-n.top>h*.07)continue;
            int offset=Math.max(cueOffset(n.text,false),cueOffset(n.desc,false));
            if(offset>=0)return offset;
        }
        return -1;
    }

    static BiliVisual.Result detect(int[] pixels,int w,int h){
        return detect(pixels,w,h,null);
    }
    static BiliVisual.Result detect(int[] pixels,int w,int h,Area area){
        BiliVisual.Result result=analyze(pixels,w,h,area);
        return result.found()?result:null;
    }
    static BiliVisual.Result analyze(int[] pixels,int w,int h,Area area){
        return analyze(pixels,w,h,area,false);
    }
    static BiliVisual.Result analyze(int[] pixels,int w,int h,Area area,boolean pauseProbe){
        if(pixels==null||w<240||h<w*1.4||h>w*3.0||pixels.length!=(long)w*h)return miss("画面尺寸不适用");
        SampleRegion region=sampleRegion(w,h,area,pauseProbe);
        return analyzeRegion(pixels,w,region.top*w,w,h,area,pauseProbe,region);
    }

    static final class SampleRegion {
        final int top,width,height;
        SampleRegion(int top,int width,int height){this.top=top;this.width=width;this.height=height;}
    }

    static SampleRegion previewRegion(int w,int h,Area area){return sampleRegion(w,h,area,false);}
    static SampleRegion previewRegion(int w,int h,Area area,boolean adaptive){return sampleRegion(w,h,area,adaptive);}

    static BiliVisual.Result analyzePreview(int[] pixels,int w,int h,Area area,SampleRegion region){
        return analyzePreview(pixels,w,h,area,region,false);
    }
    static BiliVisual.Result analyzePreview(int[] pixels,int w,int h,Area area,SampleRegion region,boolean adaptive){
        return analyzeRegion(pixels,region.width,0,w,h,area,adaptive,region);
    }

    static Area confirmationArea(int w,int h,BiliVisual.Result first){
        // The preceding frame fixed the row. Leave room for the whole glyph and small position changes.
        int dx=Math.max(Math.round(w*.052f),first.size*2),dy=Math.max(Math.round(w*.032f),first.size);
        return new Area(Math.max(0,first.x-dx)/(double)w,Math.max(0,first.y-dy)/(double)h,
            Math.min(w,first.x+dx)/(double)w,Math.min(h,first.y+dy)/(double)h);
    }

    static SampleRegion confirmationRegion(int w,int h,Area area){
        int padding=Math.max(3,Math.round(w*.012f));
        int top=Math.max(0,(int)Math.floor(h*area.top)-padding);
        int bottom=Math.min(h,(int)Math.ceil(h*area.bottom)+padding);
        int width=Math.min(w,(int)Math.ceil(w*area.right)+1);
        return new SampleRegion(top,width,bottom-top);
    }

    static BiliVisual.Result analyzeConfirmation(int[] pixels,int w,int h,Area area,SampleRegion region){
        Search search=readRegion(pixels,region.width,0,w,h,null,region);
        BiliVisual.Result hit=search.countdownFromInk(area,null,false);
        if(hit==null)hit=search.countdownIn(area);
        return hit==null?miss("当前行未再次确认完整广告倒计时和取消按钮"):hit;
    }

    private static SampleRegion sampleRegion(int w,int h,Area area,boolean pauseProbe){
        Area bounds=pauseProbe?NOTICE_BAND:STANDARD;
        double bottom=area==null?TALL_PLAYER.bottom:Math.max(TALL_PLAYER.bottom,area.bottom);
        double right=area==null?bounds.right:Math.max(bounds.right,area.right);
        int rows=Math.min(h,(int)Math.ceil(h*bottom)+1),columns=Math.min(w,(int)Math.ceil(w*right)+1);
        int firstY=Math.max(0,(int)(h*(area==null?bounds.top:Math.min(bounds.top,area.top))));
        return new SampleRegion(firstY,columns,rows-firstY);
    }

    private static BiliVisual.Result analyzeRegion(int[] pixels,int stride,int offset,int w,int h,Area area,
                                                   boolean pauseProbe,SampleRegion region){
        Search search=readRegion(pixels,stride,offset,w,h,area,region);
        // Most banners are in a narrow row above the player's bottom edge. Require all words in this fast pass.
        Area firstPass=area==null?STANDARD_BANNER_ROW:area;
        // Keep the same detector order as the focused second frame. Search the rest
        // of the image only when the expected player row did not resolve the notice.
        BiliVisual.Result hit=search.countdownFromInk(NOTICE_BAND,pauseProbe?firstPass:null,false);
        if(hit==null&&pauseProbe)hit=search.countdownIn(firstPass);
        if(hit==null&&pauseProbe)hit=search.countdownFromInk(NOTICE_BAND,firstPass,true);
        if(hit==null)hit=search.find(STANDARD,false,false);
        if(hit==null&&area!=null)hit=search.find(area,false,false);
        if(hit==null)hit=search.find(TALL_PLAYER,true,false);
        if(hit==null&&pauseProbe)hit=search.adaptiveOutsideFirstPass(firstPass);
        if(hit!=null)return hit;
        String reason=search.cancelMatches==0?"未匹配取消字形":search.captionMatches==0
            ?"取消候选附近未匹配展示广告":"未确认秒后字样";
        if(pauseProbe)reason+="（字形命中次数：取消="+search.cancelMatches+"，广告="+search.adMatches
            +"，同排展示="+search.captionMatches+"；秒后="+(search.captionMatches==0?"未进入核对":"未匹配")+"）";
        if(pauseProbe&&search.matchedWords>0)reason+="；同排字形："+(search.matchedWords==1?"读到广告，未确认展示":
            search.matchedWords==2?"读到展示广告，未确认秒后":"读到倒计时，未确认同排取消");
        return miss(reason);
    }

    private static Search readRegion(int[] pixels,int stride,int offset,int w,int h,Area area,SampleRegion region){
        byte[] light=new byte[region.width*region.height];
        for(int y=0;y<region.height;y++)for(int x=0;x<region.width;x++){
            int c=pixels[offset+y*stride+x];
            light[y*region.width+x]=(byte)(((c>>16&255)*77+(c>>8&255)*150+(c&255)*29)>>8);
        }
        return new Search(light,region.width,region.top,w,h,area);
    }

    private static final class Search {
        private static final int MAX_CANCEL_BOXES=16;
        // The caption and button can be rendered at different widths or use different tracking.
        private static final float[][] CAPTION_SCALES={
            {1f,1f},{.91f,.91f},{.82f,.82f},{1.08f,1.08f},{.80f,.96f},{1.10f,.88f},{1.05f,.96f},{1.08f,1f}
        };
        final byte[] light;
        final int stride,firstY,w,h;
        final Area player;
        int cancelMatches,adMatches,captionMatches,matchedWords;
        private Search softRow;
        private CancelBox exactCandidate;
        private boolean[] captionRows;

        // A countdown spans several characters. Index rows with repeated light strokes
        // once instead of testing every font size against blank video and margins.
        private boolean possibleRow(int center){
            if(captionRows==null){
                int rows=light.length/stride;
                captionRows=new boolean[rows];
                int step=Math.max(1,w/360),margin=Math.max(4,w/55);
                int previous=-margin-1;
                for(int row=0;row<rows;row++){
                    int base=row*stride,first=-1,count=0;
                    for(int x=step;x<stride;x++){
                        if((light[base+x]&255)-(light[base+x-step]&255)<22)continue;
                        if(first<0)first=x;
                        if(++count>=12&&x-first>=w/7){
                            if(row-previous<=margin)
                                java.util.Arrays.fill(captionRows,Math.max(0,previous-margin),Math.min(rows,row+margin+1),true);
                            previous=row;
                            break;
                        }
                        x+=step-1;
                    }
                }
            }
            return center>=firstY&&center-firstY<captionRows.length&&captionRows[center-firstY];
        }
        private CaptionSamples[][] filteredSizes;
        private static final int[] WIDTH_ADJUSTMENTS={0,-2,2};
        private static final float[] HEIGHT_RATIOS={.53f,.45f,.62f};
        Search(byte[] light,int stride,int firstY,int w,int h,Area player){
            this.light=light;this.stride=stride;this.firstY=firstY;this.w=w;this.h=h;this.player=player;
        }
        // In 告 the lower edge of 口 is a short horizontal stroke with a darker
        // interior above it. Use its endpoints to locate the caption before
        // searching for the button, which may overlap bright video subtitles.
        BiliVisual.Result countdownFromInk(Area target,Area preferred,boolean remaining){
            int minWidth=Math.max(12,Math.round(w*.041f)),maxWidth=Math.round(w*.071f);
            int minRun=Math.max(3,minWidth/6),maxRun=maxWidth/3+2;
            int left=Math.max(1,(int)(w*target.left)-maxWidth*2);
            int right=Math.min(stride-1,(int)Math.ceil(w*target.right)-minWidth/2);
            int endRow=firstY+light.length/stride;
            int top=Math.max(firstY+maxRun,(int)(h*target.top));
            int bottom=Math.min(endRow-maxRun,(int)(h*target.bottom)+maxRun);
            CaptionSamples[] sizes=new CaptionSamples[maxWidth-minWidth+1];
            int below=Math.max(2,Math.round(w*.005f))*stride;
            for(int y=top;y<bottom;y++){
                int base=(y-firstY)*stride;
                if(preferred!=null&&preferred.containsRow(h,y-Math.round(w*.014f))==remaining)continue;
                int start=left;
                for(int x=left;x<=right;x++){
                    // The bottom edge of 告 can be white over a light translucent
                    // banner, or dim while the overlay fades in. Measure the edge.
                    if((light[base+x]&255)-(light[base+x+below]&255)>=28)continue;
                    int run=x-start,mid=(x+start)/2;
                    start=x+1;
                    if(run<minRun||run>maxRun)continue;
                    int depth=Math.max(2,run/3);
                    int middle=base+mid;
                    int ink=light[middle]&255;
                    if(ink-(light[middle-depth*stride]&255)<28
                        ||ink-(light[middle+depth*stride]&255)<28)continue;
                    for(int width=minWidth;width<=maxWidth;width++){
                        if(run*5<width||run*3>width+3)continue;
                        int i=width-minWidth;
                        if(sizes[i]==null)sizes[i]=new CaptionSamples(stride,width,Math.round(width*.53f),null);
                        CaptionSamples size=sizes[i];
                        int ax=mid-Math.round(width*.78f),ay=y-Math.round(width*.44f);
                        int ad=wordNear(PINYIN_AD,size,ax,ay,1,1);
                        BiliVisual.Result hit=finishCountdown(target,size,ad,PINYIN_SHOW,PINYIN_SECONDS,PINYIN_CANCEL);
                        if(hit!=null)return hit;
                        int serifAd=wordNear(SERIF_AD,size,ax,ay,1,1);
                        hit=finishCountdown(target,size,serifAd,SERIF_SHOW,SERIF_SECONDS,SERIF_CANCEL);
                        if(hit==null&&(ad>=0||serifAd>=0))hit=filteredCountdown(target,mid,y,width);
                        if(hit!=null)return hit;
                    }
                }
            }
            return null;
        }

        // Point samples can miss thin strokes after Android resizes a screenshot. Only smooth the
        // candidate text row, and reuse its storage when checking other anchors in the same frame.
        private BiliVisual.Result filteredCountdown(Area target,int mid,int baseline,int width){
            prepareFilteredRow(baseline);
            if(filteredSizes==null)filteredSizes=new CaptionSamples[Math.round(w*.071f)+3][];
            for(int delta:WIDTH_ADJUSTMENTS){
                int glyphWidth=width+delta;
                CaptionSamples[] shapes=filteredSizes[glyphWidth];
                if(shapes==null){
                    shapes=new CaptionSamples[HEIGHT_RATIOS.length];
                    for(int i=0;i<shapes.length;i++)
                        shapes[i]=new CaptionSamples(stride,glyphWidth,Math.round(glyphWidth*HEIGHT_RATIOS[i]),null);
                    filteredSizes[glyphWidth]=shapes;
                }
                for(CaptionSamples size:shapes){
                    int height=size.height;
                    int ax=mid-Math.round(glyphWidth*.78f),ay=baseline-Math.round(height*.82f);
                    int ad=softRow.wordNear(SERIF_AD,size,ax,ay,2,2);
                    BiliVisual.Result result=softRow.finishCountdown(target,size,ad,SERIF_SHOW,SERIF_SECONDS,SERIF_CANCEL);
                    if(result!=null)return result;
                    ad=softRow.wordNear(PINYIN_AD,size,ax,ay,2,2);
                    result=softRow.finishCountdown(target,size,ad,PINYIN_SHOW,PINYIN_SECONDS,FILTERED_CANCEL);
                    if(result!=null)return result;
                }
            }
            return null;
        }

        private void prepareFilteredRow(int baseline){
            int rows=light.length/stride,depth=Math.round(w*.047f);
            int top=Math.max(firstY,baseline-depth),bottom=Math.min(firstY+rows,baseline+depth/2+2);
            if(softRow==null||softRow.firstY>top||softRow.firstY+softRow.light.length/stride<bottom){
                int height=Math.min(rows,depth*2+6);
                int origin=Math.max(firstY,Math.min(top-2,firstY+rows-height));
                byte[] soft=softRow==null?new byte[stride*height]:softRow.light;
                for(int row=0;row<height;row++){
                    int center=(origin-firstY+row)*stride;
                    int above=Math.max(0,center-stride),below=Math.min(light.length-stride,center+stride);
                    for(int x=1;x<stride-1;x++){
                        int a=above+x,b=center+x,c=below+x;
                        soft[row*stride+x]=(byte)(((light[a-1]&255)+(light[a]&255)+(light[a+1]&255)
                            +(light[b-1]&255)+(light[b]&255)+(light[b+1]&255)
                            +(light[c-1]&255)+(light[c]&255)+(light[c+1]&255))/9);
                    }
                }
                softRow=new Search(soft,stride,origin,w,h,player);
            }
        }

        private BiliVisual.Result finishCountdown(Area target,CaptionSamples size,int ad,
                                               GlyphPair showGlyph,GlyphPair secondsGlyph,GlyphPair cancelGlyph){
            int width=size.width;
            if(ad<0)return null;
            matchedWords=Math.max(matchedWords,1);
            int adX=ad%stride,adY=firstY+ad/stride;
            int tolerance=Math.max(2,width/9);
            int show=wordNear(showGlyph,size,adX-width,adY,tolerance,2);
            if(show<0)return null;
            matchedWords=Math.max(matchedWords,2);
            if(wordNear(secondsGlyph,size,show%stride-Math.round(width*1.5f),
                firstY+show/stride,tolerance,2)<0)return null;
            matchedWords=3;
            int cancel=wordNear(cancelGlyph,size,adX+Math.round(width*1.52f),adY,
                Math.max(tolerance+1,Math.round(w*.025f)),2);
            if(cancel<0)return null;
            int cx=cancel%stride+width/2,cy=firstY+cancel/stride+size.height/2;
            if(target.contains(w,h,cx,cy))return adaptiveResult(cx,cy,size.height,ad+size.height/2*stride+width/2);
            return null;
        }

        private int wordNear(GlyphPair glyph,CaptionSamples size,int left,int top,int dx,int dy){
            int bottom=Math.min(light.length/stride-size.height,top-firstY+dy);
            int right=Math.min(stride-size.width,left+dx);
            for(int row=Math.max(0,top-firstY-dy);row<=bottom;row++){
                for(int x=Math.max(0,left-dx);x<=right;x++){
                    int index=row*stride+x;
                    if(glyph.adaptiveCaptionMatch(light,index,size.offsets))return index;
                }
            }
            return -1;
        }
        BiliVisual.Result countdownIn(Area area){
            BiliVisual.Result hit=find(area,false,true);
            if(hit==null)hit=adaptive(area,null);
            // A single-pixel match in the dense pass can fall between the coarser
            // adaptive probes. Recheck its caption once with independent alignment.
            if(hit==null&&exactCandidate!=null){
                CancelBox box=exactCandidate;
                int label=adaptiveCaption(box);
                if(label>=0)return adaptiveResult(box.x,box.y,box.height,label);
            }
            return hit;
        }
        BiliVisual.Result find(Area area,boolean fallback,boolean needSeconds){
            int minY=Math.max(firstY,(int)(h*area.top)),maxY=(int)(h*area.bottom);
            int minX=(int)(w*area.left),maxX=(int)(w*area.right);
            int standardLeft=(int)Math.ceil(w*STANDARD.left),standardRight=(int)(w*STANDARD.right);
            int playerLeft=player==null?0:(int)Math.ceil(w*player.left),playerRight=player==null?0:(int)(w*player.right);
            int min=(int)(w*.055),max=(int)(w*.068);
            for(int tw=min;tw<=max;tw++){
                int adOffset=Math.round(tw*1.49f),showOffset=Math.round(tw*2.49f);
                int secondsOffset=Math.round(tw*3.94f);
                int glyphHeight=Math.round(tw*.51f);
                for(int th=glyphHeight-1;th<=glyphHeight+1;th++){
                    int[] samples=sampleOffsets(stride,tw,th);
                    int sizeStep=Math.max(1,Math.round(tw*.06f));
                    CaptionSamples[] captions={new CaptionSamples(stride,tw,th,samples),
                        new CaptionSamples(stride,tw-sizeStep,th,null),new CaptionSamples(stride,tw+sizeStep,th,null)};
                    for(int y=minY;y+th<=maxY;y++){
                        int centerY=y+th/2,base=(y-firstY)*stride;
                        if(!possibleRow(centerY))continue;
                        boolean skipStandard=!needSeconds&&(fallback||area==player)&&STANDARD.containsRow(h,centerY);
                        boolean skipPlayer=fallback&&player!=null&&player.containsRow(h,centerY);
                        for(int x=Math.max(showOffset+1,minX);x+tw<=maxX;x++){
                            int centerX=x+tw/2;
                            if(skipStandard&&centerX>=standardLeft&&centerX<=standardRight
                                ||skipPlayer&&centerX>=playerLeft&&centerX<=playerRight)continue;
                            int above=light[base+centerX]&255,below=light[base+(th-1)*stride+centerX]&255;
                            int gap=light[base+th/2*stride+x-tw/5]&255;
                            boolean dark=Math.max(above,Math.max(below,gap))<95;
                            int ink=Math.max(125,(above+below+gap)/3+21);
                            if(!CANCEL.hasInk(light,base+x,samples,ink)||!CANCEL.matches(light,base+x,samples))continue;
                            cancelMatches++;
                            int before=adMatches;
                            int adX=exactCaption(base,x,samples,adOffset,showOffset,secondsOffset,needSeconds||fallback||!dark);
                            if(adX>=0)return new BiliVisual.Result(centerX,centerY,th,fallback
                                ?"在长播放器区域确认「秒后」「展示广告」和「取消」":dark
                                ?"视频内「展示广告」提示和独立「取消」字样匹配":"视频内按局部对比确认「秒后」「展示广告」和「取消」",
                                true,adX+tw/2,centerY);
                            int label=nearbyCaption(x,centerY,captions,false);
                            if(label>=0)return new BiliVisual.Result(centerX,centerY,th,
                                "视频内同一行确认「秒后」「展示广告」和「取消」",true,label%stride,label/stride+firstY);
                            if(needSeconds&&adMatches>before&&exactCandidate==null)
                                exactCandidate=new CancelBox(centerX,centerY,tw,th,1);
                        }
                    }
                }
            }
            return null;
        }

        private int exactCaption(int base,int x,int[] samples,int adOffset,int showOffset,int secondsOffset,boolean needSeconds){
            for(int offset=-1;offset<=1;offset++){
                int adX=x-adOffset+offset,showX=x-showOffset+offset;
                if(!AD.matches(light,base+adX,samples))continue;
                adMatches++;
                if(!SHOW.matches(light,base+showX,samples))continue;
                captionMatches++;
                int secondsX=x-secondsOffset+offset;
                if(!needSeconds||secondsX>=0&&SECONDS_AFTER.matches(light,base+secondsX,samples))return adX;
            }
            return -1;
        }

        private int nearbyCaption(int x,int centerY,CaptionSamples[] captions,boolean localContrast){
            // Keep all three pieces on the same line, even when the label and button use different text sizes.
            for(CaptionSamples caption:captions){
                int width=caption.width,height=caption.height;
                int top=centerY-height/2,rowTolerance=Math.max(1,Math.round(height*(localContrast?.20f:.13f)));
                int spacing=localContrast?Math.max(caption.spacing,Math.round(width*.10f)):caption.spacing;
                for(int row=Math.max(firstY,top-rowTolerance);row<=top+rowTolerance&&row-firstY+height<=light.length/stride;row++){
                    int base=(row-firstY)*stride;
                    int left=Math.max(width,x-Math.round(width*(localContrast?2.35f:1.80f)));
                    int right=x-Math.round(width*(localContrast?1.12f:1.22f));
                    for(int adX=left;adX<=right;adX++){
                        if(!AD.captionMatch(light,base+adX,caption.offsets,localContrast))continue;
                        adMatches++;
                        for(int join=-spacing;join<=spacing;join++){
                            int showX=adX-width+join;
                            if(showX<0||!SHOW.captionMatch(light,base+showX,caption.offsets,localContrast))continue;
                            captionMatches++;
                            if(secondsBefore(showX,row,caption,localContrast))return base+height/2*stride+adX+width/2;
                        }
                    }
                }
            }
            return -1;
        }

        private boolean secondsBefore(int showX,int row,CaptionSamples caption,boolean localContrast){
            int spacing=localContrast?Math.max(caption.spacing,Math.round(caption.width*.16f)):caption.spacing;
            int alignment=localContrast?Math.max(1,caption.height/12):0;
            int top=Math.max(firstY,row-alignment),bottom=Math.min(row+alignment,firstY+light.length/stride-caption.height);
            for(int y=top;y<=bottom;y++){
                int base=(y-firstY)*stride;
                for(int gap=-spacing;gap<=spacing;gap++){
                    int x=showX-caption.secondsGap+gap;
                    if(x>=0&&SECONDS_AFTER.captionMatch(light,base+x,caption.offsets,localContrast))return true;
                }
            }
            return false;
        }

        private BiliVisual.Result adaptiveOutsideFirstPass(Area firstPass){
            Area preferred=player==null?STANDARD:player;
            BiliVisual.Result hit=preferred==firstPass?null:adaptive(preferred,null);
            return hit!=null?hit:adaptive(NOTICE_BAND,preferred);
        }

        private BiliVisual.Result adaptive(Area area,Area checked){
            int minX=(int)(w*area.left),maxX=(int)(w*area.right);
            int minY=Math.max(firstY,(int)(h*area.top)),maxY=(int)(h*area.bottom);
            int checkedLeft=checked==null?0:(int)(w*checked.left),checkedRight=checked==null?0:(int)(w*checked.right);
            int checkedTop=checked==null?0:(int)(h*checked.top),checkedBottom=checked==null?0:(int)(h*checked.bottom);
            List<CancelBox> candidates=new ArrayList<>(MAX_CANCEL_BOXES);
            int minWidth=(int)(w*.044),maxWidth=(int)(w*.075);
            for(int tw=minWidth;tw<=maxWidth;tw+=2){
                for(int th=Math.round(tw*.47f);th<=Math.round(tw*.56f);th+=2){
                    int[] offsets=sampleOffsets(stride,tw,th);
                    CaptionSamples[] captions={new CaptionSamples(stride,tw,th,offsets),
                        new CaptionSamples(stride,Math.round(tw*.91f),Math.round(th*.91f),null),
                        new CaptionSamples(stride,Math.round(tw*.82f),Math.round(th*.82f),null),
                        new CaptionSamples(stride,Math.round(tw*1.08f),Math.round(th*1.08f),null)};
                    for(int y=minY;y+th<=maxY;y+=2){
                        if(!possibleRow(y+th/2))continue;
                        int base=(y-firstY)*stride;
                        for(int x=minX;x+tw<=maxX;x+=2){
                            if(checked!=null&&x-1>=checkedLeft&&x+tw+1<=checkedRight
                                &&y-1>=checkedTop&&y+th+1<=checkedBottom)continue;
                            if(!CANCEL.contrast(light,base+x,offsets))continue;
                            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                                int left=x+dx,top=y+dy;
                                int at=base+dy*stride+left;
                                if(left<minX||left+tw>maxX||top<minY||top+th>maxY
                                    ||!CANCEL.contrast(light,at,offsets))continue;
                                double quality=CANCEL.score(light,at,offsets,.74*.74,51);
                                if(quality==0)continue;
                                cancelMatches++;
                                int label=nearbyCaption(left,top+th/2,captions,true);
                                if(label>=0)return adaptiveResult(left+tw/2,top+th/2,th,label);
                                rankCancel(candidates,left+tw/2,top+th/2,tw,th,quality);
                            }
                        }
                    }
                }
            }
            candidates.sort((a,b)->Double.compare(b.quality,a.quality));
            for(CancelBox cancel:candidates){
                int label=adaptiveCaption(cancel);
                if(label>=0)return adaptiveResult(cancel.x,cancel.y,cancel.height,label);
            }
            return null;
        }
        private BiliVisual.Result adaptiveResult(int x,int y,int height,int label){
            return new BiliVisual.Result(x,y,height,"同一行确认「秒后」「展示广告」和「取消」",
                true,label%stride,label/stride+firstY);
        }

        private static void rankCancel(List<CancelBox> candidates,int x,int y,int width,int height,double quality){
            int weakest=-1;
            for(int i=0;i<candidates.size();i++){
                CancelBox previous=candidates.get(i);
                if(Math.abs(previous.x-x)<=width/7&&Math.abs(previous.y-y)<=height/4){
                    if(quality>previous.quality)candidates.set(i,new CancelBox(x,y,width,height,quality));
                    return;
                }
                if(weakest<0||previous.quality<candidates.get(weakest).quality)weakest=i;
            }
            if(candidates.size()<MAX_CANCEL_BOXES)candidates.add(new CancelBox(x,y,width,height,quality));
            else if(quality>candidates.get(weakest).quality)candidates.set(weakest,new CancelBox(x,y,width,height,quality));
        }

        private int adaptiveCaption(CancelBox cancel){
            CaptionSamples[] scale=new CaptionSamples[CAPTION_SCALES.length];
            for(int i=0;i<scale.length;i++)scale[i]=new CaptionSamples(stride,
                Math.round(cancel.width*CAPTION_SCALES[i][0]),Math.round(cancel.height*CAPTION_SCALES[i][1]),null);
            // In recorded player frames, the same-size 「展示」 strokes need extra vertical room
            // to separate the text from high-contrast scenery behind the translucent banner.
            CaptionSamples[] showScales=java.util.Arrays.copyOf(scale,scale.length+2);
            int wideShow=Math.round(cancel.width*1.08f);
            showScales[scale.length]=new CaptionSamples(stride,cancel.width,Math.round(cancel.width*.64f),null);
            showScales[scale.length+1]=new CaptionSamples(stride,wideShow,Math.round(wideShow*.64f),null);
            int right=cancel.x-cancel.width/2;
            for(CaptionSamples ad:scale){
                int top=cancel.y-ad.height/2,radius=Math.max(2,ad.height/5);
                for(int y=Math.max(firstY,top-radius);y<=top+radius&&y-firstY+ad.height<=light.length/stride;y++){
                    int base=(y-firstY)*stride;
                    for(int x=Math.max(ad.width,right-Math.round(ad.width*2.35f));x<=right-ad.width;x++){
                        if(!AD.adaptiveCaptionMatch(light,base+x,ad.offsets))continue;
                        adMatches++;
                        int centerY=y+ad.height/2;
                        Word show=wordBefore(SHOW,showScales,x,centerY,0,ad.width/4);
                        if(show==null)show=splitShow(showScales,x,centerY,ad.width);
                        if(show==null)continue;
                        captionMatches++;
                        if(wordBefore(SECONDS_AFTER,scale,show.left,show.centerY,show.width*45/100,show.width/4)!=null)
                            return (centerY-firstY)*stride+x+ad.width/2;
                    }
                }
            }
            return -1;
        }

        // With small fonts the two glyphs can snap to different baselines. Keep both
        // individual thresholds and require 秒后, 广告 and 取消 on this same row.
        private Word splitShow(CaptionSamples[] sizes,int right,int centerY,int width){
            for(CaptionSamples size:sizes){
                int radius=Math.max(2,size.height/5),expected=right-size.width;
                int top=Math.max(firstY,centerY-size.height/2-radius);
                int bottom=Math.min(firstY+light.length/stride-size.height,centerY-size.height/2+radius);
                int left=Math.max(0,expected-width/6),end=Math.min(stride-size.width,expected+width/8);
                for(int y=top;y<=bottom;y++)for(int x=left;x<=end;x++){
                    if(!SHOW.halfMatches(light,(y-firstY)*stride+x,size.offsets,1))continue;
                    int shift=Math.max(1,width/12);
                    for(int row=Math.max(top,y-radius);row<=Math.min(bottom,y+radius);row++)
                        for(int col=Math.max(left,x-shift);col<=Math.min(end,x+shift);col++)
                            if(SHOW.halfMatches(light,(row-firstY)*stride+col,size.offsets,0))
                                return new Word(col,centerY,right-col);
                }
            }
            return null;
        }

        // Align neighboring words independently, keeping their order and the space for 「将」.
        private Word wordBefore(GlyphPair glyph,CaptionSamples[] scales,int right,int centerY,int gap,int slop){
            Word best=null;
            double quality=0;
            for(CaptionSamples size:scales){
                int expected=right-gap-size.width,top=centerY-size.height/2,radius=Math.max(1,size.height/6);
                for(int y=Math.max(firstY,top-radius);y<=top+radius&&y-firstY+size.height<=light.length/stride;y++){
                    int base=(y-firstY)*stride;
                    for(int x=Math.max(0,expected-slop);x<=Math.min(expected+slop,right-size.width+size.width/8);x++){
                        double score=glyph.adaptiveCaptionScore(light,base+x,size.offsets);
                        if(score>quality){best=new Word(x,y+size.height/2,size.width);quality=score;}
                    }
                }
            }
            return best;
        }
    }

    private static final class CancelBox {
        final int x,y,width,height;
        final double quality;
        CancelBox(int x,int y,int width,int height,double quality){
            this.x=x;this.y=y;this.width=width;this.height=height;this.quality=quality;
        }
    }
    private static final class Word {
        final int left,centerY,width;
        Word(int left,int centerY,int width){this.left=left;this.centerY=centerY;this.width=width;}
    }

    private static final class CaptionSamples {
        final int width,height,spacing,secondsGap;
        final int[] offsets;
        CaptionSamples(int stride,int width,int height,int[] offsets){
            this.width=width;
            this.height=height;
            spacing=Math.max(1,Math.round(width*.055f));
            secondsGap=Math.round(width*1.45f);
            this.offsets=offsets==null?sampleOffsets(stride,width,height):offsets;
        }
    }

    private static BiliVisual.Result miss(String reason){return new BiliVisual.Result(0,0,0,"视频左下角："+reason);}
    private static int sourceIndex(int i){
        int part=i/HALF,local=i%HALF;
        return local/(COLUMNS/2)*COLUMNS+part*(COLUMNS/2)+local%(COLUMNS/2);
    }
    private static int[] sampleOffsets(int stride,int width,int height){
        int[] samples=new int[COLUMNS*ROWS];
        for(int i=0;i<samples.length;i++){
            int pos=sourceIndex(i);
            samples[i]=(2*(pos/COLUMNS)+1)*height/(2*ROWS)*stride+(2*(pos%COLUMNS)+1)*width/(2*COLUMNS);
        }
        return samples;
    }
    private static final class GlyphPair {
        final int[] values=new int[COLUMNS*ROWS],sums=new int[2],variances=new int[2];
        final int[] strokes,brightSamples,darkSamples;
        final double thresholdSquared;
        GlyphPair(String hex,double threshold){
            thresholdSquared=threshold*threshold;
            for(int i=0;i<values.length;i++){
                int part=i/HALF,value=Character.digit(hex.charAt(sourceIndex(i)),16)*17;
                values[i]=value;
                sums[part]+=value;
                variances[part]+=value*value*HALF;
            }
            for(int i=0;i<2;i++)variances[i]-=sums[i]*sums[i];
            strokes=java.util.stream.IntStream.range(0,values.length).filter(i->values[i]>=185).toArray();
            brightSamples=new int[8];darkSamples=new int[8];
            for(int part=0;part<2;part++){
                Integer[] rank=java.util.stream.IntStream.range(part*HALF,(part+1)*HALF).boxed().toArray(Integer[]::new);
                java.util.Arrays.sort(rank,java.util.Comparator.comparingInt(i->values[i]));
                for(int i=0;i<4;i++){
                    darkSamples[part*4+i]=rank[i];
                    brightSamples[part*4+i]=rank[HALF-1-i];
                }
            }
        }
        boolean hasInk(byte[] pixels,int base,int[] offsets,int limit){
            int hits=0;
            for(int i:strokes)if((pixels[base+offsets[i]]&255)>=limit&&++hits>=3)return true;
            return false;
        }
        boolean matches(byte[] pixels,int base,int[] offsets){
            return matchesSquared(pixels,base,offsets,thresholdSquared,85);
        }
        boolean adaptiveCaptionMatch(byte[] pixels,int base,int[] offsets){
            return adaptiveCaptionScore(pixels,base,offsets)>0;
        }
        boolean captionMatch(byte[] pixels,int base,int[] offsets,boolean localContrast){
            return localContrast?adaptiveCaptionMatch(pixels,base,offsets):matches(pixels,base,offsets);
        }
        double adaptiveCaptionScore(byte[] pixels,int base,int[] offsets){
            return contrast(pixels,base,offsets)?score(pixels,base,offsets,thresholdSquared,51):0;
        }
        boolean contrast(byte[] pixels,int base,int[] offsets){
            for(int part=0;part<2;part++){
                int difference=0;
                for(int i=part*4;i<(part+1)*4;i++)
                    difference+=(pixels[base+offsets[brightSamples[i]]]&255)-(pixels[base+offsets[darkSamples[i]]]&255);
                if(difference<32)return false;
            }
            return true;
        }
        private boolean matchesSquared(byte[] pixels,int base,int[] offsets,double threshold,int minimumVariance){
            return score(pixels,base,offsets,threshold,minimumVariance)>0;
        }
        private double score(byte[] pixels,int base,int[] offsets,double threshold,int minimumVariance){
            double first=partScore(pixels,base,offsets,0,minimumVariance);
            if(first<threshold)return 0;
            double second=partScore(pixels,base,offsets,1,minimumVariance);
            return second<threshold?0:Math.min(first,second);
        }
        boolean halfMatches(byte[] pixels,int base,int[] offsets,int part){
            return partScore(pixels,base,offsets,part,51)>=thresholdSquared;
        }
        private double partScore(byte[] pixels,int base,int[] offsets,int part,int minimumVariance){
            int sum=0,squares=0,cross=0;
            for(int i=part*HALF;i<(part+1)*HALF;i++){
                int value=pixels[base+offsets[i]]&255;
                sum+=value;squares+=value*value;cross+=value*values[i];
            }
            int variance=squares*HALF-sum*sum,covariance=cross*HALF-sum*sums[part];
            if(variance<minimumVariance*HALF*HALF||covariance<=0)return 0;
            return (double)covariance*covariance/((double)variance*variances[part]);
        }
    }

    private BiliPauseNotice(){}
}
