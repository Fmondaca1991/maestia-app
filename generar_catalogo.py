"""Genera catalogo.json desde el paquete publico @wfcd/items.

Uso:  python3 generar_catalogo.py <carpeta package/ de @wfcd/items> <catalogo.json>

Si el archivo de salida ya existe, conserva los objetos que la fuente deje de traer,
porque la app guarda el progreso por id. Solo usa la biblioteca estandar de Python.
"""
import datetime, os
if len(__import__("sys").argv) != 3:
    raise SystemExit(__doc__)
import json,collections,re,sys
PKG,SALIDA=sys.argv[1:3]
D=os.path.join(PKG,'data','json','')
L=lambda n:json.load(open(D+n+'.json'))
C={c['uniqueName']:c for c in L('Components')}
S='Warframes Primary Secondary Melee Arch-Gun Arch-Melee Archwing Sentinels SentinelWeapons Pets Misc'.split()
A=[(s,x) for s in S for x in L(s) if x.get('masterable')]
N={x['uniqueName']:x['name'] for _,x in A}
ITEM={x['name']:(s,x) for s,x in A}
rel={}
for r in L('Relics'):
    base=' '.join(r['name'].split()[:2]); rel[base]=rel.get(base,False) or (bool(r.get('locations')) and not r.get('vaulted'))
SKIP=re.compile(r'/MiscItems/|/Resources?/(?!Mechs)|/Research/|RailjackMiscItems|/Gems/|/Fish/|/Items/(?!.*Mech)|/Keys/')
def src(k):
    ds=k.get('drops') or []
    rs=[' '.join(d['location'].split()[:2]) for d in ds if 'Relic' in d['location']]
    if rs:
        rs=list(dict.fromkeys(rs)); live=[r for r in rs if rel.get(r)]
        return ('R',live[:2]) if live else ('V',rs[:1])
    if ds:
        b=max(ds,key=lambda d:d.get('chance') or 0); return ('D',b['location'],b.get('chance'))
    return None
P={'Blueprint':'Plano','Chassis':'Chasis','Neuroptics':'Neurópticas','Systems':'Sistemas','Barrel':'Cañón','Barrels':'Cañones','Receiver':'Receptor','Receivers':'Receptores','Stock':'Culata','Blade':'Hoja','Blades':'Hojas','Handle':'Mango','Hilt':'Empuñadura','Grip':'Agarre','String':'Cuerda','Upper Limb':'Pala superior','Lower Limb':'Pala inferior','Link':'Enlace','Head':'Cabeza','Disc':'Disco','Ornament':'Ornamento','Gauntlet':'Guantelete','Boot':'Bota','Harness':'Arnés','Wings':'Alas','Carapace':'Caparazón','Cerebrum':'Cerebro','Band':'Correa','Buckle':'Hebilla','Pouch':'Bolsa','Stars':'Estrellas','Guard':'Guarda','Hook':'Gancho','Heatsink':'Disipador','Chain':'Cadena','Motor':'Motor','Engine':'Motor','Subcortex':'Subcórtex'}
Q={'Assassination':'asesinato','Defense':'defensa','Survival':'supervivencia','Disruption':'disrupción','Caches':'alijos','Skirmish':'escaramuza','Spy':'espionaje','Exterminate':'exterminio','Ascension':'ascensión','Infested Salvage':'rescate infestado','Defection':'deserción'}
PL={'Earth':'Tierra','Mercury':'Mercurio','Mars':'Marte','Saturn':'Saturno','Uranus':'Urano','Neptune':'Neptuno','Pluto':'Plutón','Veil Proxima':'Velo Próxima','Kuva Fortress':'Fortaleza Kuva','Phobos':'Fobos','Ceres':'Ceres','Jupiter':'Júpiter'}
def es(l):
    l=l.replace(', Rotation ',', rot. ')
    if l.startswith('Duviri/Endless'): return 'Circuito de Duviri'
    m=re.match(r'Cephalon Simaris, (?:Complete |Unlock through |Defeat )?(.*)',l)
    if m: return 'Simaris (tras '+m[1].replace(' (Quest)','').replace(' Junction',', unión')+')'
    if l=='Cephalon Simaris': return 'Cephalon Simaris'
    m=re.match(r'(.*?) \(Level\s+(\d+) - (\d+) (.*?) Bounty\)(.*)',l)
    if m: return 'Contrato '+m[4]+' nv. '+m[2]+'-'+m[3]+m[5]
    m=re.match(r'(.*?) \((Hok|Father|Loid|Legs|Rude Zuud|Chipper|Cavalero|The Business)\), (.*)',l)
    if m: return m[2]+' ('+m[1]+'), '+m[3]
    m=re.match(r'([^/]+)/([^(]+?)(?: \((.*?)\))?(, rot.*)?$',l)
    if m: return m[2]+', '+PL.get(m[1],m[1])+(' ('+Q.get(m[3],m[3])+')' if m[3] else '')+(m[4] or '')
    return l.replace('Void Storm','Tormenta del Vacío').replace('Nightmare Granum Void','Vacío Granum pesadilla').replace('Extended Granum Void','Vacío Granum extendido').replace('Granum Void','Vacío Granum')
def psrc(k):
    ds=k.get('drops') or []
    r=src(k)
    if not r: return None
    if r[0]=='R': return 'Reliquia '+' o '.join(r[1])
    if r[0]=='V': return 'En bóveda: '+r[1][0]
    nd=[d for d in ds if not re.match('Duviri/|Cephalon Simaris',d['location'])] or ds
    return es(max(nd,key=lambda d:d.get('chance') or 0)['location'])
ENEMIGOS='Enemigos y jefes'
VENDE={'Ostron':'Cetus','Quills':'Cetus','Solaris United':'Fortuna','Vox Solaris':'Fortuna','Ventkids':'Fortuna','Entrati':'Deimos','NecraLoid':'Deimos','The Holdfasts':'Zariman',"Kahl's Garrison":'Guarnición de Kahl','Operational Supply':'Evento',
 'Arbiters of Hexis':'Sindicatos','Cephalon Suda':'Sindicatos','Steel Meridian':'Sindicatos','New Loka':'Sindicatos','Red Veil':'Sindicatos','The Perrin Sequence':'Sindicatos'}
CONTRATO={'Cetus':'Cetus','Ghoul':'Cetus','Orb Vallis':'Fortuna','Fortuna':'Fortuna','Cambion':'Deimos','Necralisk':'Deimos','Isolation':'Deimos','Zariman':'Zariman','WF1999':'Höllvania'}
FIJAS=[('Mercado','Mercado','vendedor'),('Dojo','Dojo del clan','dojo'),('Baro',"Baro Ki'Teer",'vendedor'),('Lich','Lich de Kuva','enemigo'),('Hermana','Hermana de Parvos','enemigo'),('Ergo Glast','Ergo Glast (relés)','vendedor'),('Invasiones','Invasiones','mision'),('Sindicato','Sindicatos','vendedor'),('Aventura','Aventuras','otro'),('Railjack','Railjack','otro'),('Incubadora','Incubadora de la nave','otro'),('Regalo','Regalos de aniversario','evento'),
 ('Cetus','Cetus','vendedor'),('Fortuna','Fortuna','vendedor'),('Deimos','Deimos','vendedor'),('Duviri','Duviri','vendedor'),('Europa','Europa','mision'),('Höllvania','Höllvania','enemigo')]
def zona_de(l):
    """Zona, tipo y detalle de un lugar de la fuente."""
    if l.startswith('Cephalon Simaris'): return 'Cephalon Simaris','vendedor',es(l)
    if l.startswith('Operation: '): return 'Evento','evento',l[11:].replace(', Rotation ',', rot. ')
    if 'Bounty)' in l:
        for k,z in CONTRATO.items():
            if k in l: return z,'contrato',es(l)
    m=re.match(r'([^/(]+?)(?: \([^)]*\))?, ',l)
    if m and m[1] in VENDE:
        z=VENDE[m[1]]; return z,'evento' if z=='Evento' else 'vendedor',es(l)
    if l.startswith('Duviri/Endless'): return 'Duviri','mision','Circuito de Duviri'
    if l.startswith('Duviri'): return 'Duviri','mision',es(l)
    if l.startswith('Void Storm'): return 'Railjack','mision',es(l)
    if 'Granum Void' in l: return 'Vacío Granum','mision',es(l)
    if l.startswith('Nokko:'): return 'Deimos','mision',es(l)
    if 'Sanctuary Onslaught' in l: return 'Ataque al Santuario','mision',l.replace('Elite Sanctuary Onslaught','Élite').replace('Sanctuary Onslaught','Normal').replace(', Rotation ',', rot. ')
    if l.startswith('Zariman'): return 'Zariman','mision',es(l)
    if 'Deimos' in l and '/' not in l: return 'Deimos','mision',es(l)
    if '/' in l:
        z=l.split('/')[0]; z='Deimos' if 'Deimos' in z else z; return PL.get(z,z),'mision',es(l)
    return ENEMIGOS,'enemigo',es(l)
def lugares(k,w):
    """Todas las zonas donde se consigue una pieza, con hasta 3 detalles por zona, del mas probable al menos."""
    if w.startswith(('Arma aparte','Ver en la wiki','Exclusivo')): return []
    ds=sorted((k or {}).get('drops') or [],key=lambda d:(-(d.get('chance') or 0),d['location']))
    rs=list(dict.fromkeys(' '.join(d['location'].split()[:2]) for d in ds if 'Relic' in d['location']))
    L=[]
    if rs:
        vivas=[r for r in rs if rel.get(r)]
        L=[('Reliquias '+r.split()[0],'reliquia',r) for r in sorted(vivas)] or [('En bóveda','boveda',r) for r in sorted(rs)]
    L+=[zona_de(d['location']) for d in ds if 'Relic' not in d['location']]
    if not L:
        L=[next(((z,t,w) for k2,z,t in FIJAS if k2 in w),('Otros','otro',w))]
    out={}
    for z,t,d in L:
        e=out.setdefault(z,{'zona':z,'tipo':t,'detalles':[]})
        if d not in e['detalles'] and len(e['detalles'])<3: e['detalles'].append(d)
    return list(out.values())
DOJO='Banshee Nezha Volt Wukong Zephyr Vauban Dagath Yareli Djinn Helios Amesha Elytron Itzal'.split()
MARK='Braton Lato Lex Strun Carrier Dethcube Shade Wyrm Diriga'.split()
INV=['Latron Wraith','Strun Wraith','Snipetron Vandal','Karak Wraith','Dera Vandal','Twin Vipers Wraith','Sheev']
BARO=['Mara Detron','Supra Vandal','Vulkar Wraith','Viper Wraith','Machete Wraith','Halikar Wraith','Prova Vandal','Quanta Vandal']
FND=['Excalibur Prime','Lato Prime','Skana Prime']
SY={'Vaykor':'Steel Meridian','Telos':'Arbiters of Hexis','Synoid':'Cephalon Suda','Secura':'The Perrin Sequence','Rakta':'Red Veil','Sancti':'New Loka'}
def fallback(s,x):
    n=x['name'];w=n.split()[0]
    if n in FND: return 'Exclusivo de Fundadores'
    if n in DOJO: return 'Dojo del clan'
    if n in INV: return 'Invasiones'
    if n in BARO or w=='Prisma': return "Baro Ki'Teer"
    if n in MARK or w.startswith('Mk1'): return 'Mercado'
    if w in SY: return 'Sindicato: '+SY[w]
    if w=='Kuva': return 'Lich de Kuva'
    if n in('Tenet Agendus','Tenet Exec','Tenet Grigori','Tenet Livia','Tenet Ferrox'): return 'Ergo Glast (relés)'
    if w=='Tenet' or 'Hound' in n: return 'Hermana de Parvos'
    if 'Coda' in n: return 'Coda technocyte, Höllvania'
    if w=='Dex': return 'Regalo de aniversario'
    if n in('Voidrig','Bonewidow','Cortege','Morgha'): return 'Entrati y Loid, Deimos'
    if n=='Kullervo': return 'Acrithis, Duviri'
    if n=='Grendel': return 'Misiones de Grendel, Europa'
    if n in('Excalibur Umbra','Skiajati'): return 'Aventura The Sacrifice'
    if n=='Odonata': return 'Aventura The Archwing'
    if s=='SentinelWeapons': return 'Viene con su compañero'
    if 'Kubrow' in n or 'Kavat' in n or n=='Helminth Charger': return 'Incubadora de la nave'
    if 'Vulpaphyla' in n or 'Predasite' in n: return 'Son (Entrati), Deimos'
    if 'Moa' in n: return 'Legs, Fortuna'
    return 'Ver en la wiki'
GR=['Warframes','Warframes Prime','Primarias','Secundarias','Melé','Compañeros','Archwing y Necramechs','Modulares']
def grp(s,x):
    t=x.get('type')
    if t=='Necramech' or s in('Arch-Gun','Arch-Melee','Archwing'): return 6
    if t in('Zaw Component','Kitgun Component','K-Drive Component') or x['name']=='Sirocco': return 7
    if s=='Warframes': return 1 if x['name'].endswith('Prime') else 0
    if s in('Sentinels','SentinelWeapons','Pets'): return 5
    return {'Primary':2,'Secondary':3,'Melee':4}[s]
rows=[[] for _ in GR];seen=set();srcs={};pn={};unk=collections.Counter()
ix=lambda d,k:d.setdefault(k,len(d))
mk=collections.Counter();META={}
for s,x in A:
    n=x['name']
    if n in seen or n=='Orion & Sirius' : continue
    seen.add(n); ps=[]; fb=fallback(s,x)
    cs=x.get('components',[]); clan=any('ClanTech' in c['uniqueName'] or '/Research/' in c['uniqueName'] for c in cs)
    cnt=collections.OrderedDict()
    for c in cs:
        u=c['uniqueName']
        if u in N: cnt[u]=cnt.get(u,0)+(c.get('itemCount') or 1);continue
        if SKIP.search(u): continue
        cnt[u]=max(cnt.get(u,0),c.get('itemCount') or 1)
    for u,q in cnt.items():
        if u in N: p,w=N[u],'Arma aparte: súbela antes'
        else:
            k=C.get(u); u2=u.split('/')[-1]
            nm=k['name'] if k else re.sub(r'(Thano|Necro)mechPart|Item$|Thanotech(ArchGun|GrenadeLauncher)','',u2)
            nm={'WeaponPod':'Módulo de arma'}.get(nm,nm)
            p=P.get(nm,nm)
            # Pieza de otro objeto, como las Neuropticas de Volt que pide Chroma
            m=re.search(r'component of the (.+?)(?: Warframe)?\.$',(k or {}).get('description') or '')
            otro=ITEM.get(m[1]) if m and m[1]!=n else None
            if otro: p+=' de '+m[1]
            if nm not in P: unk[nm]+=1
            w=psrc(k) if k else None
            if not w:
                if nm=='Blueprint' and fb=='Ver en la wiki' or (nm=='Blueprint' and x.get('bpCost') and fb!='Dojo del clan'):
                    w=('Dojo del clan' if clan else 'Mercado, '+format(x['bpCost'],',').replace(',','.')+' cr') if x.get('bpCost') else ('Dojo del clan' if clan else fb)
                    mk[('D ' if clan else 'M ' if x.get('bpCost') else 'W ')+n]+=1
                else: w=fallback(*otro) if otro else fb
        if q>1: p+=' x'+str(q)
        ps.append((p,w,lugares(None if u in N else C.get(u),w)))
    ps.sort(key=lambda a:a[0]!='Plano')
    if not ps: ps=[('Ejemplar',fb,lugares(None,fb))]
    g=grp(s,x); per=200 if (s in('Warframes','Archwing','Sentinels','Pets') or x.get('type')=='K-Drive Component') else 100
    cap=40 if x.get('maxLevelCap')==40 or x.get('type')=='Necramech' else 30
    rows[g].append((n,per,cap,ps)); META[n]=(x['uniqueName'],x.get('masteryReq') or 0,bool(x.get('isPrime')),[N[u] if u in N else None for u in cnt])
for n in['Vermisplicer','Sporelacer']: rows[7].append((n,100,30,[('Cámara',{'Vermisplicer':'Father (Entrati), Deimos','Sporelacer':'Father (Entrati), Deimos'}[n])]))
for n in'Mote Raplak Shwaak Granmu Rahn Cantic Lega Klamora'.split(): rows[7].append((n+' (amp)',100,30,[('Prisma','Onkko, Cetus' if n in('Raplak','Shwaak','Granmu','Rahn') else 'Quills, Cetus' if n=='Mote' else 'Little Duck, Fortuna')]))
rows[6].append(('Plexus',200,30,[('Plexus','Railjack')]))

def objetos():
    out=[]
    for gi,r in enumerate(rows):
        r.sort(key=lambda a:a[0].lower())
        for n,per,cap,ps in r:
            uid,mr,prime,_=META.get(n,('manual/'+re.sub(r'\W+','-',n.lower()).strip('-'),0,False,[]))
            L=[]
            for p,w,*z in ps:
                m=re.match(r'(.*) x(\d+)$',p); nm=m[1] if m else p; q=int(m[2]) if m else 1
                d={'nombre':nm,'cantidad':q,'donde':w,'lugares':z[0] if z else lugares(None,w)}
                if w.startswith('Arma aparte'): d['objetoId']=META[nm][0]
                L.append(d)
            out.append({'id':uid,'nombre':n,'grupo':GR[gi],'puntosPorRango':per,'rangoMax':cap,'maestriaRequerida':mr,'prime':prime,'obtenible':not any('Fundadores' in p['donde'] for p in L),'piezas':L})
    return out

nuevos=objetos()
if len({o['id'] for o in nuevos})!=len(nuevos): raise SystemExit('Hay ids repetidos')
antes=json.load(open(SALIDA,encoding='utf-8')) if os.path.exists(SALIDA) else {'version':0,'objetos':[]}
ids={o['id'] for o in nuevos}; viejos={o['id'] for o in antes['objetos']}
if len(nuevos)<0.9*len(viejos): raise SystemExit(f'La fuente trae {len(nuevos)} objetos y habia {len(viejos)}: no se guarda')
conservados=[o for o in antes['objetos'] if o['id'] not in ids]
todos=nuevos+conservados
if todos==antes['objetos']: print('Sin cambios'); raise SystemExit(0)
ver=json.load(open(os.path.join(PKG,'package.json'),encoding='utf-8'))['version']
json.dump({'version':antes['version']+1,'fecha':datetime.date.today().isoformat(),'fuente':'@wfcd/items '+ver,'objetos':todos},open(SALIDA,'w',encoding='utf-8'),ensure_ascii=False,indent=1)
print(f'{len(todos)} objetos. Nuevos: '+(', '.join(o['nombre'] for o in nuevos if o['id'] not in viejos)[:1500] if viejos else 'primera version'))
