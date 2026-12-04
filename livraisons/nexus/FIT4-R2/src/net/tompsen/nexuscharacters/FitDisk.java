package net.tompsen.nexuscharacters;
import java.io.*;import java.nio.file.*;import java.security.*;import java.util.*;import java.util.concurrent.*;import java.util.zip.*;import java.util.stream.*;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Vector3f;

/** Untrusted, optional client cache. Never used to save character or server data. */
public final class FitDisk {
 static final int CAP=16*1024*1024, MAGIC=0x46543232;
 static final long LIMIT=128L*1024*1024;
 static final String VERSION="FIT4.R2:3:"+FabricLoader.getInstance().getModContainer("skinlayers3d").map(c->c.getMetadata().getVersion().getFriendlyString()).orElse("none");
 static final Path ROOT=FabricLoader.getInstance().getGameDir().resolve("cache/nexuscharacters/fit4-r2-v3");
 static final ThreadPoolExecutor WRITER=new ThreadPoolExecutor(1,1,1,TimeUnit.MINUTES,new ArrayBlockingQueue<>(12),r->{Thread t=new Thread(r,"Nexus-appearance-cache");t.setDaemon(true);return t;});
 static volatile long hits,writes,bakes,localHits,localBakes;
 interface Output {void put(DataOutputStream d)throws IOException;}
 interface Input<T>{T read(DataInputStream d)throws Exception;}
 static String key(Output write){
  try{var md=MessageDigest.getInstance("SHA-256");try(var d=new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),md))){d.writeUTF(VERSION);write.put(d);}return HexFormat.of().formatHex(md.digest());}catch(Exception e){throw new IllegalStateException(e);}
 }
 static int count(DataInputStream d,int max)throws IOException{int n=d.readInt();if(n<0||n>max)throw new IOException("size");return n;}
 static void f(DataOutputStream d,float v)throws IOException{d.writeInt(Float.floatToRawIntBits(v));}
 static float f(DataInputStream d)throws IOException{float v=Float.intBitsToFloat(d.readInt());if(!Float.isFinite(v))throw new IOException("float");return v;}
 static void faces(DataOutputStream d,List<SurfaceGeometry.Polygon> ps)throws IOException{
  d.writeInt(ps.size());for(var p:ps){d.writeInt(p.rank());var n=p.normal();d.writeBoolean(n!=null);if(n!=null){f(d,n.x);f(d,n.y);f(d,n.z);}d.writeInt(p.vertices().size());for(var v:p.vertices()){f(d,v.x());f(d,v.y());f(d,v.z());f(d,v.u());f(d,v.v());}}
 }
 static List<SurfaceGeometry.Polygon> faces(DataInputStream d)throws IOException{
  int n=count(d,140000);if(n>d.available()/9)throw new IOException("polygon count");var ps=new ArrayList<SurfaceGeometry.Polygon>(n);
  while(n-->0){int rank=d.readInt();Vector3f normal=d.readBoolean()?new Vector3f(f(d),f(d),f(d)):null;int k=count(d,512);if(k>d.available()/20)throw new IOException("vertex count");var vs=new ArrayList<SurfaceGeometry.Vertex>(k);while(k-->0)vs.add(new SurfaceGeometry.Vertex(f(d),f(d),f(d),f(d),f(d)));ps.add(new SurfaceGeometry.Polygon(List.copyOf(vs),normal,rank));}return List.copyOf(ps);
 }
 static void shapes(DataOutputStream d,NativeVoxelSurface.Shape[] shapes)throws IOException{d.writeInt(shapes.length);for(var s:shapes){d.writeBoolean(s!=null);if(s==null)continue;faces(d,s.faces());d.writeInt(s.boxes().size());for(var b:s.boxes()){d.writeInt(b.rank());for(float v:b.lo())f(d,v);for(float v:b.hi())f(d,v);}}}
 static NativeVoxelSurface.Shape[] shapes(DataInputStream d)throws IOException{
  if(d.readInt()!=8)throw new IOException("parts");var out=new NativeVoxelSurface.Shape[8];for(int i=0;i<8;i++){if(!d.readBoolean())continue;var ps=faces(d);int k=count(d,140000);if(k>d.available()/28)throw new IOException("bounds");var bs=new ArrayList<NativeVoxelSurface.Bounds>(k);while(k-->0){int r=d.readInt();bs.add(new NativeVoxelSurface.Bounds(new float[]{f(d),f(d),f(d)},new float[]{f(d),f(d),f(d)},r));}out[i]=new NativeVoxelSurface.Shape(ps,List.copyOf(bs));}return out;
 }
 static <T>T read(String k,Input<T> input){
  try(var z=new DataInputStream(new GZIPInputStream(Files.newInputStream(ROOT.resolve(k+".gz"))))){if(z.readInt()!=MAGIC||!k.equals(z.readUTF()))return null;int n=count(z,CAP);byte[] raw=z.readNBytes(n);if(raw.length!=n||z.read()!=-1)return null;try(var d=new DataInputStream(new ByteArrayInputStream(raw))){T v=input.read(d);return d.read()==-1?v:null;}}catch(Exception e){return null;}
 }
 static void save(String k,Output output){try{WRITER.execute(()->{
  Path tmp=null;try{Files.createDirectories(ROOT);var raw=new ByteArrayOutputStream();try(var d=new DataOutputStream(new FilterOutputStream(raw){int count;public void write(int a)throws IOException{check(1);out.write(a);}public void write(byte[] b,int s,int l)throws IOException{check(l);out.write(b,s,l);}void check(int n)throws IOException{if(n>CAP-count)throw new IOException("limit");count+=n;}})){output.put(d);}
   tmp=Files.createTempFile(ROOT,"pending-",".tmp");try(var z=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))){z.writeInt(MAGIC);z.writeUTF(k);z.writeInt(raw.size());raw.writeTo(z);}
   Path dest=ROOT.resolve(k+".gz");try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}tmp=null;writes++;prune();
  }catch(Exception ignored){}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}});}catch(RejectedExecutionException ignored){}}
 private static void prune()throws IOException{try(var files=Files.list(ROOT)){var list=files.filter(p->p.getFileName().toString().matches("[0-9a-f]{64}\\.gz")).sorted(Comparator.comparingLong(p->p.toFile().lastModified())).toList();long total=0;for(Path p:list)total+=Files.size(p);for(Path p:list){if(total<=LIMIT)break;long n=Files.size(p);if(Files.deleteIfExists(p))total-=n;}}}
}
