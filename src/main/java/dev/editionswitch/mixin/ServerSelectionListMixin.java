package dev.editionswitch.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.editionswitch.EditionSwitch;
import java.util.List;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hides Java worlds on the local network from the Bedrock server list. Bedrock ones have their own screen. */
@Mixin(ServerSelectionList.class)
abstract class ServerSelectionListMixin {
    @WrapWithCondition(method = "refreshEntries", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean editionSwitch$hideLanHeader(List<?> entries, Object entry) {
        return !EditionSwitch.isBedrock();
    }

    @WrapWithCondition(method = "refreshEntries", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
    private boolean editionSwitch$hideLanWorlds(List<?> entries, java.util.Collection<?> worlds) {
        return !EditionSwitch.isBedrock();
    }
}
