package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.network.Connection.class)
abstract class DelayMixin {
 @Inject(method = "channelActive", at = @At("TAIL")) private void m(io.netty.channel.ChannelHandlerContext c, CallbackInfo i) { meterlib.Delay.channel = c.channel(); } }
