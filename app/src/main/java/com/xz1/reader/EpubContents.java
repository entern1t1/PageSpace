package com.xz1.reader;

import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import org.xml.sax.*;

/** Bounded EPUB navigation reader; all resources are resolved only within the extracted book. */
final class EpubContents {
 static final int MAX_XML=2*1024*1024, MAX_HEAD=64*1024, MAX_TITLE=180, MAX_DEPTH=24, MAX_ENTRIES=12000;
 static final long MAX_FALLBACK_BYTES=12L*1024*1024;
 static final String EPUB_NS="http://www.idpf.org/2007/ops";
 static final class Entry {
  final int chapter,depth;final String title,fragment;
  Entry(int c,String t,String f,int d){chapter=c;title=t;fragment=f;depth=d;}
 }
 static final class Catalog {
  final List<Entry> entries,fallbacks;
  Catalog(List<Entry> entries,List<Entry> fallbacks){this.entries=entries;this.fallbacks=fallbacks;}
  String fallbackTitle(int chapter){return chapter>=0&&chapter<fallbacks.size()?fallbacks.get(chapter).title:"第 "+(chapter+1)+" 章";}
 }
 static List<Entry> read(Epub e){return read(e.root,e.chapters);}
 static List<Entry> read(File root,List<File> chapters){return catalog(root,chapters).entries;}
 static Catalog catalog(Epub e){return catalog(e.root,e.chapters);}
 static Catalog catalog(File root,List<File> chapters){
  List<Entry> navigation=readNavigation(root,chapters), fallback=fallback(chapters);
  return new Catalog(complete(navigation,fallback),fallback);
 }
 static List<Entry> complete(List<Entry> navigation,List<Entry> fallback){
  if(navigation.isEmpty())return fallback;
  ArrayList<Entry> result=new ArrayList<>();boolean[] seen=new boolean[fallback.size()];
  for(Entry e:navigation)if(e.chapter>=0&&e.chapter<fallback.size())seen[e.chapter]=true;
  // Preserve authored order; insert missing spine sections in a linear-time pass.
  int next=0;
  for(Entry e:navigation){if(e.chapter<0||e.chapter>=fallback.size())continue;
   while(next<e.chapter){if(!seen[next])result.add(fallback.get(next));next++;}
   result.add(new Entry(e.chapter,e.title.isEmpty()?fallback.get(e.chapter).title:e.title,e.fragment,e.depth));}
  while(next<seen.length){if(!seen[next])result.add(fallback.get(next));next++;}
  return result;
 }
 static List<Entry> readNavigation(File root,List<File> chapters){
  Map<File,Integer> indices=new HashMap<>();for(int i=0;i<chapters.size();i++)try{File f=chapters.get(i).getCanonicalFile();if(!indices.containsKey(f))indices.put(f,i);}catch(IOException ignored){}
  try{
   Document container=xml(resolve(root,root,"META-INF/container.xml"));
   Element rf=first(container,"rootfile");if(rf==null)throw new IOException("No OPF");
   File opf=resolve(root,root,rf.getAttribute("full-path"));Document pkg=xml(opf);
   Element manifest=first(pkg,"manifest"),spine=first(pkg,"spine");File nav=null,ncx=null,ncxFirst=null;String ncxId=spine==null?"":spine.getAttribute("toc");
   if(manifest!=null)for(Element item:children(manifest,"item")){
    try{File f=resolve(root,opf.getParentFile(),item.getAttribute("href"));if(!f.isFile())continue;
     String prop=item.getAttribute("properties"),type=item.getAttribute("media-type");
     if(nav==null&&token(prop,"nav"))nav=f;
     if("application/x-dtbncx+xml".equalsIgnoreCase(type)||f.getName().toLowerCase(Locale.ROOT).endsWith(".ncx")){if(ncxFirst==null)ncxFirst=f;if(ncxId.equals(item.getAttribute("id")))ncx=f;}
    }catch(Exception ignored){}
   }
   if(nav!=null)try{List<Entry> out=nav(root,nav,indices);if(!out.isEmpty())return out;}catch(Exception ignored){}
   if(ncx==null)ncx=ncxFirst;
   if(ncx!=null)try{List<Entry> out=ncx(root,ncx,indices);if(!out.isEmpty())return out;}catch(Exception ignored){}
  }catch(Exception ignored){}
  return Collections.emptyList();
 }
 static List<Entry> nav(File root,File file,Map<File,Integer> indices)throws Exception{
  Document d=xml(file);NodeList nodes=d.getElementsByTagNameNS("*","nav");Element toc=null,only=null;int count=0;
  for(int i=0;i<nodes.getLength();i++){Element n=(Element)nodes.item(i);String type=n.getAttributeNS(EPUB_NS,"type");if(type.isEmpty())type=n.getAttribute("epub:type");
   if(token(type,"toc")||token(n.getAttribute("role"),"doc-toc")||"toc".equalsIgnoreCase(n.getAttribute("id"))){toc=n;break;}
   if(type.isEmpty()&&n.getAttribute("role").isEmpty()){only=n;count++;}
  }
  // Accept a lone unlabelled nav as a compatibility fallback, never landmarks/page-list.
  if(toc==null&&count==1&&nodes.getLength()==1)toc=only;
  List<Entry> out=new ArrayList<>();if(toc==null)return out;
  for(Element li:children(toc,"ol"))walkNav(root,file,li,indices,0,out);
  if(out.isEmpty())for(Element li:children(toc,"ul"))walkNav(root,file,li,indices,0,out);
  return out;
 }
 static void walkNav(File root,File file,Element list,Map<File,Integer> indices,int depth,List<Entry> out){
  if(depth>MAX_DEPTH||out.size()>=MAX_ENTRIES)return;
  for(Element li:children(list,"li")){
   if(out.size()>=MAX_ENTRIES)break;int at=out.size();Element a=direct(li,"a"),label=direct(li,"span");String name=text(a!=null?a:label);
   Entry here=a==null?null:target(root,file,a.getAttribute("href"),name,depth,indices);
   if(here!=null)out.add(here);
   for(Element sub:children(li,"ol"))walkNav(root,file,sub,indices,depth+1,out);
   for(Element sub:children(li,"ul"))walkNav(root,file,sub,indices,depth+1,out);
   if(here==null&&!name.isEmpty()&&at<out.size()&&out.size()<MAX_ENTRIES){Entry first=out.get(at);out.add(at,new Entry(first.chapter,name,first.fragment,depth));}
  }
 }
 static List<Entry> ncx(File root,File file,Map<File,Integer> indices)throws Exception{
  Document d=xml(file);Element map=first(d,"navMap");List<Entry> out=new ArrayList<>();if(map!=null)walkNcx(root,file,map,indices,0,out);return out;
 }
 static void walkNcx(File root,File file,Element host,Map<File,Integer> indices,int depth,List<Entry> out){
  if(depth>MAX_DEPTH||out.size()>=MAX_ENTRIES)return;
  for(Element n:children(host,"navPoint")){
   if(out.size()>=MAX_ENTRIES)break;int at=out.size();Element label=direct(n,"navLabel"),src=direct(n,"content");String name=text(label==null?null:direct(label,"text"));
   Entry here=src==null?null:target(root,file,src.getAttribute("src"),name,depth,indices);if(here!=null)out.add(here);
   walkNcx(root,file,n,indices,depth+1,out);
   if(here==null&&!name.isEmpty()&&at<out.size()&&out.size()<MAX_ENTRIES){Entry first=out.get(at);out.add(at,new Entry(first.chapter,name,first.fragment,depth));}
  }
 }
 static Entry target(File root,File origin,String href,String name,int depth,Map<File,Integer> indices){
  try{
   if(href==null||href.length()==0||href.length()>4096)return null;
   int hash=href.indexOf('#');String path=hash<0?href:href.substring(0,hash);
   String fragment=hash<0?"":decode(href.substring(hash+1));if(fragment.length()>1024||fragment.indexOf(0)>=0||containsControl(fragment))fragment="";
   int q=path.indexOf('?');if(q>=0)path=path.substring(0,q);
   File f=path.isEmpty()?origin.getCanonicalFile():resolve(root,origin.getParentFile(),path);
   Integer chapter=indices.get(f);if(chapter==null)return null;
   return new Entry(chapter,name,fragment,depth);
  }catch(Exception ignored){return null;}
 }
 static String decode(String s)throws Exception{return URLDecoder.decode(s.replace("+","%2B"),"UTF-8");}
 static boolean containsControl(String s){for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return true;return false;}
 static File resolve(File root,File base,String href)throws Exception{
  if(href==null||href.isEmpty()||href.length()>4096)throw new IOException("Bad EPUB reference");
  String raw=href.split("[?#]",2)[0].replace('\\','/');String decoded=decode(raw).replace('\\','/');
  File f=resolveOne(root,base,decoded);if(!f.isFile()&&!raw.equals(decoded)){File literal=resolveOne(root,base,raw);if(literal.isFile())return literal;}return f;
 }
 static File resolveOne(File root,File base,String path)throws IOException{
  if(path.isEmpty()||path.startsWith("//")||path.contains(":")||containsControl(path))throw new IOException("Invalid EPUB reference");
  File r=root.getCanonicalFile(),f=(path.startsWith("/")?new File(r,path.substring(1)):new File(base,path)).getCanonicalFile();
  if(!f.getPath().startsWith(r.getPath()+File.separator))throw new IOException("Outside EPUB");return f;
 }
 static boolean token(String s,String value){for(String t:s.trim().split("\\s+"))if(value.equalsIgnoreCase(t))return true;return false;}
 static boolean tag(Node n,String s){return n instanceof Element&&s.equalsIgnoreCase(n.getLocalName()==null?n.getNodeName():n.getLocalName());}
 static Element first(Document d,String tag){NodeList ns=d.getElementsByTagNameNS("*",tag);if(ns.getLength()!=0)return (Element)ns.item(0);return null;}
 static Element direct(Element n,String tag){for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())if(tag(c,tag))return (Element)c;return null;}
 static List<Element> children(Element n,String tag){List<Element> out=new ArrayList<>();for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())if(tag(c,tag))out.add((Element)c);return out;}
 static String text(Node n){if(n==null)return "";StringBuilder b=new StringBuilder();Deque<Node> q=new ArrayDeque<>();q.push(n);int seen=0;while(!q.isEmpty()&&seen++<4096&&b.length()<MAX_TITLE*3){Node v=q.pop();if(v.getNodeType()==Node.TEXT_NODE||v.getNodeType()==Node.CDATA_SECTION_NODE){String s=v.getNodeValue();if(s!=null)b.append(s,0,Math.min(s.length(),MAX_TITLE*3-b.length()));continue;}if(tag(v,"script")||tag(v,"style"))continue;for(Node c=v.getLastChild();c!=null;c=c.getPreviousSibling()){if(q.size()>=4096)break;q.push(c);}}return clean(b.toString());}
 static String clean(String s){String t=s.replace('\u00a0',' ').replaceAll("[\\p{Cc}\\p{Cf}\\s]+"," ").trim();if(t.length()>MAX_TITLE){int at=MAX_TITLE;if(Character.isHighSurrogate(t.charAt(at-1)))at--;t=t.substring(0,at)+"…";}return t;}
 static byte[] readBytes(File f,int cap,boolean whole)throws IOException{
  if(whole&&f.length()>cap)throw new IOException("TOC too large");
  ByteArrayOutputStream o=new ByteArrayOutputStream(Math.min(cap,16384));byte[] buf=new byte[8192];int n;
  try(InputStream in=new FileInputStream(f)){while(o.size()<cap&&(n=in.read(buf,0,Math.min(buf.length,cap-o.size())))!=-1){if(n==0)continue;o.write(buf,0,n);}if(whole&&in.read()!=-1)throw new IOException("TOC too large");}
  return o.toByteArray();
 }
 static String decoded(byte[] bytes){
  if(bytes.length>=2&&((bytes[0]==(byte)0xfe&&bytes[1]==(byte)0xff)||(bytes[0]==(byte)0xff&&bytes[1]==(byte)0xfe)))return new String(bytes,StandardCharsets.UTF_16);
  Charset cs=StandardCharsets.UTF_8;
  if(bytes.length>=4&&bytes[0]==0&&bytes[1]=='<')cs=StandardCharsets.UTF_16BE;
  else if(bytes.length>=4&&bytes[0]=='<'&&bytes[1]==0)cs=StandardCharsets.UTF_16LE;
  else{String start=new String(bytes,0,Math.min(bytes.length,256),StandardCharsets.US_ASCII);
   Matcher m=Pattern.compile("(?i)^\\s*<\\?xml[^>]*encoding\\s*=\\s*['\\\"]([A-Z0-9._-]{1,32})['\\\"]").matcher(start);if(m.find())try{cs=Charset.forName(m.group(1));}catch(Exception ignored){}
  }
  String s=new String(bytes,cs);return s.startsWith("\ufeff")?s.substring(1):s;
 }
 static Document xml(File f)throws Exception{
  String src=decoded(readBytes(f,MAX_XML,true));String lower=src.toLowerCase(Locale.ROOT);
  if(lower.contains("<!entity"))throw new IOException("XML entities blocked");
  // Standard XHTML / NCX PUBLIC/SYSTEM doctype declarations are harmless once removed.
  Pattern doc=Pattern.compile("(?is)<!DOCTYPE\\s+[^>]*>");Matcher matcher=doc.matcher(src);while(matcher.find())if(matcher.group().indexOf('[')>=0)throw new IOException("Internal DTD blocked");
  src=matcher.replaceAll("");if(src.toLowerCase(Locale.ROOT).contains("<!doctype"))throw new IOException("Malformed DTD");
  DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);factory.setExpandEntityReferences(false);
  for(String feature:new String[]{"http://apache.org/xml/features/disallow-doctype-decl","http://xml.org/sax/features/external-general-entities","http://xml.org/sax/features/external-parameter-entities","http://apache.org/xml/features/nonvalidating/load-external-dtd"})try{factory.setFeature(feature,feature.endsWith("disallow-doctype-decl"));}catch(ParserConfigurationException ignored){}
  try{factory.setXIncludeAware(false);}catch(UnsupportedOperationException ignored){}
  DocumentBuilder builder=factory.newDocumentBuilder();builder.setEntityResolver((p,s)->{throw new SAXException("External XML blocked");});
  builder.setErrorHandler(new ErrorHandler(){public void warning(SAXParseException e){}public void error(SAXParseException e)throws SAXException{throw e;}public void fatalError(SAXParseException e)throws SAXException{throw e;}});
  return builder.parse(new InputSource(new StringReader(src)));
 }
 static final Pattern H1=Pattern.compile("(?is)<(?:[a-z][\\w.-]*:)?h1\\b[^>]*>(.*?)</(?:[a-z][\\w.-]*:)?h1\\s*>");
 static final Pattern TITLE=Pattern.compile("(?is)<(?:[a-z][\\w.-]*:)?title\\b[^>]*>(.*?)</(?:[a-z][\\w.-]*:)?title\\s*>");
 static final Pattern H2=Pattern.compile("(?is)<(?:[a-z][\\w.-]*:)?h2\\b[^>]*>(.*?)</(?:[a-z][\\w.-]*:)?h2\\s*>");
 static final Pattern H3=Pattern.compile("(?is)<(?:[a-z][\\w.-]*:)?h3\\b[^>]*>(.*?)</(?:[a-z][\\w.-]*:)?h3\\s*>");
 static final Pattern ENTITY=Pattern.compile("&(#(?:x[0-9a-fA-F]{1,6}|[0-9]{1,7})|amp|lt|gt|quot|apos|nbsp|mdash|ndash|hellip);",Pattern.CASE_INSENSITIVE);
 static String matchTitle(String html,Pattern p){Matcher m=p.matcher(html);while(m.find()){String t=plain(m.group(1));if(!t.isEmpty())return t;}return "";}
 static String plain(String html){String s=html.replaceAll("(?is)<(?:script|style)\\b[^>]*>.*?</(?:script|style)\\s*>","").replaceAll("(?s)<!--.*?-->","").replaceAll("(?is)<[^>]*>","");Matcher m=ENTITY.matcher(s);StringBuffer b=new StringBuffer();while(m.find()){String value=m.group(1).toLowerCase(Locale.ROOT),r;switch(value){case "amp":r="&";break;case "lt":r="<";break;case "gt":r=">";break;case "quot":r="\"";break;case "apos":r="'";break;case "nbsp":r=" ";break;case "mdash":r="—";break;case "ndash":r="–";break;case "hellip":r="…";break;default:try{int cp=value.startsWith("#x")?Integer.parseInt(value.substring(2),16):Integer.parseInt(value.substring(1));r=Character.isValidCodePoint(cp)&&!(cp>=0xd800&&cp<=0xdfff)?new String(Character.toChars(cp)):"";}catch(Exception e){r="";}}m.appendReplacement(b,Matcher.quoteReplacement(r));}m.appendTail(b);return clean(b.toString());}
 static List<Entry> fallback(List<File> chapters){List<Entry> out=new ArrayList<>();long budget=MAX_FALLBACK_BYTES;for(int i=0;i<chapters.size();i++){String title="";if(budget>0)try{byte[] bytes=readBytes(chapters.get(i),(int)Math.min(MAX_HEAD,budget),false);budget-=bytes.length;String html=decoded(bytes).replaceAll("(?is)<(?:script|style)\\b[^>]*>.*?</(?:script|style)\\s*>","").replaceAll("(?s)<!--.*?-->","");title=matchTitle(html,H1);if(title.isEmpty())title=matchTitle(html,H2);if(title.isEmpty())title=matchTitle(html,H3);if(title.isEmpty())title=matchTitle(html,TITLE);}catch(Exception ignored){}
   out.add(new Entry(i,title.isEmpty()?"第 "+(i+1)+" 章":title,"",0));}
  return out;
 }
}
