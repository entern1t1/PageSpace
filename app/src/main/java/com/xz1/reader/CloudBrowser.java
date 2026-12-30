package com.xz1.reader;

import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.IOException;
import java.util.*;
import okhttp3.HttpUrl;

/** Live, one-directory-at-a-time view of the existing reader WebDAV account. */
final class CloudBrowser {
 final MainActivity a;
 HttpUrl current;
 Dav connection;
 List<Dav.Item> rows=Collections.emptyList();
 CloudBrowser(MainActivity a){this.a=a;}
 void open(){if(a.busy)return;if(a.dav==null){a.connect(this::open);return;}if(!a.online()){a.message("当前离线，书架中的已缓存书籍仍可阅读。联网后可浏览云端目录。");return;}Dav c=a.dav;HttpUrl folder=connection==c&&current!=null&&c.safe(current)?current:c.root;load(c,folder);}
 static boolean visible(Dav c,Dav.Item item){return item!=null&&c.safe(item.url)&&(item.folder?!item.name.equals(ProgressSync.DIR):Dav.format(item.name)!=null);}
 static List<Dav.Item> sorted(Dav c,List<Dav.Item> input){ArrayList<Dav.Item> out=new ArrayList<>();for(Dav.Item i:input)if(visible(c,i))out.add(i);out.sort(Comparator.comparing((Dav.Item i)->!i.folder).thenComparing(i->i.name,String.CASE_INSENSITIVE_ORDER));return out;}
 static List<Dav.Item> filter(List<Dav.Item> input,String query){String q=query.trim().toLowerCase(Locale.ROOT);if(q.isEmpty())return new ArrayList<>(input);ArrayList<Dav.Item> out=new ArrayList<>();for(Dav.Item i:input)if(i.name.toLowerCase(Locale.ROOT).contains(q))out.add(i);return out;}
 static HttpUrl parent(Dav c,HttpUrl folder){if(!c.safe(folder)||folder.equals(c.root))return c.root;List<String> parts=Dav.parts(folder),base=Dav.parts(c.root);if(parts.size()<=base.size())return c.root;HttpUrl.Builder b=c.root.newBuilder();for(int k=base.size();k<parts.size()-1;k++)b.addPathSegment(parts.get(k));HttpUrl result=b.build();if(!result.encodedPath().endsWith("/"))result=result.newBuilder().addPathSegment("").build();return c.safe(result)?result:c.root;}
 static String displayPath(Dav c,HttpUrl folder){List<String> base=Dav.parts(c.root),path=Dav.parts(folder);if(path.size()<=base.size())return "全部分类";return String.join(" / ",path.subList(base.size(),path.size()));}
 void load(Dav c,HttpUrl folder){if(c!=a.dav||a.busy||!c.safe(folder)||!folder.encodedPath().endsWith("/"))return;List<Dav.Item>[] result=new List[]{null};a.job("读取云端目录…",()->result[0]=sorted(c,c.list(folder)),()->{if(c!=a.dav||!a.foreground)return;connection=c;current=folder;rows=result[0];show();},err->{new MaterialAlertDialogBuilder(a).setTitle("目录读取失败").setMessage("已保存的账号和本地书籍不变。"+err).setNegativeButton("关闭",null).setNeutralButton("根目录",(d,w)->load(c,c.root)).setPositiveButton("重试",(d,w)->load(c,folder)).show();});}
 void show(){final Dav c=connection;final HttpUrl folder=current;if(c==null||c!=a.dav||folder==null||a.isFinishing()||a.isDestroyed())return;
  LinearLayout box=a.vertical();box.setPadding(a.dp(18),a.dp(4),a.dp(18),a.dp(8));
  TextView where=a.label(displayPath(c,folder),14,a.muted);where.setMaxLines(3);where.setPadding(0,a.dp(6),0,a.dp(6));box.addView(where);
  LinearLayout tools=a.row();box.addView(tools,-1,a.dp(48));
  EditText search=new EditText(a);search.setSingleLine(true);search.setTextSize(14);search.setHint("搜索当前目录");search.setHintTextColor(a.muted);search.setPadding(a.dp(12),0,a.dp(12),0);search.setBackground(a.panelShape(a.surface,20));box.addView(search,-1,a.dp(44));
  TextView count=a.label("",12,a.muted);count.setPadding(0,a.dp(8),0,a.dp(4));box.addView(count);
  ListView list=new ListView(a);list.setDividerHeight(0);list.setVerticalScrollBarEnabled(false);int max=Math.max(a.dp(150),Math.min(a.dp(340),a.getResources().getDisplayMetrics().heightPixels-a.dp(360)));box.addView(list,-1,max);
  final ArrayList<Dav.Item> filtered=new ArrayList<>(rows);BaseAdapter adapter=new BaseAdapter(){public int getCount(){return filtered.size();}public Object getItem(int p){return filtered.get(p);}public long getItemId(int p){return p;}public View getView(int pos,View reused,ViewGroup parent){LinearLayout row;if(reused instanceof LinearLayout)row=(LinearLayout)reused;else{row=a.row();row.setPadding(0,a.dp(7),0,a.dp(7));TextView icon=a.label("",20,a.green);icon.setGravity(Gravity.CENTER);row.addView(icon,a.dp(40),a.dp(44));LinearLayout col=a.vertical();row.addView(col,new LinearLayout.LayoutParams(0,-2,1));TextView title=a.label("",15,a.ink);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);col.addView(title);TextView extra=a.label("",12,a.muted);col.addView(extra);TextView arrow=a.label("›",20,a.muted);arrow.setGravity(Gravity.CENTER);row.addView(arrow,a.dp(24),a.dp(44));}Dav.Item item=filtered.get(pos);((TextView)row.getChildAt(0)).setText(item.folder?"▰":"▤");LinearLayout col=(LinearLayout)row.getChildAt(1);((TextView)col.getChildAt(0)).setText(item.name);Book book=item.folder?null:a.store.remote(item.url.toString());((TextView)col.getChildAt(1)).setText(item.folder?"文件夹":book!=null&&book.offline()?"已离线 · 原文件可导出":Dav.format(item.name).toUpperCase(Locale.ROOT)+" · 云端");return row;}};
  list.setAdapter(adapter);Runnable countText=()->count.setText(filtered.isEmpty()?"此目录没有匹配的书籍或文件夹":"共 "+filtered.size()+" 项");countText.run();
  AlertDialog dialog=new MaterialAlertDialogBuilder(a).setTitle("云端书库").setView(box).setNegativeButton("关闭",null).setNeutralButton("导入书籍",(d,w)->new MaterialAlertDialogBuilder(a).setTitle("导入并自动分类").setItems(new String[]{"选择文件","选择文件夹书籍"},(x,k)->{if(k==0)a.pick();else a.pickFolder();}).setNegativeButton("取消",null).show()).create();
  View up=a.action("上一级",()->{dialog.dismiss();load(c,parent(c,folder));});up.setEnabled(!folder.equals(c.root));up.setAlpha(up.isEnabled()?1f:.35f);tools.addView(up,a.weight());tools.addView(a.action("根目录",()->{dialog.dismiss();load(c,c.root);}),a.weight());tools.addView(a.action("刷新",()->{dialog.dismiss();load(c,folder);}),a.weight());tools.addView(a.action("新建文件夹",()->{dialog.dismiss();newFolder(c,folder);}),new LinearLayout.LayoutParams(0,-2,1.45f));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int co,int af){}public void onTextChanged(CharSequence s,int st,int before,int count){filtered.clear();filtered.addAll(filter(rows,s.toString()));adapter.notifyDataSetChanged();countText.run();}public void afterTextChanged(Editable e){}});
  list.setOnItemClickListener((v,row,pos,id)->{if(a.busy)return;Dav.Item item=filtered.get(pos);dialog.dismiss();if(item.folder)load(c,item.url);else select(c,item);});
  dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);box.setFocusableInTouchMode(true);box.requestFocus();
 }
 void newFolder(Dav c,HttpUrl folder){EditText name=new EditText(a);name.setSingleLine(true);name.setHint("文件夹名称");name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});AlertDialog d=new MaterialAlertDialogBuilder(a).setTitle("新建文件夹").setMessage("将在「"+displayPath(c,folder)+"」下创建，不会覆盖已有文件夹或文件。 ").setView(name).setNegativeButton("取消",(x,w)->show()).setPositiveButton("创建",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=name.getText().toString().trim();if(!BookMetadata.validSegment(value)||value.startsWith(".")){name.setError("请输入有效的普通文件夹名称");return;}d.dismiss();a.job("创建云端文件夹…",()->c.createFolder(folder,value),()->load(c,folder),err->{new MaterialAlertDialogBuilder(a).setTitle("创建未完成").setMessage(err).setPositiveButton("返回目录",(z,w)->load(c,folder)).show();});}));d.show();}
 void select(Dav c,Dav.Item item){if(c!=a.dav||a.busy)return;Book existing=a.store.remote(item.url.toString());if(existing!=null){actions(existing);return;}Book[] result=new Book[1];a.job("添加到书架…",()->{result[0]=a.rememberCloudBook(c,item);a.store.save();},()->actions(result[0]));}
 void actions(Book b){if(b==null)return;new MaterialAlertDialogBuilder(a).setTitle(b.title).setItems(new String[]{"阅读","下载并离线保留","导出原文件","编辑书籍信息 / 分类","删除书籍…"},(d,w)->{switch(w){case 0:a.open(b);break;case 1:a.keepOffline(b);break;case 2:a.exportBook(b);break;case 3:a.editBookInfo(b);break;case 4:a.deleteOptions(b);break;}}).setNegativeButton("返回目录",(d,w)->show()).show();}
}
