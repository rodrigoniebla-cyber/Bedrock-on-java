package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.player.LocalPlayer.class)
abstract class TickMixin { @Unique private int n; @Unique private long t;
 @Inject(method = "tick", at = @At("TAIL")) private void m(CallbackInfo ci) { long w = System.currentTimeMillis(); if (t != 0 && w - t > 150) System.out.println("METER stall " + (w - t)); t = w; if (n == 40 && Boolean.getBoolean("meter.delay")) { meterlib.Delay.start(); System.out.println("METER lag starts"); } if (n++ % 10 == 0) System.out.println("METER at " + System.currentTimeMillis() + " " + ((net.minecraft.client.player.LocalPlayer)(Object)this).position()); } }
