package com.xz1.reader;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;
public final class EpubFootnotesTest {
 static int n;static void yes(boolean v){n++;if(!v)throw new AssertionError("check "+n);}static void eq(String want,String got){n++;if(!want.equals(got))throw new AssertionError("check "+n+" wanted "+want+" got "+got);}
 static EpubFootnotes.Result p(String html,String id,boolean explicit){return EpubFootnotes.parse("<html xmlns:epub='http://www.idpf.org/2007/ops'><body>"+html+"</body></html>",id,explicit,"ref1");}
 public static void main(String[] args)throws Exception{
  EpubFootnotes.Result x=p("<aside epub:type='footnote' id='anything'><p>First &amp; second.</p><p>More<br/>detail. <a href='text.xhtml#ref1'>back</a><script>NO SCRIPT</script></p></aside>","anything",false);
  yes(x.note&&x.found);eq("First & second.\n\nMore\ndetail.",x.text);
  x=p("<p><a id='fn1'/>中文注释 <a role='doc-backlink' href='#n'>返回</a></p>","fn1",false);eq("中文注释",x.text);yes(x.note&&x.found);
  x=p("<a name='ftn2'/><p>Standalone note</p><p>Unrelated paragraph</p>","ftn2",false);eq("Standalone note",x.text);
  x=p("<li class='duokan-footnote-item'><span id='x'>Label</span> Detail.</li>","x",false);eq("Label Detail.",x.text);
  x=p("<aside role='doc-endnote' id='end-x' hidden='hidden'>Hidden note.</aside>","end-x",false);eq("Hidden note.",x.text);
  x=p("<h2 id='chapter2'>Chapter heading</h2>","chapter2",false);yes(!x.note&&!x.found);
  x=p("<div id='x'>Ordinary section</div>","x",false);yes(!x.note);
  x=p("<div id='x'><p>Explicit reference</p></div>","x",true);eq("Explicit reference",x.text);
  x=p("<p id='abc'>Unrelated</p>","missing",true);yes(x.note&&!x.found);
  x=p("<p id='abc'>Unrelated</p>","missing",false);yes(!x.note);
  x=p("<p id='footnote-12'>Line&nbsp;space &mdash; &hellip; &unknown;<a class='footnote-backref'>↩</a></p>","footnote-12",false);eq("Line space — … &unknown;",x.text);
  x=p("<p id='fn1'>Note <a href='#fnref1'>back</a> and <a href='https://elsewhere.example/'>ordinary quoted link</a>.</p>","fn1",false);eq("Note and ordinary quoted link.",x.text);
  x=EpubFootnotes.parse("<!DOCTYPE html PUBLIC '-//W3C//DTD XHTML 1.1//EN' 'http://www.w3.org/TR/xhtml11/DTD/xhtml11.dtd'><html><body><p id='fn3'>Safe</p></body></html>","fn3",false,"");eq("Safe",x.text);
  x=EpubFootnotes.parse("<!DOCTYPE html [<!ENTITY ex SYSTEM 'file:///etc/passwd'>]><html><p id='fn3'>&ex;</p></html>","fn3",true,"");yes(x.note&&!x.found);
  x=EpubFootnotes.parse("<html><p id='fn3'>broken","fn3",true,"");yes(x.note&&!x.found);
  x=p("<div id='fn5'>"+new String(new char[25000]).replace('\0','a')+"</div>","fn5",false);yes(x.note&&x.found&&x.truncated);yes(x.text.length()<=EpubFootnotes.MAX_TEXT);
  Path root=Files.createTempDirectory("notes-test");Path file=root.resolve("end.xhtml");Files.write(file,"<html><body><p id='fn2'>Relative target</p></body></html>".getBytes(StandardCharsets.UTF_8));x=EpubFootnotes.read(root.toFile(),file.toFile(),"fn2",false,"");eq("Relative target",x.text);
  Path other=Files.createTempFile("nonbook",".xhtml");Files.write(other,"<html><p id='fn2'>PRIVATE</p></html>".getBytes(StandardCharsets.UTF_8));x=EpubFootnotes.read(root.toFile(),other.toFile(),"fn2",true,"");yes(x.note&&!x.found&&!x.text.contains("PRIVATE"));
  Files.delete(other);Files.delete(file);Files.delete(root);
  System.out.println(n+" footnote extraction, classification, safety and fallback checks passed.");
 }
}
