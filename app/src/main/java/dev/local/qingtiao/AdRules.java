package dev.local.qingtiao;

import java.util.*;
import java.util.regex.Pattern;
import dev.local.qingtiao.AdMatcher.Node;

/** Immutable after parsing. No scripts, user regexes, coordinates, or parent clicks. */
final class AdRules {
    static final String KEY="ad_rules_v1";
    static final int LIMIT=32768;
    private static final Pattern PACKAGE=Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z][a-zA-Z0-9_]*)+");
    private static final Pattern ID=Pattern.compile("(?:[A-Za-z0-9_.]+:id/)?[a-zA-Z_][a-zA-Z0-9_.-]*");
    private static final Pattern AD_BUTTON=Pattern.compile("(?:[a-z0-9]+_)*(?:ad|ads|advert|splash_ad|interstitial_ad)_(?:close|skip|dismiss)(?:_btn|_button|_view|_icon|_tv)?|(?:btn_|iv_|tv_)?(?:close|skip|dismiss)_(?:ad|ads|advert)");
    private final Map<String,List<Rule>> byApp=new HashMap<>();
    int count;
    static final class Hit {
        final int index,marker;
        final Rule rule;
        Hit(int i,int m,Rule r){index=i;marker=m;rule=r;}
        String source(){return rule==null?"通用广告按钮":"自定义广告规则 #"+rule.number;}
        boolean current(Node n,Node evidence,int w,int h,boolean launch,boolean browse){
            if(!button(n,w,h))return false;
            if(rule==null)return (launch||browse)&&automatic(n,w,h,validMarker(evidence,w,h)&&evidence.evidence());
            return rule.active(launch,browse)&&rule.matches(n)&&validMarker(evidence,w,h)&&has(evidence,rule.when);
        }
    }
    private static final class Rule {
        final String scope,text,id,when;
        final int number;
        Rule(Map<String,String> obj,int number){
            this.number=number;
            scope=obj.getOrDefault("scope","both");
            text=obj.getOrDefault("text","");
            id=obj.getOrDefault("id","");
            when=obj.getOrDefault("when","");
            if(!scope.equals("startup")&&!scope.equals("browsing")&&!scope.equals("both"))fail("scope 请填 startup、browsing 或 both");
            if(when.isEmpty()||when.equals(text))fail("when 须填写另一个可见的广告标志或弹窗标题");
            if(!id.isEmpty()&&!ID.matcher(id).matches())fail("控件 id 格式不对");
            if(text.isEmpty()? !adId(id) : !dismiss(text))fail("请填关闭或跳过类文字，无文字时须指定广告关闭或跳过 ID");
        }
        boolean active(boolean launch,boolean browse){
            return (launch&&!scope.equals("browsing"))||(browse&&!scope.equals("startup"));
        }
        boolean matches(Node n){
            if(!id.isEmpty()&&!id.equals(n.id)&&!(id.indexOf('/')<0&&n.id!=null&&n.id.endsWith(":id/"+id)))return false;
            return text.isEmpty()?empty(n.text)&&empty(n.desc):has(n,text);
        }
    }
    private static boolean empty(String v){return v==null||v.trim().isEmpty();}
    private static boolean has(Node n,String v){return v.equals(n.text)||v.equals(n.desc);}
    private static boolean explicit(String value){
        if(value==null||value.isEmpty()||value.length()>32)return false;
        String s=MatchPolicy.normalize(value);
        return MatchPolicy.explicitAdSkip(s)||s.equals("关闭广告")||s.equals("關閉廣告")||s.equals("关闭推广")
            ||s.equals("關閉推廣")||s.equals("收起广告")||s.equals("收起廣告")||s.equalsIgnoreCase("closead")
            ||s.equalsIgnoreCase("dismissad")||s.equalsIgnoreCase("skipads")||s.equalsIgnoreCase("closeads");
    }
    private static boolean dismiss(String s){
        return s!=null&&s.length()<=32&&(explicit(s)||AdMatcher.closeText(s)||MatchPolicy.isSkipText(s)||"close".equalsIgnoreCase(s)
            ||"dismiss".equalsIgnoreCase(s)||"不再显示".equals(s)||"不再顯示".equals(s)
            ||"不再出现".equals(s)||"不再出現".equals(s)||"不再提醒".equals(s)||"暂不".equals(s)||"稍后再说".equals(s));
    }
    private static boolean adId(String id){
        if(id==null||id.length()>160)return false;
        return AD_BUTTON.matcher(id.substring(id.lastIndexOf('/')+1).toLowerCase(Locale.ROOT)).matches();
    }
    private static boolean validMarker(Node n,int w,int h){
        return n!=null&&n.visible&&!n.editable&&!n.password&&!n.checkable&&n.left>=0&&n.top>=0&&n.right<=w&&n.bottom<=h
            &&n.left<n.right&&n.top<n.bottom;
    }
    private static boolean button(Node n,int w,int h){
        return n.clickable&&n.enabled&&!n.scrollable&&validMarker(n,w,h)&&n.right-n.left<=w*.49&&n.bottom-n.top<=h*.12
            &&(empty(n.text)||dismiss(n.text))&&(empty(n.desc)||dismiss(n.desc));
    }
    private static boolean automatic(Node n,int w,int h,boolean evidence){
        if(n.right-n.left>w*.32||n.bottom-n.top>h*.09||n.id!=null&&n.id.endsWith("dismiss-button"))return false;
        boolean edge=n.left>=w*.60||n.right<=w*.40;
        if(!edge||n.bottom>h*.32&&n.top<h*.68)return false;
        return explicit(n.text)||explicit(n.desc)||evidence&&adId(n.id);
    }
    private static boolean inList(List<Node> nodes,Node node){
        for(int d=0,i=node.parent;i>0&&i<nodes.size()&&d<24;d++){
            Node parent=nodes.get(i);
            if(parent.scrollable)return true;
            i=parent.parent;
        }
        return false;
    }
    private static boolean related(List<Node> nodes,Node n,Node marker){
        // A generic dismissal cannot borrow a marker from another panel.
        if(n.parent<=0||n.parent>=nodes.size())return false;
        for(int d=0,a=n.parent;a>0&&a<nodes.size()&&d<5;d++){
            for(int j=0,b=marker.parent;b>0&&b<nodes.size()&&j<5;j++){
                if(a==b)return a!=1||n.parent==marker.parent;
                b=nodes.get(b).parent;
            }
            a=nodes.get(a).parent;
        }
        return false;
    }
    // Run only on an otherwise unmatched, non-sensitive, complete foreground snapshot.
    Hit find(String pkg,List<Node> nodes,int w,int h,boolean launch,boolean browse){
        if(nodes==null||nodes.size()>=1000||!(launch||browse)||w<=0||h<=0||pkg==null||MatchPolicy.diagnosticHost(pkg)||MatchPolicy.requiresVisualSkip(pkg))return null;
        List<Rule> local=byApp.get(pkg);
        Hit hit=null;
        // Bound marker lookups on pathological pages with many duplicate controls.
        int searches=0;
        for(int i=1;i<nodes.size();i++){
            Node n=nodes.get(i);
            if(!n.clickable||!n.visible)continue;
            if(local==null&&(n.left<w*.60&&n.right>w*.40||n.bottom>h*.32&&n.top<h*.68))continue;
            if(!button(n,w,h)||inList(nodes,n))continue;
            boolean direct=automatic(n,w,h,false);
            int evidence=-1;
            if(!direct&&automatic(n,w,h,true)){
                if(++searches>16)return null;
                for(int j=1;j<nodes.size();j++){
                    Node marker=nodes.get(j);
                    if(j!=i&&validMarker(marker,w,h)&&marker.evidence()&&!inList(nodes,marker)&&related(nodes,n,marker)){
                        evidence=j;break;
                    }
                }
            }
            if(direct||evidence>0){
                if(hit!=null)return null;
                hit=new Hit(i,direct?-1:evidence,null);
                continue;
            }
            if(local==null)continue;
            for(Rule r:local){
                if(!r.active(launch,browse)||!r.matches(n))continue;
                if(++searches>128)return null;
                for(int j=1;j<nodes.size();j++){
                    Node marker=nodes.get(j);
                    if(j==i||!has(marker,r.when)||!validMarker(marker,w,h)||inList(nodes,marker)||!related(nodes,n,marker))continue;
                    if(hit!=null&&hit.index!=i)return null;
                    hit=new Hit(i,j,r);break;
                }
                if(hit!=null&&hit.index==i)break;
            }
        }
        return hit;
    }

    static String append(String existing,String input){
        String a=existing.trim(),b=input.trim();
        if(b.startsWith("\ufeff"))b=b.substring(1).trim();
        int old=parse(a).count,added=parse(b).count;
        if(added==0)return a;
        String merged=old==0?b:a.substring(0,a.length()-1).trim()+",\n"+b.substring(1).trim();
        parse(merged);
        return merged;
    }
    private static String quote(String value){
        return "\""+value.trim().replace("\\","\\\\").replace("\"","\\\"")+"\"";
    }
    static String form(String pkg,String scope,String when,String text,String id){
        return "[\n  {\"package\":"+quote(pkg)+",\"scope\":"+quote(scope)+",\"when\":"+quote(when)
            +(empty(text)?"":",\"text\":"+quote(text))+(empty(id)?"":",\"id\":"+quote(id))+"}\n]";
    }
    private static void fail(String message){throw new IllegalArgumentException(message);}
    // Strict, bounded subset of JSON: one array of flat objects with string values.
    // Reject duplicate keys, unknown fields and trailing content instead of ignoring constraints.
    static AdRules parse(String json){
        if(json==null||json.length()>LIMIT)fail("规则最多 32768 个字符");
        Reader in=new Reader(json);
        AdRules result=new AdRules();
        in.expect('[');
        if(!in.take(']')){
            do{
                if(++result.count>100)fail("最多 100 条规则");
                Map<String,String> obj=new HashMap<>();
                in.expect('{');
                do{
                    String key=in.string();
                    if(!Arrays.asList("package","scope","text","id","when").contains(key))fail("不支持的字段 "+key);
                    in.expect(':');
                    String value=in.string();
                    if(value.isEmpty()||!value.equals(value.trim()))fail("字段不能为空或带首尾空格");
                    if(obj.put(key,value)!=null)fail("字段重复 "+key);
                }while(in.take(','));
                in.expect('}');
                String pkg=obj.getOrDefault("package","");
                if(!PACKAGE.matcher(pkg).matches())fail("请填写应用包名 package");
                result.byApp.computeIfAbsent(pkg,k->new ArrayList<>()).add(new Rule(obj,result.count));
            }while(in.take(','));
            in.expect(']');
        }
        if(in.pos!=json.length())fail("数组结尾有多余内容");
        return result;
    }
    private static final class Reader {
        final String value;
        int pos;
        Reader(String s){value=s;space();}
        void space(){while(pos<value.length()&&" \t\r\n".indexOf(value.charAt(pos))>=0)pos++;}
        boolean take(char c){
            if(pos==value.length()||value.charAt(pos)!=c)return false;
            pos++;space();return true;
        }
        void expect(char c){if(!take(c))fail("第 "+(pos+1)+" 个字符应为 "+c);}
        String string(){
            if(pos>=value.length()||value.charAt(pos++)!='"')fail("字段和内容请用英文双引号");
            StringBuilder out=new StringBuilder();
            while(pos<value.length()){
                char c=value.charAt(pos++);
                if(c=='"'){space();return out.toString();}
                if(c=='\\'){
                    if(pos==value.length())fail("转义不完整");
                    c=value.charAt(pos++);
                    if(c=='u'){
                        int code=0;
                        for(int k=0;k<4;k++){
                            int digit=pos<value.length()?Character.digit(value.charAt(pos++),16):-1;
                            if(digit<0)fail("Unicode 转义不完整");
                            code=code*16+digit;
                        }
                        c=(char)code;
                    }else if(c!='/'&&c!='"'&&c!='\\')fail("字段不支持控制字符");
                }
                if(c<32||out.length()>=160)fail("字段过长或含控制字符");
                out.append(c);
            }
            throw new IllegalArgumentException("缺少结束双引号");
        }
    }
}
