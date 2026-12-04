package net.tompsen.nexuscharacters.fitmixin;
import dev.tr7zw.skinlayers.render.CustomizableModelPart;import net.minecraft.*;import net.tompsen.nexuscharacters.FitCache;
import org.joml.*;import org.spongepowered.asm.mixin.*;import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=CustomizableModelPart.class,remap=false) public abstract class InventoryLighting implements FitCache.Owned{
 @Unique private boolean nexusFitOwned;
 public void fitOwn(){nexusFitOwned=true;}
 @Redirect(method="compile",at=@At(value="INVOKE",target="Lorg/joml/Matrix3f;transform(Lorg/joml/Vector3f;)Lorg/joml/Vector3f;"),require=1)
 private Vector3f fitNormal(Matrix3f m,Vector3f n,class_630 model,class_4587.class_4665 pose,class_4588 consumer,int light,int overlay,int color){return nexusFitOwned?pose.method_56820(n.x,n.y,n.z,n):m.transform(n);}
}
