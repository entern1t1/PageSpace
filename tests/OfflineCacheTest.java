package com.xz1.reader;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
final class OfflineCacheTest{
 static int checks=0;
 static void ok(boolean b){if(!b)throw new AssertionError();checks++;}
 static final String AUTO="0123456789abcdef0123456789abcdef",MANUAL="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",OLD="bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("synthetic-reader-cache-").toFile();
  byte[] novel={1,2,3,4,5};File book=new File(root,AUTO+".epub"),part=new File(root,AUTO+".epub.part");
  OfflineCache.write(root,AUTO,"epub",new ByteArrayInputStream(novel),novel.length);
  ok(book.isFile()&&!part.exists());ok(Arrays.equals(novel,Files.readAllBytes(book.toPath())));
  OfflineCache.write(root,MANUAL,"pdf",new ByteArrayInputStream(novel),novel.length);
  OfflineCache.write(root,OLD,"epub",new ByteArrayInputStream(novel),-1);
  ok(OfflineCache.eligible(true,true,true,false));ok(!OfflineCache.eligible(false,true,true,false));ok(!OfflineCache.eligible(true,true,false,false));ok(!OfflineCache.eligible(true,true,true,true));ok(!OfflineCache.eligible(true,false,true,false));
  try{OfflineCache.write(root,AUTO,"epub",new ByteArrayInputStream(new byte[]{6,7}),3);throw new AssertionError();}catch(IOException e){checks++;}
  ok(!part.exists()&&Arrays.equals(novel,Files.readAllBytes(book.toPath())));
  try{OfflineCache.write(root,AUTO,"epub",new ByteArrayInputStream(new byte[0]),-1);throw new AssertionError();}catch(IOException e){checks++;}
  ok(!part.exists()&&Arrays.equals(novel,Files.readAllBytes(book.toPath())));
  try{OfflineCache.write(root,AUTO,"epub",new InputStream(){public int read()throws IOException{throw new IOException("simulated failed transfer");}},-1);throw new AssertionError();}catch(IOException e){checks++;}
  ok(!part.exists()&&Arrays.equals(novel,Files.readAllBytes(book.toPath())));
  File extract=new File(root,AUTO+"-epub"),page=new File(extract,"page.xhtml"),cover=new File(root,AUTO+".front.jpg"),catalog=new File(root,"catalog.json");
  ok(extract.mkdir());Files.write(page.toPath(),novel);Files.write(cover.toPath(),novel);byte[] progress="{\"chapter\":9,\"scroll\":12,\"seconds\":50}".getBytes();Files.write(catalog.toPath(),progress);
  ok(OfflineCache.size(root,AUTO,"epub")==10);
  try{OfflineCache.clear(root,AUTO,"epub",new File(root,MANUAL+".pdf").getPath());throw new AssertionError();}catch(IOException e){checks++;}
  ok(book.isFile()&&page.isFile());
  OfflineCache.clear(root,AUTO,"epub",book.getPath());ok(!book.exists()&&!extract.exists());ok(new File(root,MANUAL+".pdf").isFile()&&new File(root,OLD+".epub").isFile());ok(cover.isFile()&&Arrays.equals(progress,Files.readAllBytes(catalog.toPath())));
  OfflineCache.write(root,AUTO,"epub",new ByteArrayInputStream(novel),novel.length);ok(book.isFile());
  for(File f:root.listFiles())if(!f.delete())throw new IOException("test cleanup failed");ok(root.delete());
  System.out.println(checks+" synthetic durable cache checks passed.");
 }
}