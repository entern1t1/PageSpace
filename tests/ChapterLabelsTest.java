package com.xz1.reader;
import java.io.*;import java.nio.file.*;import java.util.*;
final class ChapterLabelsTest {
 static int checks=0;
 static void check(boolean x){if(!x)throw new AssertionError("check "+checks);checks++;}
 static void eq(Object a,Object b){check(Objects.equals(a,b));}
 static File file(File root,String path,String content)throws Exception{File f=new File(root,path);f.getParentFile().mkdirs();Files.writeString(f.toPath(),content);return f;}
 static final String X="<html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'>";
 public static void main(String[] args)throws Exception{
  File root=Files.createTempDirectory("synthetic-chapter-labels").toFile();
  file(root,"META-INF/container.xml","<container><rootfiles><rootfile full-path='OPS/book.opf'/></rootfiles></container>");
  file(root,"OPS/book.opf","<package><manifest><item id='nav' properties='nav' href='nav.xhtml' media-type='application/xhtml+xml'/></manifest><spine/></package>");
  File first=file(root,"OPS/a.xhtml",X+"<head><title>测试书</title></head><body><h1>晨光</h1><h2 id='part a'>河岸</h2><h2 id='part2'>石桥</h2></body></html>");
  File second=file(root,"OPS/b.xhtml",X+"<head><title>通用标题</title></head><body><!-- <h1>错误标题</h1> --><h2>归途 &amp; 风</h2></body></html>");
  File third=file(root,"OPS/c.xhtml",X+"<head><title>尾声</title></head><body><p>原创合成内容。</p></body></html>");
  File fourth=file(root,"OPS/d.xhtml",X+"<body><p>无标题的示例。</p></body></html>");
  List<File> chapters=Arrays.asList(first,second,third,fourth);
  file(root,"OPS/nav.xhtml",X+"<body><nav epub:type='toc'><ol><li><a href='a.xhtml'>晨光</a><ol><li><a href='a.xhtml#part%20a'>河岸</a></li><li><a href='a.xhtml#part2'>石桥</a></li><li><a href='a.xhtml#not-found'>无效锚</a></li></ol></li><li><a href='c.xhtml'>尾声</a></li><li><a href='../../outside.xhtml'>越界</a></li></ol></nav></body></html>");
  EpubContents.Catalog c=EpubContents.catalog(root,chapters);
  eq(c.entries.size(),7);eq(c.entries.get(0).title,"晨光");eq(c.entries.get(1).fragment,"part a");eq(c.entries.get(1).depth,1);eq(c.entries.get(2).title,"石桥");eq(c.entries.get(4).title,"归途 & 风");eq(c.entries.get(5).title,"尾声");eq(c.entries.get(6).title,"第 4 章");
  Map<Integer,Integer> measured=new HashMap<>();measured.put(1,3);measured.put(2,7);
  eq(ChapterLabels.title(c,0,0,measured),"晨光");eq(ChapterLabels.title(c,0,2,measured),"晨光");
  eq(ChapterLabels.title(c,0,3,measured),"河岸");eq(ChapterLabels.title(c,0,6,measured),"河岸");
  eq(ChapterLabels.title(c,0,7,measured),"石桥");eq(ChapterLabels.current(c.entries,0,12,measured),2);
  eq(ChapterLabels.title(c,1,0,measured),"归途 & 风");eq(ChapterLabels.title(c,2,0,measured),"尾声");eq(ChapterLabels.title(c,3,0,measured),"第 4 章");
  eq(ChapterLabels.title(c,0,2,Collections.emptyMap()),"晨光");eq(ChapterLabels.title(null,1,0,measured),"第 2 章");
  // Navigation containing only a later fragment must not report that future title.
  EpubContents.Catalog anchored=new EpubContents.Catalog(List.of(new EpubContents.Entry(0,"后段","part2",1)),c.fallbacks);
  eq(ChapterLabels.current(anchored.entries,0,0,Map.of(0,7)),-1);eq(ChapterLabels.title(anchored,0,0,Map.of(0,7)),"晨光");eq(ChapterLabels.title(anchored,0,7,Map.of(0,7)),"后段");
  // Same page: deeper authored location wins over its parent.
  EpubContents.Catalog tie=new EpubContents.Catalog(List.of(new EpubContents.Entry(0,"父","",0),new EpubContents.Entry(0,"子","part2",2)),c.fallbacks);
  eq(ChapterLabels.current(tie.entries,0,0,Map.of(1,0)),1);
  file(root,"OPS/book.opf","<package><manifest><item id='ncx' href='toc.ncx' media-type='application/x-dtbncx+xml'/></manifest><spine toc='ncx'/></package>");
  file(root,"OPS/toc.ncx","<ncx><navMap><navPoint><navLabel><text>NCX 主章</text></navLabel><content src='a.xhtml'/><navPoint><navLabel><text>NCX 子章</text></navLabel><content src='a.xhtml#part2'/></navPoint></navPoint></navMap></ncx>");
  EpubContents.Catalog ncx=EpubContents.catalog(root,chapters);eq(ncx.entries.get(0).title,"NCX 主章");eq(ncx.entries.get(1).title,"NCX 子章");eq(ncx.entries.get(1).fragment,"part2");eq(ChapterLabels.title(ncx,0,8,Map.of(1,7)),"NCX 子章");eq(ncx.entries.get(2).title,"归途 & 风");
  file(root,"OPS/book.opf","<package><manifest/><spine/></package>");EpubContents.Catalog fallback=EpubContents.catalog(root,chapters);eq(fallback.entries.size(),4);eq(fallback.entries.get(1).title,"归途 & 风");eq(fallback.entries.get(2).title,"尾声");
  // Mock source no genuine named title, generic label only.
  eq(fallback.entries.get(3).title,"第 4 章");
  System.out.println(checks+" synthetic EPUB title, hierarchy, safety, and current-location checks passed");
 }
}
