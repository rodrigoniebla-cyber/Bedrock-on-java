package meter;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.multiplayer.ClientPacketListener.class)
abstract class PosMixin { @Unique private net.minecraft.world.phys.Vec3 b;
 @Inject(method = "handleMovePlayer", at = @At("HEAD")) private void h(CallbackInfo ci) { var p = Minecraft.getInstance().player; if (p != null && Minecraft.getInstance().isSameThread()) b = p.position(); }
 @Inject(method = "handleMovePlayer", at = @At("TAIL")) private void m(CallbackInfo ci) { var p = Minecraft.getInstance().player; if (p != null && b != null) System.out.println("METER pull " + System.currentTimeMillis() + " " + String.format("%.3f", b.distanceTo(p.position())) + " at " + p.position()); } }
