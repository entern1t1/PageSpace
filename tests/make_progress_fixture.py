"""Produce synthetic, non-copyrighted multi-chapter EPUB and a 5-page PDF."""
from pathlib import Path
from zipfile import ZipFile, ZIP_STORED, ZIP_DEFLATED
import sys
root=Path(sys.argv[1]);root.mkdir(parents=True,exist_ok=True)
ns='xmlns="http://www.w3.org/1999/xhtml"'
sections=[("晨光",45),("远行",72),("归来",35)]
with ZipFile(root/"ProgressFixture.epub","w") as z:
 z.writestr("mimetype","application/epub+zip",compress_type=ZIP_STORED)
 container='<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>'
 opf='<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">synthetic-progress-fixture</dc:identifier><dc:title>进度测试册</dc:title><dc:creator>测试作者</dc:creator><dc:language>zh</dc:language></metadata><manifest><item id="nav" properties="nav" href="nav.xhtml" media-type="application/xhtml+xml"/>'+''.join(f'<item id="s{i}" href="s{i}.xhtml" media-type="application/xhtml+xml"/>' for i in range(3))+'</manifest><spine>'+''.join(f'<itemref idref="s{i}"/>' for i in range(3))+'</spine></package>'
 nav=f'<html {ns} xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol>'+''.join(f'<li><a href="s{i}.xhtml">{title}</a></li>' for i,(title,n) in enumerate(sections))+'</ol></nav></body></html>'
 for name,data in (("META-INF/container.xml",container),("OPS/book.opf",opf),("OPS/nav.xhtml",nav)):z.writestr(name,data,compress_type=ZIP_DEFLATED)
 for j,(title,n) in enumerate(sections):
  paragraphs=''.join(f'<p>测试段落 {i+1}。这是专为阅读器编写的合成内容。桌面上放着纸张，窗外光线缓慢变化。读者在不同屏幕大小下翻阅，检查当前章节与页码。</p>' for i in range(n))
  color_css=["","html,body{background-color:#20252a;color:#ebedef}","html,body{background-color:#f2dfbf;color:#402a1e}"][j]
  html=f'<html {ns}><head><title>{title}</title><style>body{{font-size:19px;line-height:1.65}}p{{margin:12px 0}}{color_css}</style></head><body><h1>{title}</h1>{paragraphs}</body></html>'
  z.writestr(f"OPS/s{j}.xhtml",html,compress_type=ZIP_DEFLATED)
# Minimal valid PDF with fixed actual page count and independently numbered pages.
objects=[b'<< /Type /Catalog /Pages 2 0 R >>',b'<< /Type /Pages /Kids [4 0 R 6 0 R 8 0 R 10 0 R 12 0 R] /Count 5 >>',b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>']
for i in range(5):
 content=f'BT /F1 26 Tf 70 700 Td (SYNTHETIC PAGE {i+1}) Tj ET'.encode()
 page=f'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 400 780] /Resources << /Font << /F1 3 0 R >> >> /Contents {5+i*2} 0 R >>'.encode()
 objects.extend((page,b'<< /Length '+str(len(content)).encode()+b' >>\nstream\n'+content+b'\nendstream'))
out=bytearray(b'%PDF-1.4\n');ofs=[0]
for i,obj in enumerate(objects,1):
 ofs.append(len(out));out.extend(f'{i} 0 obj\n'.encode()+obj+b'\nendobj\n')
xref=len(out);out.extend(f'xref\n0 {len(ofs)}\n0000000000 65535 f \n'.encode())
for o in ofs[1:]:out.extend(f'{o:010d} 00000 n \n'.encode())
out.extend(f'trailer\n<< /Size {len(ofs)} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n'.encode())
(root/"ProgressFixture.pdf").write_bytes(out)
print("Generated synthetic EPUB with unequal chapters and PDF with five real pages.")
