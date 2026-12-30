package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets = "net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity", remap = false)
abstract class CorrectMixin {
 @Inject(method = "replayMovementCorrection", at = @At("RETURN"), remap = false) private void m(long tick, net.raphimc.viabedrock.protocol.model.Position3f p, net.raphimc.viabedrock.protocol.model.Position3f v, boolean g, CallbackInfoReturnable<?> c) {
  System.out.println("METER corr tick " + tick + " now " + ((net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity)(Object)this).age() + " server " + p + " vel " + v + " ground " + g + " predicted " + meterlib.Hist.get(tick) + " -> " + c.getReturnValue()); }
 @Inject(method = "recordMovementPrediction(Lnet/raphimc/viabedrock/protocol/model/Position3f;Lnet/raphimc/viabedrock/protocol/model/Position3f;)V", at = @At("HEAD"), remap = false) private void r(net.raphimc.viabedrock.protocol.model.Position3f mv, net.raphimc.viabedrock.protocol.model.Position3f gl, CallbackInfo c) { meterlib.Hist.put(((net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity)(Object)this).age(), ((net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity)(Object)this).position() + " moved " + mv); } }
