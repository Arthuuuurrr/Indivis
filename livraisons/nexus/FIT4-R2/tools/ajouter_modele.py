"""Ajoute une coiffure ou une barbe Bedrock statique au catalogue Nexus FIT2/FIT3/FIT4-R2.
Python 3.9+ sans dépendance. Voir --help. N'écrase aucun JAR existant."""
import argparse, json, math, re, shutil, struct, tempfile, zipfile, zlib
from pathlib import Path
ROOT='assets/nexuscharacters/'
CAT=ROOT+'blockbench/catalog.json'
RACES=('human','nordic','dwarf','wood_elf','high_elf')
def besoin(test,message):
    if not test:raise ValueError(message)
def vec(x,n):return isinstance(x,list) and len(x)==n and all(type(v) in (float,int) and math.isfinite(v) for v in x)
def permis(obj,noms,nom):
    besoin(isinstance(obj,dict),'Objet attendu : '+nom)
    inconnus=set(obj)-set(noms.split())
    besoin(not inconnus,'Champs non pris en charge dans '+nom+': '+str(sorted(inconnus)))
def texture_png(data):
    besoin(data[:8]==b'\x89PNG\r\n\x1a\n','Texture PNG requise')
    pos=8;w=h=None;image=False
    while pos+12<=len(data):
        n=struct.unpack('>I',data[pos:pos+4])[0];key=data[pos+4:pos+8];chunk=data[pos+8:pos+8+n]
        besoin(pos+12+n<=len(data) and zlib.crc32(key+chunk)==struct.unpack('>I',data[pos+8+n:pos+12+n])[0],'PNG tronqué ou endommagé')
        if pos==8:
            besoin(key==b'IHDR' and n==13,'En-tête PNG invalide');w,h=struct.unpack('>II',chunk[:8]);besoin(0<w<=4096 and 0<h<=4096,'Dimensions PNG hors limite')
        if key==b'IDAT':image=True
        if key in (b'acTL',b'fcTL',b'fdAT'):raise ValueError('Un PNG animé ne convient pas ici')
        pos+=12+n
        if key==b'IEND':
            besoin(n==0 and image and pos==len(data),'PNG incomplet');return w,h
    raise ValueError('PNG sans fin')
def verifier(raw,png):
    doc=json.loads(raw.decode('utf-8-sig'));permis(doc,'format_version minecraft:geometry','la géométrie')
    besoin(doc.get('format_version')=='1.12.0','Exporter en géométrie Bedrock 1.12.0')
    models=doc.get('minecraft:geometry');besoin(isinstance(models,list) and len(models)==1,'Un seul modèle par fichier')
    g=models[0];permis(g,'description bones','le modèle');desc=g['description']
    permis(desc,'identifier texture_width texture_height visible_bounds_width visible_bounds_height visible_bounds_offset','la description')
    besoin(texture_png(png)==(desc['texture_width'],desc['texture_height']),'Dimensions du PNG différentes de celles de la géométrie')
    items=g['bones'];besoin(isinstance(items,list) and 0<len(items)<=256,'Entre 1 et 256 os requis');bones={};count=0
    for b in items:
        permis(b,'name parent pivot rotation cubes mirror inflate','un os');name=b['name']
        besoin(isinstance(name,str) and name and name not in bones and '/' not in name,'Nom d’os vide, dupliqué ou contenant /')
        bones[name]=b;besoin(vec(b.get('pivot',[0,0,0]),3) and vec(b.get('rotation',[0,0,0]),3),'Pivot ou angle invalide : '+name)
        for c in b.get('cubes',[]):
            permis(c,'origin size uv rotation pivot inflate mirror','un cube')
            besoin(vec(c.get('origin'),3) and vec(c.get('size'),3) and min(c['size'])>=0,'Origine ou taille de cube invalide : '+name)
            besoin(vec(c.get('pivot',[0,0,0]),3) and vec(c.get('rotation',[0,0,0]),3),'Pivot ou angle de cube invalide')
            besoin(vec(c.get('uv'),2) and all(v==int(v) for v in c['uv']),'UV boîte [u,v] entiers requis, pas d’UV par face')
            for obj in (b,c):
                besoin(type(obj.get('mirror',False)) is bool,'mirror doit être un booléen')
                n=obj.get('inflate',0);besoin(type(n) in (int,float) and math.isfinite(n),'inflate invalide')
            count+=1
    besoin('head' in bones and 'parent' not in bones['head'] and vec(bones['head'].get('pivot'),3) and bones['head']['pivot']==[0,24,0],'Racine head au pivot [0,24,0] requise')
    for n in bones:
        seen=set();t=n
        while t!='head':
            besoin(t in bones and t not in seen,'Os orphelin ou boucle : '+n);seen.add(t);t=bones[t].get('parent')
    besoin(0<count<=4096,'Modèle vide ou supérieur à 4096 cubes')
    return count
def ajouter(a):
    bes=besoin;bes(re.fullmatch('bb_[a-z][a-z0-9_]{1,48}',a.id),'Identifiant attendu : bb_nom_unique')
    bes(a.type!='barbes' or len(a.id)<=12,'Identifiant de barbe trop long : 12 caractères maximum, préfixe compris, pour permettre toutes les teintes.')
    bes(a.nom.strip() and len(a.nom.strip())<=80,'Nom vide ou trop long')
    races=list(dict.fromkeys(a.races));bes(a.type!='barbes' or not {'wood_elf','high_elf'}.intersection(races),'Le catalogue de l’Indivis ne propose pas de barbe aux elfes')
    bes(a.type!='barbes' or a.numero is None,'--numero ne concerne que les coiffures')
    garder=[]
    for color in a.proteger or []:
        s=color.lstrip('#');bes(re.fullmatch('[0-9a-fA-F]{6}',s),'Couleur à protéger : RRGGBB');garder.append(int(s,16))
    bes(a.jar.resolve()!=a.sortie.resolve() and not a.sortie.exists(),'Choisir un NOUVEAU nom de JAR de sortie')
    geo=a.modele.read_bytes();png=a.texture.read_bytes();count=verifier(geo,png)
    with zipfile.ZipFile(a.jar) as z,tempfile.TemporaryFile() as tmp:
        meta=json.loads(z.read('fabric.mod.json'));bes(meta['id']=='nexuscharacters' and meta['version'].endswith(('.FIT2','.FIT3','.FIT4.R2')),'JAR Nexus FIT2/FIT3/FIT4-R2 requis')
        cat=json.loads(z.read(CAT));es=cat['entries'];bes(all(not(e['kind']==a.type and e['id']==a.id) for e in es),'Ce modèle existe déjà')
        relative='blockbench/'+a.type+'/'+a.id;gp=relative+'.geo.json';tp='textures/'+relative+'.png';new={ROOT+gp:geo,ROOT+tp:png};idx=0
        if a.type=='coiffures':
            prefix=ROOT+'appearance_parts_v064/hair/hair_';used={e['hair_id'] for e in es}
            def libre(i):return i not in used and prefix+str(i)+'.png' not in z.namelist()
            idx=a.numero if a.numero is not None else next((i for i in range(541,10000) if libre(i)),0)
            bes(500<=idx<=9999 and libre(idx),'Numéro de coiffure déjà utilisé ou hors intervalle 500–9999')
            new[prefix+str(idx)+'.png']=z.read(prefix+'500.png')
        bes(not set(new).intersection(z.namelist()),'Collision avec une ressource déjà présente')
        es.append(dict(kind=a.type,id=a.id,hair_id=idx,label=a.nom.strip(),races=races,alias_none=False,geometry=gp,texture=tp,cubes=count,source=a.type+'/'+a.id+'.geo.json',preserve_colors=sorted(set(garder))))
        adapt='assets/nexuscharacters/blockbench/beards_low_eyes.txt'
        bes(not a.yeux_bas or (a.type=='barbes' and adapt in z.namelist()),'--yeux-bas concerne les barbes ajoutées à FIT3')
        with zipfile.ZipFile(tmp,'w',compression=zipfile.ZIP_DEFLATED) as out:
            for info in z.infolist():out.writestr(info,(json.dumps(cat,indent=2,ensure_ascii=False)+'\n').encode() if info.filename==CAT else (z.read(info).rstrip(b'\n')+b'\n'+a.id.encode('ascii')+b'\n') if info.filename==adapt and a.yeux_bas else z.read(info))
            for path,data in new.items():out.writestr(path,data)
        with zipfile.ZipFile(tmp) as done:bes(done.testzip() is None,'Erreur CRC dans le JAR')
        tmp.seek(0)
        dest=a.sortie.open('xb')
        try:
            with dest:shutil.copyfileobj(tmp,dest)
        except BaseException:
            a.sortie.unlink(missing_ok=True);raise
    print('Ajouté :',a.nom,'|',a.id,'|',count,'cubes |',','.join(races),('| coiffure '+str(idx)) if idx else '', '|',a.sortie)
def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('jar',type=Path);p.add_argument('sortie',type=Path)
    p.add_argument('--type',choices=['coiffures','barbes'],required=True);p.add_argument('--id',required=True);p.add_argument('--nom',required=True)
    p.add_argument('--modele',type=Path,required=True);p.add_argument('--texture',type=Path,required=True);p.add_argument('--races',choices=RACES,nargs='+',required=True)
    p.add_argument('--yeux-bas',action='store_true',help='FIT3 : baisser cette barbe d’un pixel supplémentaire seulement pour les yeux 4 en position basse');p.add_argument('--numero',type=int);p.add_argument('--proteger',nargs='*',help='Couleurs décoratives RRGGBB qui ne doivent pas être reteintes')
    try:ajouter(p.parse_args())
    except (ValueError,TypeError,KeyError,OSError,zipfile.BadZipFile) as ex:p.exit(2,'Refusé : '+str(ex)+'\n')
if __name__=='__main__':main()
