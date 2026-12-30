package dev.editionswitch.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Explains what has to be installed before Bedrock mode can work. */
public final class MissingModsScreen extends AlertScreen {
    public MissingModsScreen(Screen parent) {
        super(() -> Minecraft.getInstance().gui.setScreen(parent), Component.translatable("edition_switch.missing.title"),
            Component.translatable("edition_switch.missing.message"), CommonComponents.GUI_BACK, true);
    }
}
