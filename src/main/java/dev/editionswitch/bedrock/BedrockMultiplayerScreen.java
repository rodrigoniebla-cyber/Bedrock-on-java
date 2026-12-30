package dev.editionswitch.bedrock;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The ways to play with others on Bedrock. */
public final class BedrockMultiplayerScreen extends Screen {
    private final Screen parent;

    public BedrockMultiplayerScreen(Screen parent) {
        super(Component.translatable("edition_switch.multiplayer.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        boolean signedIn = BedrockBridge.signedIn();
        LinearLayout layout = LinearLayout.vertical().spacing(4);
        layout.defaultCellSetting().alignHorizontallyCenter();
        layout.addChild(new StringWidget(title, font), settings -> settings.paddingBottom(signedIn ? 8 : 0));
        if (!signedIn) {
            layout.addChild(new StringWidget(Component.translatable("edition_switch.multiplayer.hint").withColor(0xFFFF55), font),
                settings -> settings.paddingBottom(8));
        }
        layout.addChild(button("edition_switch.multiplayer.servers", () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this))));
        Button friends = layout.addChild(button("edition_switch.multiplayer.friends", () -> BedrockBridge.openFriends(this)));
        friends.active = signedIn;
        if (!signedIn) {
            friends.setTooltip(Tooltip.create(Component.translatable("edition_switch.sign_in_first")));
        }
        layout.addChild(button("edition_switch.multiplayer.lan", () -> minecraft.gui.setScreen(new LanWorldsScreen(this))));

        String name = BedrockBridge.accountName();
        Component account = !signedIn ? Component.translatable("edition_switch.sign_in")
            : name == null ? Component.translatable("edition_switch.change_account")
            : Component.translatable("edition_switch.signed_in_as", name);
        layout.addChild(Button.builder(account, b -> BedrockBridge.signIn()).width(200).build(), settings -> settings.paddingTop(12));
        layout.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).width(200).build());
        layout.arrangeElements();
        FrameLayout.centerInRectangle(layout, getRectangle());
        layout.visitWidgets(this::addRenderableWidget);
    }

    private static Button button(String key, Runnable action) {
        return Button.builder(Component.translatable(key), b -> action.run()).width(200).build();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
