package com.xz1.reader;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

public final class AboutActivity extends AppCompatActivity {
 static final String PROFILE="https://github.com/entern1t1";
 static final String PROJECT=PROFILE+"/PageSpace";
 static final String UPDATES=PROJECT+"/releases";
 static final String LICENSE=PROJECT+"/blob/main/LICENSE";
 int paper,card,ink,muted,accent;
 static String version(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){return "";}}
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
 LinearLayout line(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 RippleDrawable ripple(int base,int radius){return new RippleDrawable(ColorStateList.valueOf(0x2085a7ec),shape(base,radius),shape(0xffffffff,radius));}
 LinearLayout.LayoutParams layout(int w,int h){return new LinearLayout.LayoutParams(w,h);}
 LinearLayout.LayoutParams block(){LinearLayout.LayoutParams p=layout(-1,-2);p.topMargin=dp(14);return p;}
 LinearLayout card(){LinearLayout c=column();c.setPadding(dp(18),dp(16),dp(18),dp(16));c.setBackground(shape(card,24));return c;}
 void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"未找到可打开链接的浏览器",Toast.LENGTH_SHORT).show();}}
 void link(LinearLayout box,String title,String subtitle,String url){linkAction(box,title,subtitle,()->open(url));} void linkAction(LinearLayout box,String title,String subtitle,Runnable action){
  LinearLayout row=line(),words=column();row.setPadding(dp(10),dp(12),dp(10),dp(12));row.setBackground(ripple(card,18));
  words.addView(text(title,16,ink,true));TextView hint=text(subtitle,12,muted,false);hint.setPadding(0,dp(4),0,0);words.addView(hint);row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
  TextView arrow=text("↗",21,accent,true);arrow.setGravity(Gravity.CENTER);row.addView(arrow,layout(dp(36),dp(40)));row.setOnClickListener(v->action.run());row.setContentDescription(title+"，"+subtitle);box.addView(row,layout(-1,-2));
 }
 @Override public void onCreate(Bundle saved){getDelegate().setLocalNightMode(getSharedPreferences("appearance",0).getInt("mode",AppCompatDelegate.MODE_NIGHT_YES));super.onCreate(saved);
  boolean dark=(getResources().getConfiguration().uiMode&48)==32;paper=dark?0xff17191e:0xffeff2f7;card=dark?0xff22252c:0xffffffff;ink=dark?0xffeef1f6:0xff1c2638;muted=dark?0xffadb7c8:0xff657185;accent=dark?0xff96b4ff:0xff365cad;
  getWindow().setStatusBarColor(paper);getWindow().setNavigationBarColor(paper);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  LinearLayout root=column();root.setBackgroundColor(paper);root.setPadding(dp(18),dp(8),dp(18),0);
  LinearLayout toolbar=line();TextView back=text("‹",29,ink,true);back.setGravity(Gravity.CENTER);back.setBackground(ripple(card,24));back.setContentDescription("返回");back.setOnClickListener(v->finish());toolbar.addView(back,layout(dp(48),dp(48)));TextView title=text("关于页间",28,ink,true);title.setPadding(dp(12),0,0,0);toolbar.addView(title);root.addView(toolbar,layout(-1,dp(60)));
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);LinearLayout body=column();body.setPadding(0,0,0,dp(30));sc.addView(body,layout(-1,-2));root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout hero=card();ImageView logo=new ImageView(this);logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));logo.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams lp=layout(dp(74),dp(74));lp.gravity=Gravity.CENTER;lp.topMargin=dp(6);hero.addView(logo,lp);
  TextView name=text("页间",26,ink,true);name.setGravity(Gravity.CENTER);name.setPadding(0,dp(10),0,0);hero.addView(name);
  TextView ver=text("版本 "+version(this),14,accent,true);ver.setGravity(Gravity.CENTER);ver.setPadding(0,dp(4),0,dp(8));hero.addView(ver);
  TextView note=text("留一点时间给阅读。",14,muted,false);note.setGravity(Gravity.CENTER);hero.addView(note);body.addView(hero,block());
  LinearLayout dev=card();dev.addView(text("开发者",13,muted,true));LinearLayout profile=line();profile.setPadding(dp(6),dp(12),dp(6),dp(8));profile.setBackground(ripple(card,18));ImageView avatar=new ImageView(this);avatar.setImageResource(R.drawable.developer_avatar);avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);avatar.setBackground(shape(card,40));avatar.setClipToOutline(true);profile.addView(avatar,layout(dp(58),dp(58)));LinearLayout fields=column();fields.setPadding(dp(15),0,0,0);fields.addView(text("entern1t1",19,ink,true));fields.addView(text("GitHub 个人主页",13,accent,false));profile.addView(fields,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("↗",21,accent,true);profile.addView(arrow);profile.setOnClickListener(v->open(PROFILE));profile.setContentDescription("entern1t1，GitHub 个人主页");dev.addView(profile);body.addView(dev,block());
  LinearLayout resources=card();resources.addView(text("项目与更新",13,muted,true));link(resources,"项目主页","github.com/entern1t1/PageSpace",PROJECT);linkAction(resources,"检查更新","查找新版本并下载",()->ReleaseUpdater.check(this,"PageSpace",true));link(resources,"更新记录与下载","查看 GitHub Releases",UPDATES);link(resources,"许可证","PolyForm Noncommercial 1.0.0 · 非商业用途",LICENSE);body.addView(resources,block());
  setContentView(root);
 }
}