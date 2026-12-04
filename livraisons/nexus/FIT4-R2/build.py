"""Rebuild using the original Nexus FIT3 JAR and a local Fabric 1.21.11 intermediary development runtime."""
from pathlib import Path
import hashlib,json,os,subprocess,tempfile,zipfile
R=Path(__file__).resolve().parent
RT=Path(os.environ.get('NEXUS_BUILD_RUNTIME',R.parent/'presets_import/runtime')).resolve()
D=Path(os.environ.get('NEXUS_COMPILE_DEPS',R.parent/'perf_bb1_20261125/compile-deps')).resolve()
B=Path(os.environ.get('NEXUS_FIT3_JAR',R/'base/Nexus-FIT3-1.21.11.jar')).resolve()
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
assert digest(B)=='5c61b0d88eea9af356096e38a1e65ad5211e1c3f922d74f3b4f8ea8d23749eb9','FIT3 originale requise'
out=R/'out';out.mkdir(exist_ok=True)
with tempfile.TemporaryDirectory() as temp:
 w=Path(temp);c=w/'classes';c.mkdir();cp=os.pathsep.join(map(str,[B,RT/'client-intermediary.jar',RT/'fabric-loader.jar',RT/'mods/skinlayers.jar',*sorted((RT/'libs').rglob('*.jar')),*sorted(D.glob('*.jar'))]))
 def run(cmd,*a):subprocess.run([str(RT/'jdk/bin'/cmd),*map(str,a)],check=True)
 run('javac','-proc:none','-encoding','UTF-8','-d',c,'-cp',cp,*sorted((R/'src').rglob('*.java')));run('javac','-proc:none','-d',w,'-cp',cp,R/'tools/Patch.java');run('java','-cp',str(w)+os.pathsep+cp,'Patch',B,c)
 changes={p.relative_to(c).as_posix():p.read_bytes() for p in c.rglob('*.class')}
 mix='nexus-fit4r2.client.mixins.json';changes[mix]=json.dumps(dict(required=True,package='net.tompsen.nexuscharacters.fitmixin',compatibilityLevel='JAVA_21',client=['InventoryLighting'])).encode()
 dest=out/'Nexus-FIT4-R2-1.21.11.jar'
 with zipfile.ZipFile(B) as old,zipfile.ZipFile(dest,'w') as new:
  for i in old.infolist():
   data=changes.pop(i.filename,old.read(i))
   if i.filename=='fabric.mod.json':
    m=json.loads(data);assert m['version'].endswith('.FIT3');m['version']=m['version'][:-4]+'FIT4.R2';m['description']+=' | FIT4-R2: persistent client meshes and inventory normals.';m['mixins'].append(dict(config=mix,environment='client'));m['entrypoints']['client'].append('net.tompsen.nexuscharacters.FitCache');data=json.dumps(m,ensure_ascii=False,indent=2).encode()
   new.writestr(i,data)
  for name,data in sorted(changes.items()):
   i=zipfile.ZipInfo(name,(2026,12,4,0,0,0));i.compress_type=zipfile.ZIP_DEFLATED;new.writestr(i,data)
 with zipfile.ZipFile(B) as a,zipfile.ZipFile(dest) as b:
  assert not b.testzip() and len(set(b.namelist()))==len(b.namelist()) and set(a.namelist())<=set(b.namelist())
  files=[n for n in a.namelist() if n.startswith(('assets/','data/','META-INF/jars/'))];assert len(files)==5193 and all(a.read(n)==b.read(n) for n in files)
  assert len(json.loads(b.read('assets/nexuscharacters/blockbench/catalog.json'))['entries'])==91
 print('BUILD_PASS',dest.name,digest(dest),dest.stat().st_size,'5193 resources unchanged; 91 catalogue entries')
