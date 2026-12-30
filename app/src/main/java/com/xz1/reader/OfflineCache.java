package com.xz1.reader;
import java.io.*;
import java.nio.file.Files;
/** Durable, explicitly removable copies of cloud books; no automatic purge. */
final class OfflineCache {
 static final long MAX=1024L*1024*1024;
 static boolean eligible(boolean auto,boolean offline,boolean remote,boolean pending){return auto&&offline&&remote&&!pending;}
 static void write(File root,String id,String format,InputStream in,long expected)throws IOException{
  File dest=new File(root,BookFiles.basename(id,format)),part=new File(root,dest.getName()+".part");
  if(expected>MAX)throw new IOException("文件超过大小限制");
  if(expected==0)throw new IOException("文件为空");
  if(expected>0&&expected>root.getUsableSpace())throw new IOException("存储空间不足，原有书籍未删除");
  try{
   long count=0;byte[] data=new byte[32768];int read;
   try(FileOutputStream out=new FileOutputStream(part)){
    while((read=in.read(data))!=-1){count+=read;if(count>MAX)throw new IOException("文件超过大小限制");out.write(data,0,read);}
    if(count==0)throw new IOException("文件为空");
    if(expected>=0&&count!=expected)throw new IOException("下载未完成，请重试");
    out.getFD().sync();
   }
   if(!part.renameTo(dest))throw new IOException("文件写入失败，检查剩余空间");
  }finally{part.delete();}
 }
 static void clear(File root,String id,String format,String recorded)throws IOException{BookFiles.remove(root,id,format,recorded,false);}
 static long size(File root,String id,String format){try{String basename=BookFiles.basename(id,format);return tree(new File(root,basename))+tree(new File(root,id+"-epub"));}catch(IOException e){return 0;}}
 private static long tree(File file){if(Files.isSymbolicLink(file.toPath()))return 0;if(file.isFile())return file.length();long n=0;File[] children=file.listFiles();if(children!=null)for(File c:children)n+=tree(c);return n;}
}