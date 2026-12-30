package com.xz1.reader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
final class EpubContentsTest {
 static int checks;static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);checks++;}
 static File write(File base,String path,String text)throws Exception{File f=new File(base,path);f.getParentFile().mkdirs();Files.write(f.toPath(),text.getBytes(StandardCharsets.UTF_8));return f;}
 static void pack(File root,String navProps,String toc)throws Exception {
  write(root,"META-INF/container.xml","<?xml version='1.0'?><container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile full-path='OPS/package.opf'/></rootfiles></container>");
  write(root,"OPS/package.opf","<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='nav' href='nav.xhtml' media-type='application/xhtml+xml' properties='"+navProps+"'/><item id='ncx' href='old.ncx' media-type='application/x-dtbncx+xml'/></manifest><spine toc='"+toc+"'/></package>");
 }
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("epub-toc-fixture-").toFile();ArrayList<File> chapters=new ArrayList<>();
  chapters.add(write(root,"OPS/A one.xhtml","<html><head><title>Book</title></head><body><h1>第一章 &amp; 开始</h1></body></html>"));
  chapters.add(write(root,"OPS/B.xhtml","<html><head><title>第二章题目</title></head></html>"));
  chapters.add(write(root,"OPS/C.xhtml","<html><body><p>Only paragraph</p></body></html>"));
  pack(root,"nav","ncx");
  write(root,"OPS/nav.xhtml","<!DOCTYPE html><html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><body><nav epub:type='landmarks'><ol><li><a href='C.xhtml'>位置标记</a></li></ol></nav><nav epub:type='toc'><ol><li><a href='A%20one.xhtml#start%20here'> 第 一 章 </a><ol><li><a href='B.xhtml#next+part'>子节</a></li></ol></li><li><span>分组标题</span><ol><li><a href='C.xhtml'>第三章</a></li></ol></li><li><a href='https://bad.invalid/test'>External</a></li><li><a href='../../escape.xhtml'>Escape</a></li></ol></nav></body></html>");
  List<EpubContents.Entry> a=EpubContents.read(root,chapters);
  check(a.size()==4,"actual toc only, unsafe refs skipped");
  check(a.get(0).chapter==0&&a.get(0).fragment.equals("start here")&&a.get(0).depth==0&&a.get(0).title.equals("第 一 章"),"encoded chapter and fragment");
  check(a.get(1).chapter==1&&a.get(1).depth==1&&a.get(1).fragment.equals("next+part"),"nested plus fragment");
  check(a.get(2).title.equals("分组标题")&&a.get(2).chapter==2&&a.get(2).depth==0,"group heading preserved");
  check(a.get(3).depth==1&&a.get(3).title.equals("第三章"),"nested group child");
  write(root,"OPS/nav.xhtml","<html xmlns='http://www.w3.org/1999/xhtml'><body><nav role='doc-toc'><ol><li><a href='https://bad.invalid'>bad</a></li></ol></nav></body></html>");
  write(root,"OPS/old.ncx","<?xml version='1.0'?><!DOCTYPE ncx PUBLIC '-//NISO//DTD ncx 2005-1//EN' 'http://external.invalid/ncx.dtd'><ncx xmlns='http://www.daisy.org/z3986/2005/ncx/'><navMap><navPoint><navLabel><text>第一部分</text></navLabel><content src='A%20one.xhtml'/><navPoint><navLabel><text>下一节</text></navLabel><content src='B.xhtml#heading'/></navPoint></navPoint></navMap></ncx>");
  a=EpubContents.read(root,chapters);check(a.size()==2,"NCX fallback");
  check(a.get(0).title.equals("第一部分")&&a.get(1).depth==1&&a.get(1).fragment.equals("heading"),"NCX nested label anchor");
  write(root,"OPS/nav.xhtml","<!DOCTYPE html [<!ENTITY evil SYSTEM 'file:///etc/passwd'>]><html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><nav epub:type='toc'><ol><li><a href='A%20one.xhtml'>&evil;</a></li></ol></nav></html>");
  write(root,"OPS/old.ncx","<!DOCTYPE ncx [<!ENTITY x 'malicious'>]><ncx>&x;</ncx>");
  a=EpubContents.read(new Epub(root,chapters));check(a.size()==3,"malicious XML -> fallback");
  check(a.get(0).title.equals("第一章 & 开始"),"fallback h1 decoded HTML entity");
  check(a.get(1).title.equals("第二章题目"),"fallback document title");
  check(a.get(2).title.equals("第 3 章"),"fallback generic page");
  check(a.get(2).fragment.isEmpty()&&a.get(2).depth==0,"fallback fields");
  check(EpubContents.resolve(root,new File(root,"OPS"),"A%20one.xhtml").equals(chapters.get(0).getCanonicalFile()),"same local resolved path");
  try{EpubContents.resolve(root,new File(root,"OPS"),"..%2f..%2foutside");throw new AssertionError("escaped root");}catch(IOException ok){checks++;}
  File oversized=write(root,"OPS/large.xhtml","");try(RandomAccessFile f=new RandomAccessFile(oversized,"rw")){f.setLength(EpubContents.MAX_XML+1L);}try{EpubContents.xml(oversized);throw new AssertionError("oversized accepted");}catch(IOException ok){checks++;}
  System.out.println(checks+" EPUB contents checks passed");
 }
}
