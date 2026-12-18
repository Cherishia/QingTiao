package dev.local.qingtiao;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.net.Uri;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.view.Window;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final int ACCENT=0xff5245ad,INK=0xff222037,MUTED=0xff64617a;
    private static final int PAGE=0xfff5f3fa, LILAC=0xffeeebfa, WHITE=0xffffffff, RULE=0xffeeebf4, GREEN=0xff12654c;
    private static final int RECOVERY_NOTIFICATION_REQUEST=31;
    private LinearLayout content;
    private Dialog activePanel;
    private AppUpdate updates;
    private TextView updateLink;
    private SharedPreferences prefs;
    private TextView status,statusHint,todayActions,totalActions,redirectActions,excludedSummary,recentActions;
    private LinearLayout excludedRows;
    private final SharedPreferences.OnSharedPreferenceChangeListener homeUpdates=(p,key)->{
        if(status==null)return;
        if("running".equals(key)||"service_ui".equals(key))updateStatus();
        if("running".equals(key))ServiceRecovery.sync(this);
        if(LocalLog.ACTIONS.equals(key))updateActivity();
        if(LocalLog.EXCLUDED.equals(key))updateExclusions();
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences(LocalLog.PREFS,0);
        updates=AppUpdate.get(this);
    }
    @Override protected void onResume() {
        super.onResume();
        render();
        prefs.registerOnSharedPreferenceChangeListener(homeUpdates);
        ServiceRecovery.sync(this);
        ServiceRecovery.check(this);
        updates.attach(this);
    }
    @Override protected void onPause() {
        updates.detach(this);
        prefs.unregisterOnSharedPreferenceChangeListener(homeUpdates);
        super.onPause();
    }
    @Override protected void onDestroy() {
        if(activePanel!=null)activePanel.dismiss();
        super.onDestroy();
    }
    private int dp(float value) {return (int)(value*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(3),1);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void gap(LinearLayout parent,int size) {parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(size)));}
    private GradientDrawable background(int color) {GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(22));return d;}
    private LinearLayout card() {
        LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(18),dp(16),dp(18),dp(16));c.setBackground(background(WHITE));
        content.addView(c,new LinearLayout.LayoutParams(-1,-2));gap(content,12);return c;
    }
    private Button button(LinearLayout parent,String value,Runnable action) {
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextColor(ACCENT);b.setTextSize(15);
        b.setMinHeight(dp(48));b.setPadding(dp(12),dp(12),dp(12),dp(12));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x225245ad),background(LILAC),null));
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-1,-2);layout.topMargin=dp(4);layout.bottomMargin=dp(4);
        parent.addView(b,layout);b.setOnClickListener(v->action.run());return b;
    }
    private Button actionRow(LinearLayout parent,String left,Runnable leftAction,String right,Runnable rightAction,boolean primary) {
        LinearLayout row=new LinearLayout(this);parent.addView(row);
        Button a=button(row,left,leftAction),b=button(row,right,rightAction);
        if(primary){
            a.setTextColor(WHITE);
            a.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30ffffff),background(ACCENT),null));
        }
        LinearLayout.LayoutParams al=new LinearLayout.LayoutParams(0,-2,1),bl=new LinearLayout.LayoutParams(0,-2,1);
        al.rightMargin=dp(5);bl.leftMargin=dp(5);al.topMargin=bl.topMargin=dp(4);al.bottomMargin=bl.bottomMargin=dp(4);
        a.setLayoutParams(al);b.setLayoutParams(bl);
        return a;
    }
    private Dialog panel(String title,String subtitle,View body,LinearLayout footer) {
        return panel(title,subtitle,body,footer,false);
    }
    private Dialog panel(String title,String subtitle,View body,LinearLayout footer,boolean fitContent) {
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18),dp(14),dp(18),dp(10));card.setBackground(background(WHITE));
        card.addView(text(title,19,INK,true));
        if(!subtitle.isEmpty()){gap(card,3);card.addView(text(subtitle,13,MUTED,false));}
        gap(card,12);
        card.addView(body,fitContent?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(-1,0,1));
        gap(card,5);card.addView(footer);
        Window window=dialog.getWindow();
        if(window!=null)window.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        dialog.setContentView(card);dialog.show();
        activePanel=dialog;
        dialog.setOnDismissListener(ignored->forgetPanel(dialog));
        if(window!=null){
            android.util.DisplayMetrics screen=getResources().getDisplayMetrics();
            window.setLayout(Math.min(screen.widthPixels-dp(28),dp(540)),fitContent?-2:(int)(screen.heightPixels*.83));
        }
        return dialog;
    }
    private void forgetPanel(Dialog dialog) {
        if(activePanel==dialog)activePanel=null;
    }
    private LinearLayout column() {
        LinearLayout result=new LinearLayout(this);result.setOrientation(LinearLayout.VERTICAL);return result;
    }
    private boolean enabledInSystem() {
        return ServiceRecovery.systemEnabled(this);
    }
    private void updateStatus() {
        if(status==null)return;
        boolean enabled=enabledInSystem(),live=SkipService.connected,running=prefs.getBoolean("running",true);
        boolean active=enabled&&live&&running;
        boolean pausedForApp=ServiceRecovery.pausedForApp(this);
        status.setText(!enabled?(pausedForApp?"已停用":"待开启"):!live?"待连接":!running?"已暂停":"运行中");
        status.setTextColor(active?GREEN:ACCENT);status.setBackground(background(active?0xffddf3e9:LILAC));
        statusHint.setText(!enabled?(pausedForApp?"用完排除的应用后，可在系统设置重新开启轻跳。":"在系统无障碍中开启轻跳。"):!live?"系统正在连接服务。"
            :!running?"打开自动处理开关即可继续。":"界面有变化时按需识别，锁屏后暂停。");
    }
    private void render() {
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(PAGE);
        content=new LinearLayout(this);content.setOrientation(1);content.setPadding(dp(18),dp(14),dp(18),dp(20));scroll.addView(content);
        setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)-> {
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;
        });scroll.requestApplyInsets();
        LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout name=new LinearLayout(this);name.setOrientation(1);
        name.addView(text("轻跳",31,INK,true));name.addView(text("自动处理开屏与浏览广告",13,MUTED,false));
        brand.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        ImageView icon=new ImageView(this);icon.setImageResource(R.mipmap.ic_launcher);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        brand.addView(icon,new LinearLayout.LayoutParams(dp(52),dp(52)));
        content.addView(brand);gap(content,16);

        LinearLayout state=card();state.setBackground(background(0xfffaf8ff));
        LinearLayout title=heading(state,"无障碍服务");
        status=text("",12,ACCENT,true);status.setPadding(dp(11),dp(4),dp(11),dp(4));title.addView(status);
        statusHint=text("",13,MUTED,false);gap(state,6);state.addView(statusHint);gap(state,8);
        actionRow(state,ServiceRecovery.pausedForApp(this)?"去恢复无障碍":"无障碍设置",this::accessibilitySettings,
            "后台运行",this::backgroundHelp,true);

        LinearLayout options=card();heading(options,"自动处理");
        feature(options,"自动跳过广告","开启轻跳的广告识别和操作","running",true);
        divider(options);
        feature(options,"处理浏览广告","关闭支持的暂停广告与弹窗","browsing",true);
        divider(options);
        feature(options,"摇一摇跳转返回","识别广告时短暂检测摇动，跳到浏览器或商店时返回",LocalLog.SHAKE,false);
        divider(options);
        feature(options,"操作后轻震","点击或返回后给出触感提示",LocalLog.VIBRATE,false);
        divider(options);
        Switch recovery=feature(options,"清理后恢复提醒","等待系统重连；仍未恢复时通知你",ServiceRecovery.ENABLED,false);
        recovery.setOnCheckedChangeListener((button,enabled)->{
            if(enabled&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                !=android.content.pm.PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},RECOVERY_NOTIFICATION_REQUEST);
            } else setRecoveryReminder(enabled);
        });

        LinearLayout stats=card();heading(stats,"处理统计");gap(stats,10);
        LinearLayout counts=new LinearLayout(this);stats.addView(counts);
        todayActions=counter(counts,"今日动作");totalActions=counter(counts,"累计动作");redirectActions=counter(counts,"拦截跳转");

        LinearLayout rules=card();
        link(heading(rules,"广告规则"),"管理",()->editRules(null));
        ruleSummary=text("",13,MUTED,false);rules.addView(ruleSummary);updateRuleSummary();
        LinearLayout filter=card();link(heading(filter,"不处理的应用"),"管理",this::chooseExcludedApps);
        excludedSummary=text("",13,MUTED,false);gap(filter,5);filter.addView(excludedSummary);
        excludedRows=new LinearLayout(this);excludedRows.setOrientation(1);filter.addView(excludedRows);

        LinearLayout history=card();LinearLayout historyHeading=heading(history,"最近记录");
        link(historyHeading,"抓取记录",this::advertReport);
        recentActions=text("",13,MUTED,false);gap(history,5);history.addView(recentActions);
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER);
        footer.addView(text("轻跳 "+updates.version(),12,MUTED,false));
        updateLink=link(footer,"检查更新",updates::check);updateLink.setTextSize(12);
        content.addView(footer);
        updateStatus();updateActivity();updateExclusions();
    }
    private static final int PICK_RULES=86;
    private android.widget.EditText ruleEditor;
    private TextView ruleSummary;
    private void updateRuleSummary(){
        try{
            int count=AdRules.parse(prefs.getString(AdRules.KEY,"[]")).count;
            ruleSummary.setText("内置开屏与浏览规则 · 自定义 "+count+" 条\n支持导入、编辑和复制轻跳 JSON");
        }catch(IllegalArgumentException invalid){ruleSummary.setText("自定义规则格式错误，请编辑后保存");}
    }
    private boolean appendRules(android.widget.EditText editor,String json){
        try{
            String merged=AdRules.append(editor.getText().toString(),json);
            editor.setText(merged);editor.setSelection(Math.max(0,merged.length()-1));
            toast("已加入草稿，保存后生效");return true;
        }catch(IllegalArgumentException e){toast(e.getMessage());return false;}
    }
    private android.widget.EditText ruleField(LinearLayout form,String label,String value){
        form.addView(text(label,13,MUTED,false));
        android.widget.EditText field=new android.widget.EditText(this);
        field.setText(value);field.setTextSize(15);field.setTextColor(INK);field.setSingleLine(true);
        field.setContentDescription(label);form.addView(field,new LinearLayout.LayoutParams(-1,-2));
        return field;
    }
    private void addRule(android.widget.EditText editor,String pkg){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(WHITE);
        LinearLayout form=column();form.setPadding(dp(20),dp(10),dp(20),dp(10));scroll.addView(form);
        android.widget.EditText owner=ruleField(form,"应用包名",pkg==null?"":pkg);
        android.widget.EditText when=ruleField(form,"同一弹窗的广告标志或标题","广告");
        android.widget.EditText target=ruleField(form,"按钮文字，例如「跳过」「不再顯示」","关闭");
        android.widget.EditText id=ruleField(form,"控件 ID（选填）","");
        android.widget.Spinner stage=new android.widget.Spinner(this);
        stage.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"开屏和浏览","仅开屏","仅浏览"}){
                @Override public View getView(int position,View recycled,ViewGroup parent){
                    TextView row=(TextView)super.getView(position,recycled,parent);
                    row.setTextColor(INK);return row;
                }
            });
        form.addView(stage,new LinearLayout.LayoutParams(-1,dp(48)));
        AlertDialog add=new AlertDialog.Builder(this).setTitle("添加广告规则").setView(scroll)
            .setPositiveButton("加入草稿",null).setNegativeButton("取消",null).create();
        add.show();
        add.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String scope=new String[]{"both","startup","browsing"}[stage.getSelectedItemPosition()];
            String draft=AdRules.form(owner.getText().toString(),scope,when.getText().toString(),
                target.getText().toString(),id.getText().toString());
            if(appendRules(editor,draft))add.dismiss();
        });
    }
    private void editRules(String pkg){
        LinearLayout body=column(),footer=column();
        Dialog dialog=panel("广告规则","轻跳 JSON · 仅在本机生效",body,footer);
        if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        android.widget.EditText editor=new android.widget.EditText(this);
        ruleEditor=editor;
        editor.setTextSize(14);editor.setTextColor(INK);editor.setBackground(background(PAGE));
        editor.setPadding(dp(10),dp(10),dp(10),dp(10));editor.setGravity(Gravity.TOP|Gravity.START);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setHorizontallyScrolling(false);editor.setContentDescription("轻跳 JSON 规则");
        editor.setText(prefs.getString(AdRules.KEY,"[]"));
        editor.setSelectAllOnFocus(false);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER);
        body.addView(bar);
        link(bar,"添加",()->addRule(editor,pkg));
        link(bar,"导入",()->{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});
            try{startActivityForResult(pick,PICK_RULES);}catch(Exception e){toast("无法打开文件选择器，请直接粘贴 JSON");}
        });
        link(bar,"复制",()->copy(editor.getText().toString()));
        link(bar,"说明",()->new AlertDialog.Builder(this).setTitle("添加广告规则")
            .setMessage("从抓取记录进入可自动填入包名。也可以粘贴完整 JSON 数组，或导入文件追加到草稿。\n\npackage 填应用包名。when 填同一弹窗的广告标志或标题。text 填按钮原文，例如「关闭」「跳过」「不再顯示」。id 可选，用于限定控件。无文字时须提供广告专用关闭或跳过 ID。\n\nscope 可填 startup（开屏）、browsing（浏览）或 both（两者）。只点可确认的单个按钮。仅支持轻跳格式，保存 [] 可清空自定义规则。")
            .setPositiveButton("知道了",null).show());
        for(int i=0;i<bar.getChildCount();i++){
            View tool=bar.getChildAt(i);tool.setPadding(0,0,0,0);
            tool.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        }
        body.addView(editor,new LinearLayout.LayoutParams(-1,0,1));
        if(pkg!=null)addRule(editor,pkg);
        actionRow(footer,"保存",()->{
            String json=editor.getText().toString();
            try{
                int count=AdRules.parse(json).count;
                prefs.edit().putString(AdRules.KEY,json).apply();
                updateRuleSummary();dialog.dismiss();toast("已保存 "+count+" 条自定义规则");
            }catch(IllegalArgumentException e){toast("未保存 · "+e.getMessage());}
        },"取消",dialog::dismiss,true);
        dialog.setOnDismissListener(ignored->{if(ruleEditor==editor)ruleEditor=null;forgetPanel(dialog);});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK_RULES||result!=RESULT_OK||data==null||ruleEditor==null)return;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())){toast("请选择本地 JSON 文件");return;}
        android.widget.EditText editor=ruleEditor;
        new Thread(()->{
            try(java.io.Reader input=new java.io.InputStreamReader(getContentResolver().openInputStream(uri),
                java.nio.charset.StandardCharsets.UTF_8.newDecoder())){
                StringBuilder buf=new StringBuilder();char[] part=new char[2048];
                for(int n;(n=input.read(part))!=-1;){
                    if(buf.length()+n>AdRules.LIMIT)throw new IllegalArgumentException("文件超过 32768 个字符");
                    buf.append(part,0,n);
                }
                runOnUiThread(()->{if(ruleEditor==editor)appendRules(editor,buf.toString());});
            }catch(Exception e){
                runOnUiThread(()->{if(ruleEditor==editor)toast(e instanceof IllegalArgumentException?e.getMessage():"读取失败，请使用 UTF-8 JSON 文件");});
            }
        },"rule-import").start();
    }
    private void setRecoveryReminder(boolean enabled){
        prefs.edit().putBoolean(ServiceRecovery.ENABLED,enabled).apply();
        ServiceRecovery.sync(this);
        if(enabled){
            if(ServiceRecovery.canNotify(this))ServiceRecovery.check(this);
            else toast("请在系统设置中允许轻跳发送通知");
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request!=RECOVERY_NOTIFICATION_REQUEST)return;
        setRecoveryReminder(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);
        render();
    }
    private LinearLayout heading(LinearLayout parent,String label){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);parent.addView(row);
        row.addView(text(label,18,INK,true),new LinearLayout.LayoutParams(0,-2,1));return row;
    }
    private TextView link(LinearLayout parent,String label,Runnable action){
        TextView view=text(label,14,ACCENT,true);view.setGravity(Gravity.CENTER);view.setMinHeight(dp(48));
        view.setPadding(dp(9),0,dp(9),0);view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x225245ad),null,background(WHITE)));
        parent.addView(view,new LinearLayout.LayoutParams(-2,-2));view.setOnClickListener(v->action.run());
        return view;
    }
    void showUpdateState(String label,boolean enabled){
        if(updateLink!=null){updateLink.setText(label);updateLink.setEnabled(enabled);updateLink.setTextColor(enabled?ACCENT:MUTED);}
    }
    private void divider(LinearLayout parent){
        View line=new View(this);line.setBackgroundColor(RULE);parent.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private Switch feature(LinearLayout parent,String label,String detail,String key,boolean defaultValue){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(10),0,dp(10));parent.addView(row);
        LinearLayout detailBox=new LinearLayout(this);detailBox.setOrientation(1);detailBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        detailBox.addView(text(label,15,INK,true));gap(detailBox,2);detailBox.addView(text(detail,12,MUTED,false));
        row.addView(detailBox,new LinearLayout.LayoutParams(0,-2,1));
        Switch item=new Switch(this);item.setMinHeight(dp(48));item.setMinWidth(dp(52));item.setPadding(dp(8),0,0,0);
        item.setContentDescription(label+"。"+detail);item.setChecked(prefs.getBoolean(key,defaultValue));
        item.setOnCheckedChangeListener((v,value)->prefs.edit().putBoolean(key,value).apply());
        row.addView(item,new LinearLayout.LayoutParams(-2,-2));
        detailBox.setOnClickListener(v->item.toggle());return item;
    }
    private TextView counter(LinearLayout row,String label){
        LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.setGravity(Gravity.CENTER);
        TextView value=text("0",25,ACCENT,true);cell.addView(value);cell.addView(text(label,12,MUTED,false));
        row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));return value;
    }
    private Set<String> excludedApps(){return prefs.getStringSet(LocalLog.EXCLUDED,Collections.emptySet());}
    private void updateExclusions(){
        List<String> packages=new ArrayList<>(excludedApps());
        Map<String,String> labels=sortApps(packages);
        excludedSummary.setText(packages.isEmpty()?"添加后，轻跳会跳过这些应用。":"轻跳会跳过以下应用的识别与操作。");
        excludedRows.removeAllViews();
        for(String pkg:packages){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(52));
            ImageView icon=new ImageView(this);icon.setImageDrawable(appIcon(pkg));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(icon,new LinearLayout.LayoutParams(dp(32),dp(32)));
            String label=labels.get(pkg);
            TextView title=text(label,15,INK,false);title.setPadding(dp(12),0,dp(8),0);
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            link(row,"打开",()->openExcludedApp(pkg,label));
            excludedRows.addView(row);
        }
    }
    private Map<String,String> sortApps(List<String> packages){
        Map<String,String> labels=new HashMap<>();
        for(String pkg:packages)labels.put(pkg,appLabel(pkg));
        sortApps(packages,labels);
        return labels;
    }
    private void sortApps(List<String> packages,Map<String,String> labels){
        Collator order=Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
        packages.sort((a,b)->{int compare=order.compare(labels.get(a),labels.get(b));return compare!=0?compare:a.compareTo(b);});
    }
    private Drawable appIcon(String pkg){
        try{return getPackageManager().getApplicationIcon(pkg);}
        catch(android.content.pm.PackageManager.NameNotFoundException unavailable){return getPackageManager().getDefaultActivityIcon();}
    }
    private void chooseExcludedApps(){
        Set<String> initial=new HashSet<>(excludedApps()),chosen=new HashSet<>(initial);
        ListView list=new ListView(this);list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        LinearLayout body=column(),footer=column();
        TextView loading=text("正在读取已安装应用…",14,MUTED,false);
        body.addView(loading);body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        Dialog picker=panel("不处理的应用","选中的应用会暂停轻跳识别",body,footer);
        Button save=actionRow(footer,"保存",()-> {
            prefs.edit().putStringSet(LocalLog.EXCLUDED,new HashSet<>(chosen)).apply();
            picker.dismiss();
        },"取消",picker::dismiss,true);
        save.setEnabled(false);
        Thread loader=new Thread(()-> {
            try {
                Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                Set<String> all=new HashSet<>(initial);
                for(ResolveInfo app:getPackageManager().queryIntentActivities(launcher,0))
                    if(app.activityInfo!=null&&!app.activityInfo.packageName.equals(getPackageName()))
                        all.add(app.activityInfo.packageName);
                if(Thread.currentThread().isInterrupted())return;
                List<String> packages=new ArrayList<>(all);
                Map<String,String> labels=sortApps(packages);
                runOnUiThread(()-> {
                    if(!picker.isShowing()||isDestroyed())return;
                    if(packages.isEmpty()){loading.setText("没有可添加的应用");return;}
                    loading.setVisibility(View.GONE);
                    fillExcludedApps(list,chosen,packages,labels);
                    save.setEnabled(true);
                });
            } catch(RuntimeException unavailable){
                runOnUiThread(()-> {if(picker.isShowing()&&!isDestroyed())loading.setText("读取应用列表失败，请重新打开");});
            }
        },"QingTiao-app-picker");
        picker.setOnDismissListener(dialog->{loader.interrupt();forgetPanel(picker);});
        loader.start();
    }
    private void fillExcludedApps(ListView list,Set<String> chosen,List<String> packages,Map<String,String> labels){
        Map<String,Drawable> icons=new HashMap<>();
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_multiple_choice,packages){
            @Override public View getView(int position,View recycled,ViewGroup parent){
                CheckedTextView row=(CheckedTextView)super.getView(position,recycled,parent);
                String pkg=getItem(position);
                row.setText(labels.get(pkg));
                row.setTextColor(INK);
                row.setCheckMarkTintList(ColorStateList.valueOf(ACCENT));
                Drawable icon=icons.computeIfAbsent(pkg,MainActivity.this::appIcon);icon.setBounds(0,0,dp(32),dp(32));
                row.setCompoundDrawablesRelative(icon,null,null,null);
                row.setCompoundDrawablePadding(dp(12));
                return row;
            }
        };
        list.setAdapter(adapter);
        for(int i=0;i<packages.size();i++)if(chosen.contains(packages.get(i)))list.setItemChecked(i,true);
        list.setOnItemClickListener((parent,row,index,id)->{
            String pkg=packages.get(index);
            if(list.isItemChecked(index))chosen.add(pkg);else chosen.remove(pkg);
        });
    }
    private void openExcludedApp(String pkg,String label){
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch==null){toast("找不到这个应用的启动入口");return;}
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("打开 "+label)
            .setMessage("停用并重开会等待系统确认轻跳已停用，再从应用入口重新打开。未保存的页面输入可能丢失。")
            .setPositiveButton("停用并重开",(d,w)->launchApp(excludedEntry(pkg,true)))
            .setNeutralButton("仅排除并打开",(d,w)->launchApp(launch)).setNegativeButton("取消",null);
        ShortcutManager shortcuts=getSystemService(ShortcutManager.class);
        if(shortcuts!=null){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14),0,dp(14),0);
            link(row,"添加桌面快捷方式",()->confirmPin(shortcuts,pkg,label));
            dialog.setView(row);
        }
        dialog.show();
    }
    private Intent excludedEntry(String pkg,boolean reopen){
        return new Intent(this,ExcludedAppActivity.class).setAction(ExcludedAppActivity.ACTION)
            .putExtra(ExcludedAppActivity.PACKAGE,pkg).putExtra(ExcludedAppActivity.REOPEN,reopen);
    }
    private void confirmPin(ShortcutManager shortcuts,String pkg,String label){
        new AlertDialog.Builder(this).setTitle("添加 "+label+" 的快捷方式")
            .setMessage("快捷入口会先停用轻跳，再打开应用。如果需要停用轻跳，会关闭这个应用的旧页面。支持长按菜单的桌面也可以从轻跳图标启动。")
            .setPositiveButton("添加",(dialog,which)->addShortcut(shortcuts,pkg,label)).setNegativeButton("取消",null).show();
    }
    private ShortcutInfo shortcut(String id,String pkg,String label){
        return new ShortcutInfo.Builder(this,id).setActivity(new ComponentName(this,MainActivity.class))
            .setShortLabel("停用 · "+label).setLongLabel("停用轻跳后打开 "+label)
            .setIcon(Icon.createWithResource(this,R.mipmap.ic_launcher)).setIntent(excludedEntry(pkg,false)).build();
    }
    private void addShortcut(ShortcutManager manager,String pkg,String label){
        boolean longPress=false,requested=false;
        try {
            longPress=manager.addDynamicShortcuts(Collections.singletonList(shortcut("excluded.longpress",pkg,label)));
        } catch(RuntimeException unavailable){
            LocalLog.add(this,"桌面暂未接受长按快捷入口");
        }
        try {
            if(manager.isRequestPinShortcutSupported()){
                Intent callback=new Intent(this,ShortcutPinnedReceiver.class)
                    .setData(new Uri.Builder().scheme("qingtiao").authority("pinned").appendPath(pkg).build());
                PendingIntent result=PendingIntent.getBroadcast(this,0,callback,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                requested=manager.requestPinShortcut(shortcut("excluded."+pkg,pkg,label),result.getIntentSender());
            }
        } catch(RuntimeException unavailable){
            LocalLog.add(this,"桌面暂未接受固定快捷方式");
        }
        if(requested)toast(longPress?"已请求桌面确认添加；也可长按轻跳图标":"已请求桌面确认添加，请留意系统提示");
        else toast(longPress?"未能固定图标，可以长按轻跳图标打开":"当前桌面未接受快捷方式，可从轻跳内打开");
    }
    private void launchApp(Intent intent){
        try{startActivity(intent);}
        catch(RuntimeException unavailable){toast("无法打开这个应用");}
    }
    private String actions(int limit){
        StringBuilder text=new StringBuilder();int count=0;Map<String,String> labels=new HashMap<>();
        for(String line:prefs.getString(LocalLog.ACTIONS,"").split("\n")){
            String[] parts=line.split("\t",3);if(parts.length!=3)continue;
            if(count++>=limit)break;
            if(text.length()>0)text.append('\n');
            text.append(parts[0]).append("  ").append(labels.computeIfAbsent(parts[1],this::appLabel)).append(" · ").append(parts[2]);
        }
        return text.length()==0?"暂无动作记录":text.toString();
    }
    private void updateActivity(){
        String today=Integer.toString(LocalLog.todayCount(prefs)),total=Integer.toString(prefs.getInt("clicks",0)),returned=Integer.toString(prefs.getInt("redirects",0));
        todayActions.setText(today);totalActions.setText(total);redirectActions.setText(returned);
        recentActions.setText(actions(3));
    }
    private void accessibilitySettings() {
        try {startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
        catch(Exception e){toast("请到系统设置 → 无障碍 → 已下载的应用，开启轻跳");}
    }
    private void backgroundHelp() {
        new AlertDialog.Builder(this).setTitle("保持后台运行")
            .setMessage("平时按界面事件识别，锁屏后暂停。如果清理后台后轻跳失效，可在系统设置里允许后台运行、自启动，或把轻跳加入清理白名单。无障碍权限被系统关掉时，可回到无障碍设置重新启用。")
            .setPositiveButton("应用设置",(d,w)->appDetails()).setNeutralButton("自启动设置",(d,w)->autoStartSettings())
            .setNegativeButton("关闭",null).show();
    }
    private static String reportPackage(String report) {
        String value=reportLine(report,"应用：");
        int comma=value.indexOf('，');return comma<0?value:value.substring(0,comma).trim();
    }
    private static String reportLine(String report,String marker) {
        int start=report.indexOf(marker);
        if(start<0)return "";
        start+=marker.length();int end=report.indexOf('\n',start);
        return report.substring(start,end<0?report.length():end).trim();
    }
    private String matchingActions(String advert) {
        String actions=SkipService.connected?SkipService.actionDiagnostic:prefs.getString("action_trace",SkipService.actionDiagnostic);
        String pkg=reportPackage(advert);
        if(pkg.isEmpty()||!pkg.equals(reportPackage(actions)))return "暂无此应用的动作记录。";
        String sampled=reportWindow(advert,"\n当前窗口ID="),acted=reportWindow(actions,"，窗口=");
        return !sampled.isEmpty()&&!acted.isEmpty()&&!sampled.equals(acted)
            ?"同应用其他窗口的动作（窗口 "+acted+"，本条采样为 "+sampled+"）\n"+actions:actions;
    }
    private static String reportWindow(String report,String marker){
        int start=report.indexOf(marker);
        if(start<0)return "";
        start+=marker.length();int end=start;
        while(end<report.length()&&Character.isDigit(report.charAt(end)))end++;
        return report.substring(start,end);
    }
    private String visualReport(String advert) {
        String vision=SkipService.connected?SkipService.visualDiagnostic:prefs.getString("visual_trace",SkipService.visualDiagnostic);
        String pkg=reportPackage(advert);
        if(pkg.isEmpty())return "";
        if(!pkg.equals(reportPackage(vision)))vision=prefs.getString("visual_trace:"+pkg,"");
        if(vision.isEmpty())return "";
        return "\n\n画面识别：\n"+vision;
    }
    private ReadingHistory recentReadings() {
        return ReadingHistory.decode(SkipService.connected?SkipService.currentReadings():prefs.getString("recent_reads",""));
    }
    private String pageReport(String page) {
        if(ReadingHistory.windowOnly(page))return page+"\n\n前台观察："+SkipService.watchDiagnostic;
        return page+"\n\n此应用最近一次动作记录（可能早于本次采样）\n"+matchingActions(page)+visualReport(page)+"\n\n前台观察："+SkipService.watchDiagnostic;
    }
    private String appLabel(String pkg) {
        try{return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}
        catch(Exception ignored){return pkg;}
    }
    private static String monitoredReport(String report) {
        return ReadingHistory.isTransientUi(reportPackage(report))?"暂无应用识别记录":report;
    }
    private void advertReport() {
        java.util.List<ReadingHistory.Entry> pages=recentReadings().entries();
        String page=pages.isEmpty()?(SkipService.connected?SkipService.realDiagnostic:prefs.getString("real_trace",SkipService.realDiagnostic)):pages.get(0).report;
        showPage(monitoredReport(page));
    }
    private void showPage(String page) {
        LinearLayout body=column(),footer=column();
        String pkg=reportPackage(page),sampleTime=reportLine(page,"采样：");
        Dialog dialog=panel("识别记录","",body,footer,true);
        LinearLayout tools=new LinearLayout(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);body.addView(tools);
        TextView app=text(pkg.isEmpty()?"":appLabel(pkg),16,INK,true);
        tools.addView(app,new LinearLayout.LayoutParams(0,-2,1));
        link(tools,"最近应用",()->{dialog.dismiss();selectReading();});
        if(ReadingHistory.windowOnly(page))sampleTime=reportLine(page,"窗口消息：");
        if(!sampleTime.isEmpty())body.addView(text(sampleTime,12,MUTED,false));
        gap(body,8);
        LinearLayout result=column();result.setBackground(background(PAGE));result.setPadding(dp(13),dp(10),dp(13),dp(12));
        body.addView(result,new LinearLayout.LayoutParams(-1,-2));
        boolean eventOnly=ReadingHistory.windowOnly(page);
        if(eventOnly&&page.contains("\n\n上次完整记录")){
            String earlier=page.substring(page.indexOf("\n\n上次完整记录"));
            result.addView(text("上次采样 "+reportLine(earlier,"采样：")+" · "+recognitionSummary(reportLine(earlier,"\n结果：")),12,MUTED,false));
            gap(result,5);
        }
        String actions=eventOnly?"":matchingActions(page);
        boolean bili="tv.danmaku.bili".equals(pkg);
        List<String> pauseSteps=bili&&!eventOnly?biliPauseSteps(page,visualReport(page),actions):Collections.emptyList();
        if(!pauseSteps.isEmpty()){
            for(String step:pauseSteps){
                if(result.getChildCount()>0)gap(result,5);
                result.addView(text(step,14,INK,true));
            }
        } else {
            String summary=recognitionSummary(reportLine(page,"\n结果："));
            result.addView(text(summary,15,INK,true));
            String action=actionSummary(actions),time=reportLine(actions,"\n记录于 ");
            if(!action.isEmpty()&&!action.equals(summary)&&(!bili||nearbyActionSeconds(sampleTime,time)>=0)){
                gap(result,4);
                result.addView(text("最近操作 · "+action+(time.isEmpty()?"":"\n"+time),12,MUTED,false));
            }
        }
        if(!pkg.isEmpty())link(footer,"为此应用添加规则",()->{dialog.dismiss();editRules(pkg);});
        actionRow(footer,"复制详情",()->copy(pageReport(page)),"关闭",dialog::dismiss,true);
    }
    private static final int BILI_REPORT_SECONDS=20;
    private static List<String> biliPauseSteps(String page,String visual,String actions){
        String sample=reportLine(page,"采样："),window=reportWindow(page,"\n当前窗口ID=");
        int sampleAt=clockSeconds(sample,6),start=-1;
        if(sampleAt<0)return Collections.emptyList();
        String phaseWindow="",upper="",lower="";
        boolean checkingUpper=false,checkingWindow=false,upperPending=false;
        for(String line:visual.split("\n")){
            int at=clockSeconds(line,0);
            if(at<0||clockGap(sampleAt,at)<0||clockGap(sampleAt,at)>BILI_REPORT_SECONDS)continue;
            if(line.contains(" 暂停广告取帧：")){
                String seenWindow=reportWindow(line,"，窗口="),elapsed=reportWindow(line,"距起点=");
                checkingWindow=!seenWindow.isEmpty()&&(window.isEmpty()||window.equals(seenWindow));
                if(!checkingWindow||elapsed.isEmpty()||elapsed.length()>5)continue;
                int pauseAt=Math.floorMod(at-Integer.parseInt(elapsed)/1000,86400);
                if(!seenWindow.equals(phaseWindow)||Math.abs(clockGap(pauseAt,start))>2){
                    upper=lower="";upperPending=false;start=pauseAt;phaseWindow=seenWindow;
                }
                checkingUpper=!line.contains("独立检查底部面板");
                if(!checkingUpper)upperPending=false;
            } else if(checkingWindow&&start>=0&&clockGap(at,start)>=0&&clockGap(at,start)<=12){
                if(checkingUpper&&(line.contains("取消候选附近未匹配展示广告")||line.contains("未确认秒后")))
                    upper=stepLabel(line,"上方倒计时未识别");
                else if(checkingUpper&&upper.isEmpty()&&line.contains("未匹配取消字形"))
                    upper=stepLabel(line,"未识别上方取消按钮");
                else if(line.contains("等待同窗口新画面")&&line.contains("取消")&&!line.contains("广告面板")){
                    upper=stepLabel(line,"已识别上方取消按钮，等待确认");
                    upperPending=true;
                } else if(upperPending&&(line.contains("系统浮层暂时遮住")||line.contains("画面校验取消：前台应用变化"))){
                    upper=stepLabel(line,"上方已识别，窗口被遮挡或切换，未点击");
                    upperPending=false;
                } else if(upperPending&&(line.contains("当前行未再次确认")||line.contains("VISUAL_CANCELLED："))){
                    upper=stepLabel(line,"上方已识别，复查未通过，未点击");
                    upperPending=false;
                } else if(line.contains("视频内「取消」已点击")){
                    upper=stepLabel(line,"上方取消按钮已点击");
                    upperPending=false;
                } else if(line.contains("已提交视频内「取消」点击")){
                    upper=stepLabel(line,"上方取消已提交");
                    upperPending=false;
                } else if(line.contains("绘制广告面板：已匹配 X")){
                    lower=stepLabel(line,"已识别底部广告面板");
                    upperPending=false;
                } else if(line.contains("BILI_PANEL_LOADING")||line.contains("已匹配标题栏"))
                    lower=stepLabel(line,"底部面板出现，广告标识待确认");
                else if(!lower.isEmpty()&&line.contains("VISUAL_CANCELLED：")&&line.contains("；关闭=("))
                    lower=stepLabel(line,line.contains("控件树未确认绘制层")?"底部广告已识别，控件检查未通过，未点击"
                        :"底部广告已识别，复查未通过，未点击");
                else if(!lower.isEmpty()&&(line.contains("前台应用变化")||line.contains("前台切换到")))
                    lower=stepLabel(line,"底部广告复查因切屏中断");
            }
        }
        String expectedWindow=window.isEmpty()?phaseWindow:window;
        String actionAt=reportLine(actions,"\n记录于 ");
        int actedAt=nearbyActionSeconds(sample,actionAt);
        if(!expectedWindow.isEmpty()&&expectedWindow.equals(reportWindow(actions,"，窗口="))
            &&actedAt>=0&&(start<0||clockGap(actedAt,start)>=-1&&clockGap(actedAt,start)<=12)){
            String actionTime=actionAt.substring(11,19);
            boolean completed=actions.contains(" VISUAL_GESTURE_COMPLETED：")||actions.contains(" GESTURE_COMPLETED：");
            boolean submitted=actions.contains(" VISUAL_GESTURE_SUBMITTED：")||actions.contains(" GESTURE_SUBMITTED：");
            boolean rejected=actions.contains(" VISUAL_GESTURE_REJECTED：")||actions.contains(" VISUAL_GESTURE_CANCELLED：")
                ||actions.contains(" GESTURE_CANCELLED：")||actions.contains(" GESTURE_REJECTED：");
            if(actions.contains(" BILI_NOTICE_CONFIRMED：")||actions.contains(" BILI_NOTICE_NATIVE："))
                upper=stepLabel(actionTime,completed?"上方取消按钮已点击":rejected?"上方取消点击未完成":
                    submitted||actions.contains(" BILI_NOTICE_NATIVE：")?"上方取消已提交":"已识别上方取消按钮");
            else if(actions.contains(" RENDERED_PANEL_CONFIRMED：")||actions.contains(" BILI_PAIR_CONFIRMED：")
                ||actions.contains("目标方式=B站暂停广告区域内唯一")){
                String clicked=actions.contains(" VISUAL_OUTCOME_PANEL_VISIBLE：")?"底部关闭按钮已点击，面板仍可见"
                    :actions.contains(" VISUAL_OUTCOME_PANEL_NOT_SEEN：")?"底部关闭按钮已点击，复查未再看到面板"
                    :"底部关闭按钮已点击，关闭结果待核实";
                lower=stepLabel(actionTime,completed?clicked:rejected?"底部关闭点击未完成":
                    submitted||actions.contains(" NATIVE_ACCEPTED：")?"底部关闭已提交":"已识别底部关闭按钮");
            }
        }
        List<String> steps=new ArrayList<>(2);
        if(!upper.isEmpty())steps.add(upper);
        if(!lower.isEmpty())steps.add(lower);
        return steps;
    }
    private static int nearbyActionSeconds(String sample,String action){
        int sampledAt=clockSeconds(sample,6),actedAt=clockSeconds(action,11);
        if(sampledAt<0||actedAt<0||!action.substring(5,10).equals(sample.substring(0,5)))return -1;
        int age=clockGap(sampledAt,actedAt);
        return age>=0&&age<=BILI_REPORT_SECONDS?actedAt:-1;
    }
    private static int clockSeconds(String value,int offset){
        if(value.length()<offset+8||value.charAt(offset+2)!=':'||value.charAt(offset+5)!=':')return -1;
        try {
            int hour=Integer.parseInt(value.substring(offset,offset+2)),minute=Integer.parseInt(value.substring(offset+3,offset+5));
            int second=Integer.parseInt(value.substring(offset+6,offset+8));
            return hour>=0&&hour<24&&minute>=0&&minute<60&&second>=0&&second<60?hour*3600+minute*60+second:-1;
        } catch(NumberFormatException ignored){return -1;}
    }
    private static int clockGap(int later,int earlier){return Math.floorMod(later-earlier+43200,86400)-43200;}
    private static String stepLabel(String line,String label){return line.substring(0,8)+"  "+label;}
    private static String recognitionSummary(String result) {
        if(result.startsWith("画面识别："))result=result.substring("画面识别：".length());
        if(result.isEmpty())return "暂无识别记录";
        if(result.contains("等待同窗口新画面")){
            if(result.contains("广告面板"))return "已识别广告面板，等待确认关闭按钮";
            if(result.contains("取消"))return "已识别广告预告，等待确认取消按钮";
            return "已识别目标，等待确认";
        }
        if(result.contains("前台应用变化")||result.contains("前台切换到")){
            if(result.contains("com.miui.screenshot"))return "截屏界面出现，暂停检查";
            if(result.contains(".systemui"))return "系统界面出现，暂停检查";
            return "已切换应用，暂停检查";
        }
        if(result.contains("同应用窗口已替换")||result.contains("候选刷新失败")||result.contains("按钮位置变化"))
            return "页面或按钮已变化，未点击";
        if(result.contains("画面过期")||result.contains("帧过期"))return "画面过期或尺寸变化，未点击";
        if(result.contains("显示尺寸变化")||result.contains("显示屏变化"))return "显示区域已变化，未点击";
        if(result.startsWith("BILI_PANEL_LOADING"))return "等底部面板显示广告标识";
        if(result.contains("已匹配标题栏")&&result.contains("广告面板"))return "认到面板，未确认是广告";
        if(result.contains("取消候选附近未匹配展示广告")||result.contains("未确认秒后"))return "倒计时没认清，未按取消";
        if(result.contains("未匹配取消字形"))return "未认到广告预告的取消按钮";
        if(result.startsWith("未定位到目标"))return "未识别到可操作的广告按钮";
        if(result.startsWith("画面复查未再匹配广告目标"))return "复查未见原广告按钮";
        if(result.startsWith("VISUAL_PAIR_CAPTURE"))return "正在复查广告按钮";
        if(result.startsWith("VISUAL_REFRESH"))return "重新读取当前广告画面";
        if(result.startsWith("SCREENSHOT_ERROR"))return "系统暂时无法读取画面";
        if(result.startsWith("VISUAL_PAIR_CANCELLED")||result.startsWith("画面校验取消"))return "无法确认当前页面，未点击";
        if(result.startsWith("VISUAL_CANCELLED"))return result.contains("控件树未确认绘制层")
            ?"底部广告已识别，控件检查未通过，未点击":"未确认当前广告按钮，未点击";
        if(result.startsWith("手势已完成"))return "已点击，等待确认";
        int end=result.indexOf('；');
        if(end>=0)result=result.substring(0,end);
        return result.length()<=60?result:result.substring(0,60)+"…";
    }
    private static String actionSummary(String actions) {
        if(actions.startsWith("同应用其他窗口"))return "";
        String[] lines=actions.split("\n");
        for(int i=lines.length-1;i>=0;i--){
            String line=lines[i];int start=line.indexOf(' '),end=line.indexOf('：');
            if(start<0||end<=start)continue;
            switch(line.substring(start+1,end)){
                case "REVIEW_TARGET_GONE":return "复查未见原广告按钮";
                case "VISUAL_OUTCOME_UNVERIFIED":return "已点击，关闭结果未核实";
                case "GESTURE_COMPLETED":case "VISUAL_GESTURE_COMPLETED":return "已点击，等待确认";
                case "GESTURE_CANCELLED":case "VISUAL_GESTURE_CANCELLED":return "点击被系统取消";
                case "GESTURE_REJECTED":case "VISUAL_GESTURE_REJECTED":case "NATIVE_REJECTED":return "系统未接受点击";
                case "GESTURE_SUBMITTED":case "VISUAL_GESTURE_SUBMITTED":case "NATIVE_ACCEPTED":
                case "NATIVE_FALLBACK_ACCEPTED":case "BILI_NOTICE_NATIVE":return "已提交点击，等待确认";
            }
        }
        return "";
    }
    private void selectReading() {
        java.util.List<ReadingHistory.Entry> pages=recentReadings().entries();
        String[] labels=new String[pages.size()+1];labels[0]="最近识别到的广告";
        for(int i=0;i<pages.size();i++) {
            ReadingHistory.Entry e=pages.get(i);int end=e.report.indexOf('\n');
            labels[i+1]=appLabel(e.pkg)+"\n"+(end<0?"":e.report.substring(0,end));
        }
        ListView list=new ListView(this);
        list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){
            @Override public View getView(int position,View recycled,ViewGroup parent){
                TextView row=(TextView)super.getView(position,recycled,parent);
                row.setTextColor(INK);row.setTextSize(15);return row;
            }
        });
        LinearLayout footer=column();
        Dialog dialog=panel("最近应用","最近 8 个应用，只有窗口消息时还未完成识别",list,footer);
        list.setOnItemClickListener((parent,row,index,id)-> {
            dialog.dismiss();
            if(index==0)showPage(monitoredReport(SkipService.connected?SkipService.adDiagnostic:prefs.getString("ad_trace",SkipService.adDiagnostic)));
            else showPage(pages.get(index-1).report);
        });
        actionRow(footer,"复制全部",()-> {
            StringBuilder all=new StringBuilder();for(ReadingHistory.Entry e:pages)all.append(pageReport(e.report)).append("\n\n");
            copy(all.length()==0?"尚无最近应用记录\n"+SkipService.watchDiagnostic:all.toString());
        },"关闭",dialog::dismiss,true);
    }
    private void appDetails() {
        try {startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
        catch(Exception e){toast("请在系统设置中找到 JUMP 轻跳的应用详情");}
    }
    private void autoStartSettings() {
        if(!"Xiaomi".equalsIgnoreCase(Build.MANUFACTURER)&&!"Redmi".equalsIgnoreCase(Build.MANUFACTURER)) {
            toast("请在应用设置中允许自启动或后台运行");appDetails();return;
        }
        Intent intent=new Intent().setComponent(new ComponentName("com.miui.securitycenter","com.miui.permcenter.autostart.AutoStartManagementActivity"));
        try {startActivity(intent);}
        catch(Exception e){toast("请在应用设置中允许自启动或后台运行");appDetails();}
    }
    private void copy(String value){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("JUMP 诊断",value));toast("已复制");}
    private void toast(String value){Toast.makeText(this,value,Toast.LENGTH_LONG).show();}
}
