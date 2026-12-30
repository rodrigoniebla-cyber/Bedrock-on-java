package dev.editionswitch.ui;

import dev.editionswitch.EditionSwitch;
import dev.editionswitch.bedrock.BedrockBridge;
import dev.editionswitch.bedrock.BedrockMultiplayerScreen;
import dev.editionswitch.browse.BrowseScreen;
import dev.editionswitch.core.Edition;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The edition switch on the home screen, and where its buttons lead. */
public final class TitleButtons {
    private static final SystemToast.SystemToastId UPDATE_TOAST = new SystemToast.SystemToastId(10_000L);

    private TitleButtons() {
    }

    /** Lines up with the home screen's own 200 pixel wide column. */
    public static void addSwitch(Screen screen, int left, int y, Consumer<AbstractWidget> add) {
        add.accept(editionButton(screen, Edition.JAVA, left, y));
        add.accept(editionButton(screen, Edition.BEDROCK, left + 102, y));
        add.accept(Button.builder(Component.literal("..."), b -> Minecraft.getInstance().gui.setScreen(new ModRulesScreen(screen)))
            .bounds(left + 204, y, 20, 20)
            .tooltip(Tooltip.create(Component.translatable("edition_switch.mods.title")))
            .createNarration(text -> Component.translatable("edition_switch.mods.title"))
            .build());
        add.accept(Button.builder(Component.literal("+"), b -> Minecraft.getInstance().gui.setScreen(new BrowseScreen(screen)))
            .bounds(left + 228, y, 20, 20)
            .tooltip(Tooltip.create(Component.translatable("edition_switch.browse.title")))
            .createNarration(text -> Component.translatable("edition_switch.browse.title"))
            .build());
    }

    public static void showReadyUpdates() {
        List<String> ready = EditionSwitch.takeReadyUpdates();
        if (!ready.isEmpty()) {
            SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(), UPDATE_TOAST,
                Component.translatable("edition_switch.update.title"),
                Component.translatable("edition_switch.update.message", String.join(", ", ready)));
        }
    }

    private static Button editionButton(Screen screen, Edition edition, int x, int y) {
        boolean selected = EditionSwitch.edition() == edition;
        Component name = Component.translatable("edition_switch.edition." + edition.name().toLowerCase(java.util.Locale.ROOT));
        Component label = selected ? Component.literal("> ").append(name).append(" <").withStyle(ChatFormatting.YELLOW) : name;
        return Button.builder(label, b -> {
            if (!selected) {
                choose(screen, edition);
            }
        }).bounds(x, y, 98, 20).createNarration(text -> selected
            ? Component.translatable("edition_switch.edition.selected", name)
            : Component.translatable("edition_switch.edition.choose", name)).build();
    }

    private static void choose(Screen screen, Edition edition) {
        Minecraft minecraft = Minecraft.getInstance();
        EditionSwitch.rescan();
        if (edition == Edition.BEDROCK && !EditionSwitch.bedrockInstalled()) {
            minecraft.gui.setScreen(new MissingModsScreen(screen));
        } else if (EditionSwitch.plan(edition).isEmpty()) {
            EditionSwitch.setEdition(edition);
            minecraft.gui.setScreen(screen);
        } else {
            minecraft.gui.setScreen(new SwitchScreen(screen, edition));
        }
    }

    public static void openMultiplayer(Screen screen) {
        if (ready(screen)) {
            Minecraft.getInstance().gui.setScreen(new BedrockMultiplayerScreen(screen));
        }
    }

    public static void openRealms(Screen screen) {
        if (!ready(screen)) {
            return;
        }
        if (BedrockBridge.signedIn()) {
            BedrockBridge.openRealms(screen);
        } else {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gui.setScreen(new ConfirmScreen(yes -> {
                minecraft.gui.setScreen(screen);
                if (yes) {
                    BedrockBridge.signIn();
                }
            }, Component.translatable("edition_switch.sign_in"), Component.translatable("edition_switch.sign_in_first"),
                Component.translatable("edition_switch.sign_in"), CommonComponents.GUI_CANCEL));
        }
    }

    /** Bedrock mode can be on without its mods running, for example if the launcher killed the game mid-switch. */
    private static boolean ready(Screen screen) {
        if (EditionSwitch.bedrockLoaded()) {
            return true;
        }
        EditionSwitch.rescan();
        Minecraft.getInstance().gui.setScreen(EditionSwitch.bedrockInstalled()
            ? new SwitchScreen(screen, Edition.BEDROCK) : new MissingModsScreen(screen));
        return false;
    }
}
