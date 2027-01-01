package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.player.LocalPlayer.class)
abstract class TickMixin { @Inject(method = "tick", at = @At("TAIL")) private void m(CallbackInfo ci) { try { meterlib.Check.tick(); } catch (Throwable t) { System.out.println("C|crash|" + t); t.printStackTrace(System.out); } } }
