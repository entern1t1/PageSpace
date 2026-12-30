package com.xz1.reader;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.w3c.dom.*;
import javax.xml.parsers.*;
import org.xml.sax.InputSource;
import java.nio.charset.StandardCharsets;
import android.net.Uri;
final class Epub {
 final File root; final ArrayList<File> chapters=new ArrayList<>(); String title="",author=""; File cover;
 Epub(Store store,Book b)throws Exception{
  root=store.extracted(b).getCanonicalFile();File marker=new File(root,".complete-032");
  if(!marker.exists()){remove(root);if(!root.mkdirs())throw new IOException("不能创建解包目录");
   try(ZipInputStream z=new ZipInputStream(new FileInputStream(b.file))){ZipEntry entry;int count=0;long total=0;while((entry=z.getNextEntry())!=null){if(++count>30000)throw new IOException("EPUB 条目过多");String name=entry.getName().replace('\\','/');
    if(entry.isDirectory()||name.endsWith("/")||name.equals(".")){z.closeEntry();continue;}
    File f;
    try{f=safe(root,name);}catch(IOException e){throw new IOException("解包时发现越界文件，已停止。条目 "+count+" · "+name.substring(0,Math.min(90,name.length())));}
    if(f.equals(marker))throw new IOException("EPUB 包含保留文件名");
    if(!f.getParentFile().isDirectory()&&!f.getParentFile().mkdirs())throw new IOException("解包失败");try(FileOutputStream o=new FileOutputStream(f)){total+=Store.copy(z,o,Math.min(256L*1024*1024,512L*1024*1024-total));}z.closeEntry();}}
   if(!marker.createNewFile())throw new IOException("解包失败");
  }
  Document container=xml(safe(root,"META-INF/container.xml"));Element rf=(Element)container.getElementsByTagNameNS("*","rootfile").item(0);if(rf==null)throw new IOException("EPUB 缺少目录");File opf=relative(root,rf.getAttribute("full-path"));Document d=xml(opf);
  title=first(d,"title");author=first(d,"creator");Map<String,File> manifest=new HashMap<>();String coverId="";
  NodeList metas=d.getElementsByTagNameNS("*","meta");for(int i=0;i<metas.getLength();i++){Element m=(Element)metas.item(i);if(m.getAttribute("name").equals("cover"))coverId=m.getAttribute("content");}
  NodeList items=d.getElementsByTagNameNS("*","item");for(int i=0;i<items.getLength();i++){Element x=(Element)items.item(i);String href=x.getAttribute("href");if(href.isEmpty())continue;File f;try{f=relative(opf.getParentFile(),href);}catch(IOException invalid){continue;}manifest.put(x.getAttribute("id"),f);if(x.getAttribute("properties").contains("cover-image")||(!coverId.isEmpty()&&x.getAttribute("id").equals(coverId)))if(f.isFile())cover=f;}
  NodeList spine=d.getElementsByTagNameNS("*","itemref");for(int i=0;i<spine.getLength();i++){Element x=(Element)spine.item(i);File f=manifest.get(x.getAttribute("idref"));if(f!=null&&f.isFile())chapters.add(f);else if(!"no".equals(x.getAttribute("linear")))throw new IOException("无法定位 EPUB 章节 "+(i+1)+" · "+x.getAttribute("idref"));}
  if(chapters.isEmpty())throw new IOException("无可读章节（不支持 DRM 加密 EPUB）");
 }
 File relative(File base,String href)throws IOException{
  String raw=href.split("[?#]",2)[0].replace('\\','/');
  String decoded=Uri.decode(raw).replace('\\','/');
  File resolved=resolve(base,decoded);
  if(!resolved.isFile()&&!raw.equals(decoded)) {
   File literal=resolve(base,raw);if(literal.isFile())return literal;
  }
  return resolved;
 }
 File resolve(File base,String path)throws IOException{
  if(path.startsWith("//")||path.contains(":")||path.indexOf(0)>=0||path.isEmpty())throw new IOException("无效 EPUB 引用");
  if(path.startsWith("/"))return safe(root,path.substring(1));
  return checked(root,new File(base,path));
 }
 static File checked(File root,File candidate)throws IOException{
  File f=candidate.getCanonicalFile();
  if(!f.getPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("引用超出本书范围");
  return f;
 }
 static File safe(File root,String p)throws IOException{
  p=p.replace('\\','/');
  if(p.startsWith("/")||p.indexOf(0)>=0||p.contains(":"))throw new IOException("无效 EPUB 文件名");
  return checked(root,new File(root,p));
 }
 static Document xml(File f)throws Exception{
  byte[] bytes;try(InputStream in=new FileInputStream(f)){ByteArrayOutputStream out=new ByteArrayOutputStream();Store.copy(in,out,8*1024*1024);bytes=out.toByteArray();}
  String source;if(bytes.length>=2&&((bytes[0]==(byte)0xfe&&bytes[1]==(byte)0xff)||(bytes[0]==(byte)0xff&&bytes[1]==(byte)0xfe)))source=new String(bytes,StandardCharsets.UTF_16);else source=new String(bytes,StandardCharsets.UTF_8);
  if(source.startsWith("\ufeff"))source=source.substring(1);if(source.contains("<!DOCTYPE")||source.contains("<!ENTITY"))throw new IOException("EPUB 元数据含不受支持的 DTD");
  DocumentBuilderFactory x=DocumentBuilderFactory.newInstance();x.setNamespaceAware(true);x.setExpandEntityReferences(false);DocumentBuilder b=x.newDocumentBuilder();b.setEntityResolver((pub,sys)->{throw new org.xml.sax.SAXException("外部实体已禁止");});return b.parse(new InputSource(new StringReader(source)));
 }
 static String first(Document d,String name){Node n=d.getElementsByTagNameNS("*",name).item(0);return n==null?"":n.getTextContent().trim();}
 static void remove(File f){if(f.isDirectory()){File[] fs=f.listFiles();if(fs!=null)for(File x:fs)remove(x);}f.delete();}
}
