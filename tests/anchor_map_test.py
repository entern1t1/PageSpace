from pathlib import Path
import re,json,subprocess
source=(Path(__file__).resolve().parents[1]/'app/src/main/java/com/xz1/reader/ReaderActivity.java').read_text()
line=next(l for l in source.splitlines() if 'String js="(function(rows)' in l)
# Exercise the exact production mapping JavaScript against a synthetic DOM at nonzero horizontal offset.
prefix=line.split('String js="',1)[1].split('"+requests.toString()+',1)[0]
code=prefix.replace('"+token+"','42').rstrip('"')
rows=[[0,"id-0"],[1,"id-2"],[2,"name-1"],[3,"missing"]]
program="""
const assert=require('assert');
const window={innerWidth:100,scrollX:200}; const location={search:'?psload=42'};
const elem=left=>({getBoundingClientRect:()=>({left})});
const document={getElementById:id=>({'id-0':elem(-200),'id-2':elem(3)}[id]||null),getElementsByName:id=>id==='name-1'?[elem(-100)]:[]};
const result=CODE;
assert.deepStrictEqual(result,[[0,0],[1,2],[2,1],[3,-1]]);
location.search='?psload=41';assert.deepStrictEqual(CODE,[]);
console.log('5 synthetic measured-anchor and stale-load checks passed');
""".replace('CODE',code+json.dumps(rows)+')')
subprocess.run(['node','-e',program],check=True)
