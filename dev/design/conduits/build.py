# Puts the scripts inside the page, so a browser can never mix an old script with a new page.
import re,os
os.chdir(os.path.dirname(os.path.abspath(__file__)));os.makedirs('dist',exist_ok=True)
h=open('index.html').read()
early="""<script>addEventListener('error',e=>{const n=document.getElementById('note');if(n&&!n.hidden&&(e.message||e.target.tagName==='SCRIPT')){n.firstChild.textContent='The mockup could not start: '+(e.message||'a file did not load')+'.';const b=document.getElementById('again');b.hidden=false}},true);document.getElementById('again').onclick=()=>location.reload()</script>\n"""
h=h.replace('<script src="https://cdnjs',early+'<script src="https://cdnjs',1)
h=re.sub(r'<script src="(\w+\.js)"></script>',lambda m:'<script>\n'+open(m[1]).read()+'</script>',h)
assert 'src="items' not in h and 'src="conduits' not in h
open('dist/index.html','w').write(h)
