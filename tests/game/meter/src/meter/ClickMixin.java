package meter;
import org.spongepowered.asm.mixin.*; import org.spongepowered.asm.mixin.injection.*; import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets = "net.raphimc.viabedrock.api.model.container.Container", remap = false)
abstract class ClickMixin {
 @Inject(method = "handleClick", at = @At("RETURN"), remap = false) private void m(int rev, short slot, byte button, net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput a, CallbackInfoReturnable<Boolean> c) { System.out.println("CLICK " + getClass().getSimpleName() + " slot " + slot + " button " + button + " " + a + " -> " + c.getReturnValue()); } }
