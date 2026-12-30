package dev.editionswitch.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslationImpl;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tells ViaFabricPlus for 26.4.1 when it is running on 26.4, so that it translates to the right version. */
@Mixin(value = ProtocolTranslationImpl.class, remap = false)
abstract class NativeVersionMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD",
        target = "Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;v26_4_1:Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;"))
    private static ProtocolVersion editionSwitch$running(ProtocolVersion builtFor) {
        return SharedConstants.getProtocolVersion() == ProtocolVersion.v26_4.getOriginalVersion() ? ProtocolVersion.v26_4 : builtFor;
    }
}
