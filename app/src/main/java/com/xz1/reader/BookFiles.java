package com.xz1.reader;
import java.io.*;
import java.nio.file.Files;
final class BookFiles {
 static String basename(String id,String format)throws IOException{
  if(id==null||!id.matches("[a-f0-9]{32}|[a-f0-9]{64}")||!("epub".equals(format)||"pdf".equals(format)))throw new IOException("书籍本地路径无效");
  return id+"."+format;
 }
 static void remove(File root,String id,String format,String recorded,boolean removeThumbnail)throws IOException{
  String name=basename(id,format);File base=root.getCanonicalFile(),book=new File(base,name);
  if(recorded!=null&&!recorded.isEmpty()&&!new File(recorded).getCanonicalFile().equals(book.getCanonicalFile()))throw new IOException("书籍路径不符，未删除原文件");
  erase(base,new File(base,id+"-epub"));
  erase(base,new File(base,name+".part"));
  erase(base,book);
  if(removeThumbnail)erase(base,new File(base,id+".front.jpg"));
 }
 static void thumbnail(File root,String id,String format)throws IOException{basename(id,format);File base=root.getCanonicalFile();erase(base,new File(base,id+".front.jpg"));}
 private static void erase(File root,File file)throws IOException{
  File parent=file.getParentFile().getCanonicalFile();String rootName=root.getCanonicalPath();String parentName=parent.getPath();
  if(!parentName.equals(rootName)&&!parentName.startsWith(rootName+File.separator))throw new IOException("删除路径超出本书缓存范围");
  if(Files.isSymbolicLink(file.toPath())){if(!file.delete())throw new IOException("无法删除链接");return;}
  if(!file.exists())return;File canonical=file.getCanonicalFile();
  if(!canonical.getPath().startsWith(rootName+File.separator))throw new IOException("删除路径无效");
  if(canonical.isDirectory()){File[] children=canonical.listFiles();if(children==null)throw new IOException("无法读取书籍缓存");for(File child:children)erase(root,child);}
  if(!canonical.delete())throw new IOException("无法删除书籍缓存");
 }
}