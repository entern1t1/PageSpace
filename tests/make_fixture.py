"""Generate a completely synthetic EPUB 3 fixture for tomorrow's app UI verification."""
from zipfile import ZipFile,ZIP_STORED,ZIP_DEFLATED
from pathlib import Path
import sys
out=Path(sys.argv[1] if len(sys.argv)>1 else 'ChapterFixture.epub')
ns='xmlns="http://www.w3.org/1999/xhtml"'
p='<p>这是一段专为阅读器测试编写的句子。窗边有风，桌上有空白的纸张，测试者翻阅下一页。</p>'
with ZipFile(out,'w') as z:
    z.writestr('mimetype','application/epub+zip',compress_type=ZIP_STORED)
    data={
      'META-INF/container.xml':'<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>',
      'OPS/book.opf':'<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">synthetic-reader-chapter-fixture</dc:identifier><dc:title>章节测试册</dc:title><dc:language>zh</dc:language></metadata><manifest><item id="nav" properties="nav" href="nav.xhtml" media-type="application/xhtml+xml"/><item id="a" href="a.xhtml" media-type="application/xhtml+xml"/><item id="b" href="b.xhtml" media-type="application/xhtml+xml"/><item id="c" href="c.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="a"/><itemref idref="b"/><itemref idref="c"/></spine></package>',
      'OPS/nav.xhtml':f'<html {ns} xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol><li><a href="a.xhtml">晨光</a><ol><li><a href="a.xhtml#river">河岸</a></li><li><a href="a.xhtml#bridge">石桥</a></li></ol></li><li><a href="c.xhtml">尾声</a></li></ol></nav></body></html>',
      'OPS/a.xhtml':f'<html {ns}><head><title>测试书</title></head><body><h1>晨光</h1>{p*35}<h2 id="river">河岸</h2>{p*35}<h2 id="bridge">石桥</h2>{p*15}</body></html>',
      'OPS/b.xhtml':f'<html {ns}><head><title>通用书名</title></head><body><h2>归途</h2>{p*5}</body></html>',
      'OPS/c.xhtml':f'<html {ns}><head><title>尾声</title></head><body><h1>尾声</h1>{p*4}</body></html>'
    }
    for name,content in data.items():z.writestr(name,content,compress_type=ZIP_DEFLATED)
print(out)
