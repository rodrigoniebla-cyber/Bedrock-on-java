package dev.editionswitch.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.editionswitch.EditionSwitch;
import dev.editionswitch.bedrock.BedrockBridge;
import dev.editionswitch.ui.ContentMods;
import dev.editionswitch.ui.TitleButtons;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    private TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void editionSwitch$prepare(CallbackInfo ci) {
        ContentMods.check();
        if (EditionSwitch.bedrockLoaded()) {
            try {
                BedrockBridge.check();
                BedrockBridge.selectProtocol(EditionSwitch.isBedrock());
            } catch (LinkageError changed) {
                if (EditionSwitch.tryingUpdates()) {
                    // Closes the game, which puts the previous version back.
                    throw changed;
                }
                EditionSwitch.LOGGER.error("This version of Edition Switch Bedrock doesn't work with Edition Switch", changed);
            }
        }
        EditionSwitch.started();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void editionSwitch$addSwitch(CallbackInfo ci) {
        TitleButtons.addSwitch(this, width / 2 - 100, height / 4 + 24, this::addRenderableWidget);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void editionSwitch$showUpdates(CallbackInfo ci) {
        TitleButtons.showReadyUpdates();
    }

    @WrapOperation(method = "createNormalMenuOptions", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;"))
    private Button.Builder<?> editionSwitch$bedrockButtons(Component label, Button.OnPress action, Operation<Button.Builder<?>> original) {
        if (EditionSwitch.isBedrock() && label.getContents() instanceof TranslatableContents text) {
            switch (text.getKey()) {
                case "menu.multiplayer" -> {
                    return original.call(Component.translatable("edition_switch.menu.multiplayer"),
                        (Button.OnPress) b -> TitleButtons.openMultiplayer(this));
                }
                case "menu.online" -> {
                    return original.call(Component.translatable("edition_switch.menu.realms"),
                        (Button.OnPress) b -> TitleButtons.openRealms(this));
                }
                default -> {
                }
            }
        }
        return original.call(label, action);
    }
}
