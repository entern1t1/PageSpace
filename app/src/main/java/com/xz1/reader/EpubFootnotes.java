package com.xz1.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Bounded, offline extraction of a single EPUB note. Never executes book HTML or follows URLs. */
final class EpubFootnotes {
 static final int MAX_FILE=8*1024*1024, MAX_TEXT=24000;
 private static final Pattern NOTE_ID=Pattern.compile("(?i)^(?:fn|ftn|footnote|endnote|rearnote|note)[_\\-:.]?[0-9]+(?:[_\\-:.][a-z0-9]+)?$");
 private static final Set<String> BLOCK=new HashSet<>(Arrays.asList("p","div","li","aside","section","blockquote","pre","dd","dt","ul","ol","h1","h2","h3","h4","h5","h6","table","tr"));
 private static final Set<String> SKIP=new HashSet<>(Arrays.asList("script","style","noscript","iframe","object","embed","svg","audio","video","form","input","textarea","select","button"));
 static final class Result{
  final boolean note,found,truncated;final String text;
  Result(boolean n,boolean f,String t,boolean cut){note=n;found=f;text=t;truncated=cut;}
 }
 private static Result missing(boolean ref){return new Result(ref,false,"",false);}
 static Result read(File root,File candidate,String fragment,boolean explicit,String sourceRef){
  if(fragment==null||fragment.isEmpty()||fragment.length()>512)return missing(explicit);
  try{
   File r=root.getCanonicalFile(),f=candidate.getCanonicalFile();if(!f.getPath().startsWith(r.getPath()+File.separator)||!f.isFile()||f.length()>MAX_FILE)return missing(explicit);
   String n=f.getName().toLowerCase(Locale.ROOT);if(!n.endsWith(".xhtml")&&!n.endsWith(".html")&&!n.endsWith(".htm"))return missing(explicit);
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=new FileInputStream(f)){byte[] b=new byte[8192];int len,total=0;while((len=in.read(b))>=0){total+=len;if(total>MAX_FILE)return missing(explicit);out.write(b,0,len);}}
   byte[] bytes=out.toByteArray();String html=bytes.length>=2&&((bytes[0]&255)==254&&(bytes[1]&255)==255||(bytes[0]&255)==255&&(bytes[1]&255)==254)?new String(bytes,StandardCharsets.UTF_16):new String(bytes,StandardCharsets.UTF_8);
   return parse(html,fragment,explicit,sourceRef);
  }catch(Exception e){return missing(explicit);}catch(StackOverflowError unsafe){return missing(explicit);}
 }
 static Result parse(String input,String fragment,boolean explicit,String sourceRef){
  if(input==null||input.length()>MAX_FILE||fragment==null||fragment.isEmpty()||fragment.length()>512)return missing(explicit);
  try{
   String html=input.startsWith("\ufeff")?input.substring(1):input;
   // Ordinary external XHTML doctypes are unnecessary; reject internal subsets and entity declarations.
   if(Pattern.compile("(?is)<!ENTITY").matcher(html).find())return missing(explicit);
   html=html.replaceFirst("(?is)<!DOCTYPE\\s+[^>\\[]+>","");
   if(Pattern.compile("(?is)<!DOCTYPE").matcher(html).find())return missing(explicit);
   // XHTML exported with familiar HTML entities may otherwise be rejected by a no-DTD parser.
   html=entities(html);
   DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(false);factory.setExpandEntityReferences(false);
   try{factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception unsupported){}
   javax.xml.parsers.DocumentBuilder builder=factory.newDocumentBuilder();builder.setEntityResolver((p,s)->{throw new SAXException("External entity blocked");});builder.setErrorHandler(new DefaultHandler());
   Document doc=builder.parse(new InputSource(new StringReader(html)));
   NodeList all=doc.getElementsByTagName("*");Element target=null;
   for(int i=0;i<all.getLength();i++){Element e=(Element)all.item(i);if(fragment.equals(e.getAttribute("id"))||fragment.equals(e.getAttribute("xml:id"))||fragment.equals(e.getAttribute("name"))){target=e;break;}}
   if(target==null)return missing(explicit);
   Element semantic=null;for(Node n=target;n instanceof Element;n=n.getParentNode()){Element e=(Element)n;if(noteSemantic(e)){semantic=e;break;}if(tag(e).equals("body")||tag(e).equals("html"))break;}
   boolean idNote=NOTE_ID.matcher(fragment).matches()&&!tag(target).matches("h[1-6]");
   if(!explicit&&semantic==null&&!idNote)return missing(false);
   Element chosen=semantic!=null?semantic:target;
   // An empty EPUB2 anchor inside a paragraph/list item points to that individual note, not the enclosing chapter.
   if(tag(chosen).equals("a")||tag(chosen).equals("span")||tag(chosen).equals("sup")){
    Element parent=chosen.getParentNode() instanceof Element?(Element)chosen.getParentNode():null;
    if(parent!=null&&Arrays.asList("p","li","dd","dt","aside").contains(tag(parent)))chosen=parent;
    else if(chosen.getTextContent().trim().isEmpty()){
     Node next=chosen.getNextSibling();while(next!=null&&!(next instanceof Element)){if(next.getTextContent()!=null&&!next.getTextContent().trim().isEmpty())break;next=next.getNextSibling();}
     if(next instanceof Element&&Arrays.asList("p","li","dd","aside").contains(tag((Element)next)))chosen=(Element)next;
    }
   }
   if(tag(chosen).equals("html")||tag(chosen).equals("body"))return missing(true);
   Text acc=new Text();walk(chosen,acc,sourceRef,0);String text=acc.result();
   return new Result(true,!text.isEmpty(),text,acc.truncated);
  }catch(Exception invalid){return missing(explicit);}catch(StackOverflowError unsafe){return missing(explicit);}
 }
 private static String tag(Element e){String t=e.getTagName().toLowerCase(Locale.ROOT);int at=t.indexOf(':');return at<0?t:t.substring(at+1);}
 private static boolean tokens(String s,String... values){for(String part:s.toLowerCase(Locale.ROOT).split("\\s+"))for(String expected:values)if(part.equals(expected))return true;return false;}
 private static boolean noteSemantic(Element e){
  return tokens(e.getAttribute("epub:type"),"footnote","endnote","rearnote","note")||tokens(e.getAttribute("role"),"doc-footnote","doc-endnote")||tokens(e.getAttribute("class"),"footnote","foot-note","endnote","end-note","rearnote","fn","ftn","duokan-footnote-item");
 }
 private static boolean backlink(Element e,String sourceRef){
  if(tokens(e.getAttribute("epub:type"),"backlink")||tokens(e.getAttribute("role"),"doc-backlink")||tokens(e.getAttribute("class"),"backref","backlink","footnote-backref","footnote-backlink","noteback","note-back","fnback"))return true;
  if(!tag(e).equals("a"))return false;
  String h=e.getAttribute("href"),label=e.getTextContent().trim();int i=h.lastIndexOf('#');String fragment=i<0?"":h.substring(i+1);
  return !fragment.isEmpty()&&((sourceRef!=null&&!sourceRef.isEmpty()&&fragment.equals(sourceRef))||fragment.matches("(?i)(?:fnref|noteref|backref|refnote|ftnref)[_\\-:.]?[0-9].*")||label.matches("[↩↵⤴↑←⇧]+[\\s\\uFE0F]*"));
 }
 private static String entities(String html){
  Matcher m=Pattern.compile("&([A-Za-z][A-Za-z0-9]{1,24});").matcher(html);StringBuffer out=new StringBuffer();
  while(m.find()){String k=m.group(1),v;switch(k){case "amp":case "lt":case "gt":case "quot":case "apos":v=m.group();break;case "nbsp":v="&#160;";break;case "ensp":v="&#8194;";break;case "emsp":v="&#8195;";break;case "mdash":v="&#8212;";break;case "ndash":v="&#8211;";break;case "hellip":v="&#8230;";break;case "ldquo":v="&#8220;";break;case "rdquo":v="&#8221;";break;case "lsquo":v="&#8216;";break;case "rsquo":v="&#8217;";break;case "copy":v="&#169;";break;default:v="&amp;"+k+";";}m.appendReplacement(out,Matcher.quoteReplacement(v));}m.appendTail(out);return out.toString();
 }
 private static void walk(Node n,Text acc,String ref,int depth){
  if(depth>64||acc.truncated){if(depth>64)acc.truncated=true;return;}
  if(n.getNodeType()==Node.TEXT_NODE||n.getNodeType()==Node.CDATA_SECTION_NODE){acc.add(n.getNodeValue());return;}
  if(!(n instanceof Element))return;Element e=(Element)n;String t=tag(e);if(SKIP.contains(t)||backlink(e,ref)||depth>0&&(e.hasAttribute("hidden")||"true".equalsIgnoreCase(e.getAttribute("aria-hidden"))))return;
  if(t.equals("br")){acc.line(1);return;}boolean block=BLOCK.contains(t);if(block)acc.line(2);
  for(Node child=n.getFirstChild();child!=null&&!acc.truncated;child=child.getNextSibling())walk(child,acc,ref,depth+1);
  if(block)acc.line(2);
 }
 private static final class Text{
  final StringBuilder b=new StringBuilder();boolean truncated;boolean space;
  void add(String s){if(s==null)return;for(int i=0;i<s.length();i++){char c=s.charAt(i);if(Character.isWhitespace(c)||Character.isSpaceChar(c)){space=true;continue;}if(b.length()>=MAX_TEXT){truncated=true;return;}if(space&&b.length()>0&&b.charAt(b.length()-1)!='\n')b.append(' ');space=false;b.append(c);}}
  void line(int count){space=false;if(b.length()==0)return;int lines=0;for(int i=b.length()-1;i>=0&&b.charAt(i)=='\n';i--)lines++;while(lines++<count)b.append('\n');}
  String result(){String s=b.toString().trim();return s.length()>MAX_TEXT?s.substring(0,MAX_TEXT):s;}
 }
}
