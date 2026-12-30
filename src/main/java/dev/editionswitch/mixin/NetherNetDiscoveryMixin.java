package dev.editionswitch.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.editionswitch.bedrock.LanPackets;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.FixedRecvByteBufAllocator;
import java.net.InetSocketAddress;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetDiscovery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the Bedrock addon understand answers from current Bedrock versions on the local network. */
@Mixin(value = NetherNetDiscovery.class, remap = false)
abstract class NetherNetDiscoveryMixin {
    @Shadow
    private Channel channel;

    @ModifyExpressionValue(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lio/netty/channel/socket/DatagramPacket;)V",
        at = @At(value = "INVOKE",
            target = "Lorg/cloudburstmc/netty/channel/nethernet/NetherNetConstants;decryptDiscoveryPacket(Lio/netty/buffer/ByteBuf;)Lio/netty/buffer/ByteBuf;"))
    private ByteBuf editionSwitch$unwrap(ByteBuf packet) {
        return packet == null ? null : LanPackets.unwrap(packet);
    }

    @Inject(method = "bind(Ljava/net/InetSocketAddress;)V", at = @At("RETURN"))
    private void editionSwitch$readLargeAnswers(InetSocketAddress address, CallbackInfo ci) {
        if (channel != null) {
            channel.config().setRecvByteBufAllocator(new FixedRecvByteBufAllocator(LanPackets.MAX_PACKET_SIZE));
        }
    }
}
