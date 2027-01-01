package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.client.multiplayer.ClientPacketListener.class)
abstract class PosMixin { @Inject(method = "handleSystemChat", at = @At("TAIL")) private void m(net.minecraft.network.protocol.game.ClientboundSystemChatPacket p, CallbackInfo ci) { String s = p.content().getString(); int i = s.indexOf("IT|"); if (i >= 0) meterlib.Check.message(s.substring(i)); } }
