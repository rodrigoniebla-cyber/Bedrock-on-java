/*
 * This file is part of ViaFabricPlusPeaks.
 * Copyright (C) 2026 Peaks2000 and contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.util.bedrock;

/** Tells the player's own clicks apart from other mods that mine through the game mode. Only used on the client thread. */
public final class BedrockMining {

    private static boolean mouse;

    private BedrockMining() {
    }

    public static boolean isMouse() {
        return mouse;
    }

    public static void setMouse(final boolean mouse) {
        BedrockMining.mouse = mouse;
    }

}
