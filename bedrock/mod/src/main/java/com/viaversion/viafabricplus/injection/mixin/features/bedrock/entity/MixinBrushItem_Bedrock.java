/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.injection.mixin.features.bedrock.entity;

import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrushItem.class)
public abstract class MixinBrushItem_Bedrock {

    // Java's server keeps brushing until the brush is let go, while Bedrock expects every stroke to be sent.
    @Inject(method = "onUseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/BrushableBlock;getBrushSound()Lnet/minecraft/sounds/SoundEvent;"))
    private void viaFabricPlus$sendStroke(final Level level, final LivingEntity entity, final ItemStack brush, final int remaining, final CallbackInfo ci) {
        final Minecraft client = Minecraft.getInstance();
        if (!level.isClientSide() || entity != client.player || client.gameMode == null || client.getConnection() == null
            || !(client.hitResult instanceof BlockHitResult hit)
            || !ProtocolTranslator.isBedrock(((IConnection) client.getConnection().getConnection()).viaFabricPlus$getTargetVersion())) {
            return;
        }
        // The click that started the brushing was already the first stroke.
        if (client.player.getTicksUsingItem() >= 10) {
            client.gameMode.useItemOn(client.player, entity.getUsedItemHand(), hit);
        }
    }

}
