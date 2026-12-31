from pathlib import Path
import sys,zipfile
output=Path(sys.argv[1])
container='<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OPS/package.opf" media-type="application/oebps-package+xml"/></rootfiles></container>'
opf='<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">test-footnotes</dc:identifier><dc:title>注释测试书</dc:title><dc:creator>示例作者</dc:creator><dc:language>zh</dc:language></metadata><manifest><item id="c1" href="Text/ch1.xhtml" media-type="application/xhtml+xml"/><item id="c2" href="Text/ch2.xhtml" media-type="application/xhtml+xml"/><item id="end" href="Notes/end.xhtml" media-type="application/xhtml+xml"/><item id="nav" href="nav.xhtml" properties="nav" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="c1"/><itemref idref="c2"/><itemref idref="end"/></spine></package>'
def book(title,body):return '<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>'+title+'</title><style>body{font-size:19px;}a{color:#1558bb;}p{margin:18px 0;}h1{font-size:25px;}</style></head><body>'+body+'</body></html>'
c1=book('正文','<h1 id="start">正文</h1><p>第一处：<a id="ref1" epub:type="noteref" href="#same-foot">本页注释</a></p><p>第二处：<a id="ref2" epub:type="noteref" href="../Notes/end.xhtml#cross-end">书末注释</a></p><p>第三处：<a id="ref3" href="../Notes/end.xhtml#fn3">旧式注释</a></p><p>第四处：<a epub:type="noteref" href="../Notes/end.xhtml#missing">缺失注释</a></p><p><a href="ch2.xhtml#section">普通章节链接</a></p>'+'<p>此段是测试正文，用于验证翻页后原位置保持。</p>'*24+'<aside epub:type="footnote" id="same-foot" hidden="hidden"><p>本页注释正文：第一段。</p><p>第二段说明。<a role="doc-backlink" href="#ref1">返回正文</a></p></aside>')
c2=book('普通章节','<h1 id="section">普通章节正文</h1><p>普通链接应该到达这里。</p><p><a href="ch1.xhtml#start">返回第一章</a></p>')
end=book('书末注释','<h1>书末注释区</h1><aside role="doc-endnote" id="cross-end"><p>跨文件注释正文：不是阅读正文页。</p><p>第二段跨文件说明。<a href="../Text/ch1.xhtml#ref2" epub:type="backlink">返回正文</a></p></aside><p id="fn3"><a name="unused"/>旧式注释正文。 <a class="backref" href="../Text/ch1.xhtml#ref3">返回</a></p>')
nav=book('目录','<nav epub:type="toc"><ol><li><a href="Text/ch1.xhtml">正文</a></li><li><a href="Text/ch2.xhtml#section">普通章节</a></li><li><a href="Notes/end.xhtml">书末注释</a></li></ol></nav>')
with zipfile.ZipFile(output,'w',compression=zipfile.ZIP_DEFLATED) as z:
 z.writestr('mimetype','application/epub+zip',compress_type=zipfile.ZIP_STORED)
 for k,v in {'META-INF/container.xml':container,'OPS/package.opf':opf,'OPS/Text/ch1.xhtml':c1,'OPS/Text/ch2.xhtml':c2,'OPS/Notes/end.xhtml':end,'OPS/nav.xhtml':nav}.items():z.writestr(k,v)
print(output)
