"""Checks the data against a Thaumaturge checkout: python3 -I tools/check.py <thaumaturge 1.21.1 checkout>"""
import json,glob,os,re,sys
base=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','playable-0.1/src/main/resources');tt=sys.argv[1]
L=lambda p:json.load(open(p,encoding='utf-8'))
src=''.join(open(f,encoding='utf-8').read() for f in glob.glob(tt+'/src/main/java/**/registry/*.java',recursive=True))
aspects=set(a.lower() for a in re.findall(r'IAspect> ([A-Z]+) =',open(glob.glob(tt+'/src/main/java/**/TTAspects.java',recursive=True)[0]).read()))
ent={'thaumaturge:'+os.path.basename(f)[:-5]:L(f) for f in glob.glob(tt+'/src/main/resources/data/thaumaturge/thaumaturge/research_entry/**/*.json',recursive=True)}
mine={'thaumation:'+os.path.basename(f)[:-5]:L(f) for f in glob.glob(base+'/data/thaumation/thaumaturge/research_entry/*.json')}
rec={'thaumation:'+os.path.relpath(f,base+'/data/thaumation/recipe')[:-5]:L(f) for f in glob.glob(base+'/data/thaumation/recipe/**/*.json',recursive=True)}
lang=L(base+'/assets/thaumation/lang/en_us.json');bad=[];allent={**ent,**mine};used={(e['category'],e['column'],e['row']) for e in ent.values()}
def need(ok,m):
    if not ok:bad.append(m)
def asp(l,w):[need(a['aspect'].split(':')[1] in aspects,f'{w}: aspect {a}') for a in l]
def it(i,w):
    ns,p=i.split(':');need(p in('eddy_heart','brass_mooring') if ns=='thaumation' else f'"{p}"' in src,f'{w}: item {i}')
for k,e in mine.items():
    for p in e.get('parents',[])+e.get('siblings',[]):need(p.strip('~').split('@')[0] in allent,f'{k}: parent {p}')
    need((e['category'],e['column'],e['row']) not in used,f'{k}: place taken');used.add((e['category'],e['column'],e['row']));asp(e['note_aspects'],k);need(e['name'] in lang,k+' title')
    for s in e['stages']:
        need(s['text'] in lang,s['text'])
        for r in s.get('recipes',[]):need(r in rec,f'{k}: recipe {r}')
        for o in s.get('obtain',[])+s.get('craft',[]):
            [it(i,k) for i in o['items']];[asp(v,k) for v in o.get('components',{}).values()]
        for r in s.get('required_research',[]):need(r.split('/')[-1] in aspects,f'{k}: {r}')
for k,r in rec.items():
    asp(r.get('aspects',[])+r.get('crystals',[]),k);need(r['research']['entry'] in mine,k);it(r['result']['id'],k)
    need(f'"{r["type"].split(":")[1]}"' in src,k+' type')
    for i in r.get('components',[])+list(r.get('key',{}).values())+([r['catalyst']] if 'catalyst' in r else []):
        if 'item' in i:it(i['item'],k)
        else:need('"'+i['tag'].split(':')[1]+'"' in src,f'{k}: tag {i}')
for k,v in lang.items():
    need(not re.search(r'\b(GUI|network|cell|automat\w+|battery|server|config)\b',v,re.I),f'{k}: modern word');need('—' not in v,k+' dash')
print(len(mine),'entries',len(rec),'recipes',len(lang),'texts');print('\n'.join(bad) or 'no problems');sys.exit(bool(bad))
