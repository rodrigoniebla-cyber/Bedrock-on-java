package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*; import net.minecraft.network.protocol.game.*;
@Mixin(net.minecraft.client.multiplayer.ClientPacketListener.class)
abstract class EntMixin { @Unique private static void o(String s) { if (Boolean.getBoolean("meter.ent")) System.out.println("E|" + System.currentTimeMillis() % 1000000 + "|" + s); }
 @Inject(method = "handleAddEntity", at = @At("TAIL")) private void a(ClientboundAddEntityPacket p, CallbackInfo c) { o("add " + p.getId() + " " + p.getType()); }
 @Inject(method = "handleRemoveEntities", at = @At("TAIL")) private void r(ClientboundRemoveEntitiesPacket p, CallbackInfo c) { o("remove " + p.entityIds()); } }
