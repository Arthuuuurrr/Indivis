package net.tompsen.nexuscharacters;
import java.util.*;import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;import net.fabricmc.loader.api.FabricLoader;
import dev.tr7zw.skinlayers.SkinLayersModBase;import dev.tr7zw.skinlayers.versionless.config.Config;
import net.minecraft.class_310;
public final class FitCache implements ClientModInitializer {
 public interface View{int[][] fitLayers();boolean fitCustom();Object[] fitBake()throws Exception;Object[] fitBakeArm()throws Exception;void fitReset();State fitState();void fitState(State s);}
 public interface Owned{void fitOwn();}
 public static void mark(Object mesh){if(mesh instanceof Owned o)o.fitOwn();}
 public static final class State{
  final int a,b,c,d,flags; String hash;Object[] world,arms;
  State(Config k){a=bits(k.baseVoxelSize);b=bits(k.bodyVoxelWidthSize);c=bits(k.headVoxelSize);d=bits(k.firstPersonPixelScaling);flags=flags(k);}
  boolean same(Config k){return a==bits(k.baseVoxelSize)&&b==bits(k.bodyVoxelWidthSize)&&c==bits(k.headVoxelSize)&&d==bits(k.firstPersonPixelScaling)&&flags==flags(k);}
 }
 private static int bits(float v){return Float.floatToRawIntBits(v);}
 private static int flags(Config k){return (k.irisCompatibilityMode?1:0)|(k.applySodiumWorkaround?2:0)|(k.compatibilityMode?4:0)|(k.fastRender?8:0);}
 public static Object[] cooked(View p,boolean arm)throws Exception{
  Config config=SkinLayersModBase.config;if(config==null)return arm?p.fitBakeArm():p.fitBake();
  State s=p.fitState();if(s==null||!s.same(config)){s=new State(config);p.fitReset();p.fitState(s);}
  var hot=arm?s.arms:s.world;if(hot!=null)return hot;
  if(s.hash==null){State x=s;s.hash=FitDisk.key(d->{d.writeUTF("plan");d.writeBoolean(p.fitCustom());d.writeInt(x.a);d.writeInt(x.b);d.writeInt(x.c);d.writeInt(x.d);d.writeInt(x.flags);for(int[] layer:p.fitLayers()){d.writeInt(layer.length);for(int v:layer)d.writeInt(v);}});}
  String key=FitDisk.key(d->{d.writeUTF(p.fitState().hash);d.writeBoolean(arm);});NativeVoxelSurface.Shape[] data=FitDisk.read(key,FitDisk::shapes);
  Object[] meshes=null;if(data!=null){meshes=new Object[8];for(int i=0;i<8;i++)if(data[i]!=null)meshes[i]=NativeVoxelSurface.mesh(data[i]);FitDisk.hits++;}
  if(meshes==null){meshes=arm?p.fitBakeArm():p.fitBake();FitDisk.bakes++;var capture=new NativeVoxelSurface.Shape[8];boolean valid=meshes.length==8;for(int i=0;valid&&i<8;i++)if(meshes[i]!=null){capture[i]=NativeVoxelSurface.SHAPES.get(meshes[i]);valid=capture[i]!=null;}if(valid)FitDisk.save(key,d->FitDisk.shapes(d,capture));}
  if(arm)s.arms=meshes;else s.world=meshes;return meshes;
 }
 static List<SurfaceGeometry.Polygon> clean(List<SurfaceGeometry.Polygon> in,PosedSurfaceSupport.Grid grid,int part,boolean base,boolean first,boolean world,boolean arm){
  if(world||first||base)return arm?PosedSurfaceSupport.clean(in,grid,part,base,first,world):ArmorPreparedSurface.clean(in,grid,part,base,first,world);
  String key=FitDisk.key(d->{d.writeUTF(arm?"arm-local":"body-local");d.writeInt(part);FitDisk.faces(d,in);var boxes=new ArrayList<SurfaceGeometry.Box>();var seen=Collections.newSetFromMap(new IdentityHashMap<SurfaceGeometry.Box,Boolean>());for(var c:grid.cells)for(var cell:c.values())for(var box:cell)if(seen.add(box))boxes.add(box);boxes.sort(Comparator.comparingInt((SurfaceGeometry.Box b)->b.rank).thenComparingInt(b->b.part));d.writeInt(boxes.size());for(var b:boxes){d.writeInt(b.rank);d.writeInt(b.part);for(float[] a:new float[][]{b.lo,b.hi,b.worldLo,b.worldHi,b.inverse.get(new float[16])})for(float v:a)FitDisk.f(d,v);d.writeInt(b.inverse.properties());}});
  var hit=FitDisk.read(key,FitDisk::faces);if(hit!=null){FitDisk.localHits++;return hit;}
  var real=arm?PosedSurfaceSupport.clean(in,grid,part,base,first,world):ArmorPreparedSurface.clean(in,grid,part,base,first,world);var stable=List.copyOf(real);FitDisk.localBakes++;FitDisk.save(key,d->FitDisk.faces(d,stable));return real;
 }
 public static List<SurfaceGeometry.Polygon> body(List<SurfaceGeometry.Polygon> in,PosedSurfaceSupport.Grid g,int n,boolean b,boolean f,boolean w){return clean(in,g,n,b,f,w,false);}
 public static List<SurfaceGeometry.Polygon> arm(List<SurfaceGeometry.Polygon> in,PosedSurfaceSupport.Grid g,int n,boolean b,boolean f,boolean w){return clean(in,g,n,b,f,w,true);}
 public static long warmed;private Object player;private String last;private int stage;
 public void onInitializeClient(){if(FabricLoader.getInstance().isModLoaded("skinlayers3d"))ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 private void tick(class_310 c){
  if(c.field_1724==null||c.field_1687==null){player=null;last=null;stage=0;return;}
  var dto=NexusCharacters.selectedCharacter;String val=dto==null?null:dto.skinUsername();if(player!=c.field_1724||!Objects.equals(last,val)){player=c.field_1724;last=val;stage=val!=null&&val.startsWith(PresetSkinSupport.MARKER_PREFIX)?1:0;}
  if(stage==0)return;
  try{String id=PresetSkinSupport.markerId(val);if(id==null){stage=0;return;}var tex=PresetSkinSupport.textures(id);if(tex==null){stage=0;return;}
    var method=GenericSkinLayerSupport.class.getDeclaredMethod("plan",String.class);method.setAccessible(true);var get=GenericSkinLayerSupport.class.getDeclaredMethod("textureKey",Object.class);get.setAccessible(true);View plan=(View)method.invoke(null,get.invoke(null,tex));
    if(plan==null){stage=0;return;}synchronized(plan){cooked(plan,stage==2);}if(stage==2){warmed++;stage=0;}else stage=2;
  }catch(Exception e){stage=0;NexusCharacters.LOGGER.debug("Nexus: préparation anticipée différée au rendu",e);}
 }
}
