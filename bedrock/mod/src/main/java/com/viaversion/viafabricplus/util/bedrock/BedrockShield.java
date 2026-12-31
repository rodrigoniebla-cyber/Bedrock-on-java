/*
 * This file is part of Edition Switch Bedrock, based on ViaFabricPlus
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemUseAnimation;

/** Bedrock raises shields by sneaking. A shield raised with the use key is sent as sneaking, so the player has to move like that too. */
public final class BedrockShield {

    private BedrockShield() {
    }

    public static boolean isRaised(final LocalPlayer player) {
        // Sneaking would make the server move the player down here
        return ProtocolTranslator.isBedrock() && player.isUsingItem() && player.getUseItem().getUseAnimation() == ItemUseAnimation.BLOCK
            && !player.isPassenger() && !player.getAbilities().flying && !player.isInWater() && !player.isInLava() && !player.onClimbable();
    }

}
