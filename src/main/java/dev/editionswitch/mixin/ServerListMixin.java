package dev.editionswitch.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.editionswitch.EditionSwitch;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps Bedrock servers in their own file, so the Java list is never touched. */
@Mixin(ServerList.class)
abstract class ServerListMixin {
    @ModifyExpressionValue(method = {"load", "save"}, at = @At(value = "CONSTANT", args = "stringValue=servers.dat"))
    private String editionSwitch$file(String name) {
        return EditionSwitch.isBedrock() ? "servers_bedrock.dat" : name;
    }

    @ModifyExpressionValue(method = "save", at = @At(value = "CONSTANT", args = "stringValue=servers.dat_old"))
    private String editionSwitch$backupFile(String name) {
        return EditionSwitch.isBedrock() ? "servers_bedrock.dat_old" : name;
    }
}
