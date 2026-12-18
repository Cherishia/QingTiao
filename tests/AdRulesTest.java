package dev.local.qingtiao;

import java.util.*;
import dev.local.qingtiao.AdMatcher.Node;

public final class AdRulesTest {
    static int checks;
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    static void invalid(String s){
        try{AdRules.parse(s);throw new AssertionError(s);}
        catch(IllegalArgumentException ok){checks++;}
    }
    static AdRules.Hit find(AdRules rules,List<Node> nodes,boolean startup,boolean browsing){
        return rules.find("demo.app",nodes,1200,2670,startup,browsing);
    }
    public static void main(String[] args){
        String simple=AdRules.form("demo.app","both","广告","关闭","");
        check(AdRules.parse(AdRules.form("demo.app","startup","标题 \\"+"\"A\"","跳过","")).count==1,"escape form input");
        check(AdRules.parse(AdRules.form("demo.app","both","推广","","ad_close")).count==1,"unlabelled ID");
        invalid(AdRules.form("demo.app","both","推广","购买",""));
        AdRules empty=AdRules.parse("[]");
        AdRules custom=AdRules.parse(simple);
        check(custom.count==1&&empty.count==0,"empty plus one");
        check(AdRules.parse(AdRules.append(simple,"\ufeff"+simple)).count==2,"BOM append");
        check(AdRules.parse(AdRules.append(" [ ] ",simple)).count==1,"empty array append");
        for(String bad:new String[]{"{}","[{]","[{}]","[true]","[]{}","[] x",simple.replace("关闭","购买"),
                simple.replace("both","all"),simple.replace("when","xpath"),simple.replace("demo.app","*"),
                simple.replace("关闭","确定"),simple.replace("关闭","确认支付"),simple.replace("广告","关闭"),
                simple.replace("}"," ,\"text\":\"关闭\"}"),simple.replace("}",",}"),simple.replace("关闭","\\u00xx"),
                simple.replace("\"text\":\"关闭\"","\"id\":\"ok\""),simple.replace("广告","\\n"),
                simple.replace("广告","")," ".repeat(32769),"["+String.join(",",Collections.nCopies(101,simple.substring(1,simple.length()-1)))+"]"})invalid(bad);
        List<Node> nodes=new ArrayList<>();
        nodes.add(new Node(-1,0,0,1200,2670,"",""));
        Node root=new Node(0,0,0,1200,2670,"","");nodes.add(root);
        Node marker=new Node(1,20,300,180,380,"广告","");nodes.add(marker);
        Node button=new Node(1,48,120,280,214,"关闭","demo.app:id/banner_close");button.clickable=true;nodes.add(button);
        check(find(empty,nodes,true,true)==null,"no blind close");
        check(find(custom,nodes,true,false).index==3&&find(custom,nodes,false,true).marker==2,"startup and browsing");
        check(find(custom,nodes,false,false)==null,"stages off");
        check(custom.find("other.app",nodes,1200,2670,true,true)==null,"app bound");
        AdRules.Hit old=find(custom,nodes,true,true);
        marker.visible=false;
        check(find(custom,nodes,true,true)==null&&!old.current(button,marker,1200,2670,true,true),"marker disappeared");
        marker.visible=true;
        root.scrollable=true;check(find(custom,nodes,true,true)==null,"list");root.scrollable=false;
        AdRules only=AdRules.parse(simple.replace("both","browsing").replace("}",",\"id\":\"banner_close\"}"));
        check(find(only,nodes,true,false)==null&&find(only,nodes,false,true)!=null,"scope and id");
        button.id="different";check(find(only,nodes,true,true)==null,"different id");
        button.text="";button.id="demo.app:id/iv_close_ad";
        check(find(empty,nodes,false,true).index==3,"standard ad id");
        marker.text="介绍";check(find(empty,nodes,true,true)==null,"id needs marker");
        button.id="";button.desc="跳过广告";
        check(find(empty,nodes,true,false).index==3,"left corner");
        for(String text:new String[]{"跳过广告 3","關閉廣告","Skip Ad","Dismiss ad","收起广告","关闭推广"}){
            button.desc=text;check(find(empty,nodes,false,true).index==3,"late "+text);
        }
        button.text="立即下载";check(find(empty,nodes,true,true)==null,"conflicting CTA");
        button.text="";button.checkable=true;check(find(empty,nodes,true,true)==null,"checkbox");button.checkable=false;
        button.enabled=false;check(find(empty,nodes,true,true)==null,"disabled");button.enabled=true;
        button.password=true;check(find(empty,nodes,true,true)==null,"password");button.password=false;
        Node other=new Node(1,980,90,1120,190,"Skip ad","");other.clickable=true;nodes.add(other);
        check(find(empty,nodes,true,true)==null,"ambiguous");
        other.visible=false;button.desc="跳过";check(find(empty,nodes,true,true)==null,"ordinary skip");
        for(int i=0;i<795;i++)nodes.add(new Node(1,10,20,130,90,"普通内容",""));
        check(find(custom,nodes,false,true)==null,"800-node page with ordinary content");
        for(int i=0;i<200;i++)nodes.add(new Node(1,10,20,130,90,"普通内容",""));
        button.desc="关闭广告";
        check(find(empty,nodes,true,true)==null,"truncated snapshot");
        nodes.subList(5,nodes.size()).clear();
        button.desc="不再顯示";marker.text="限时推广";
        AdRules promo=AdRules.parse(AdRules.form("demo.app","browsing","限时推广","不再顯示",""));
        check(find(promo,nodes,false,true).index==3,"pair of targeted footer and promotion title");
        button.desc="確定";check(find(promo,nodes,false,true)==null,"confirmation never selected");
        button.desc="不再顯示";button.clickable=false;check(find(promo,nodes,false,true)==null,"read-only content");
        button.clickable=true;marker.parent=4;
        check(find(promo,nodes,false,true)==null,"unrelated branches");
        marker.parent=1;button.desc="关闭广告";button.id="dismiss-button";
        check(find(empty,nodes,true,true)==null,"web overlay requires its own evidence");
        check(empty.find("com.openai.chatgpt",nodes,1200,2670,true,true)==null,"diagnostic host");
        check(empty.find("com.weilaishanhai.oopz",nodes,1200,2670,true,true)==null,"visual-only host");
        System.out.println("PASS: "+checks+" ad rules and import checks");
    }
}
