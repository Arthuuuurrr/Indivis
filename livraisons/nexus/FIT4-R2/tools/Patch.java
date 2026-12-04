import java.nio.file.*;import java.util.*;import java.util.zip.*;import org.objectweb.asm.*;import org.objectweb.asm.tree.*;
public class Patch implements Opcodes{
 static final String P="net/tompsen/nexuscharacters/", C=P+"FitCache", V=C+"$View", S="L"+C+"$State;", A="()[Ljava/lang/Object;";
 static MethodNode method(ClassNode n,String name,String desc){return n.methods.stream().filter(m->m.name.equals(name)&&m.desc.equals(desc)).findFirst().orElseThrow(()->new AssertionError(name+desc));}
 static MethodNode add(ClassNode n,String name,String desc){var m=new MethodNode(ACC_PUBLIC,name,desc,null,null);n.methods.add(m);return m;}
 static void get(ClassNode n,String name,String field,String type,int ret){var m=add(n,name,"()"+type);m.visitVarInsn(ALOAD,0);m.visitFieldInsn(GETFIELD,n.name,field,type);m.visitInsn(ret);}
 static void plan(ClassNode n){
  n.interfaces.add(V);n.fields.add(new FieldNode(ACC_PRIVATE,"fit2state",S,null,null));get(n,"fitLayers","layers","[[I",ARETURN);get(n,"fitCustom","cosmetics","Z",IRETURN);get(n,"fitState","fit2state",S,ARETURN);
  var put=add(n,"fitState","("+S+")V");put.visitVarInsn(ALOAD,0);put.visitVarInsn(ALOAD,1);put.visitFieldInsn(PUTFIELD,n.name,"fit2state",S);put.visitInsn(RETURN);
  var reset=add(n,"fitReset","()V");for(String x:new String[]{"cooked","firstPersonCooked"}){reset.visitVarInsn(ALOAD,0);reset.visitInsn(ACONST_NULL);reset.visitFieldInsn(PUTFIELD,n.name,x,"[Ljava/lang/Object;");}reset.visitInsn(RETURN);
  for(boolean arm:new boolean[]{false,true}){String name=arm?"cookedFirstPerson":"cooked";var old=method(n,name,A);old.name=arm?"fitBakeArm":"fitBake";old.access=ACC_PUBLIC|ACC_SYNCHRONIZED;var w=add(n,name,A);w.access=ACC_SYNCHRONIZED;w.visitVarInsn(ALOAD,0);w.visitInsn(arm?ICONST_1:ICONST_0);w.visitMethodInsn(INVOKESTATIC,C,"cooked","(L"+V+";Z)[Ljava/lang/Object;",false);w.visitInsn(ARETURN);}
 }
 public static void main(String[] args)throws Exception{try(var zip=new ZipFile(args[0])){for(String k:List.of("GenericSkinLayerSupport$Plan","NativeVoxelSurface","PosedSurfaceSupport","FirstPersonSurfaceSupport")){
  String path=P+k+".class";var n=new ClassNode();new ClassReader(zip.getInputStream(zip.getEntry(path))).accept(n,0);int num=0;
  if(k.endsWith("$Plan"))plan(n);
  else if(k.equals("NativeVoxelSurface")){var m=method(n,"emptyMesh","()Ljava/lang/Object;");for(var i:m.instructions.toArray())if(i.getOpcode()==ARETURN){var in=new InsnList();in.add(new InsnNode(DUP));in.add(new MethodInsnNode(INVOKESTATIC,C,"mark","(Ljava/lang/Object;)V",false));m.instructions.insertBefore(i,in);num++;}}
  else {boolean arm=k.startsWith("First");for(var m:n.methods){if(!arm&&m.name.equals("wrap")){var in=new InsnList();in.add(new VarInsnNode(ALOAD,0));in.add(new MethodInsnNode(INVOKESTATIC,C,"mark","(Ljava/lang/Object;)V",false));m.instructions.insert(in);}
   for(var i:m.instructions.toArray())if(i instanceof MethodInsnNode x&&x.name.equals("clean")&&x.owner.equals(P+(arm?"PosedSurfaceSupport":"ArmorPreparedSurface"))){x.owner=C;x.name=arm?"arm":"body";num++;}}}
  if(!k.endsWith("$Plan")&&num<1)throw new AssertionError(k+" not patched");var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);var out=Path.of(args[1],path);Files.createDirectories(out.getParent());Files.write(out,w.toByteArray());
 }}}
}
