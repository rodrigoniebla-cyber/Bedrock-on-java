package dev.editionswitch.ui;

import dev.editionswitch.EditionSwitch;
import dev.editionswitch.core.Edition;
import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.Planner;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Shows which mods change with the edition, then closes the game so they can. */
public final class SwitchScreen extends ConfirmScreen {
    private static final int MAX_NAMES = 8;
    private final Screen parent;

    public SwitchScreen(Screen parent, Edition edition) {
        super(yes -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (yes) {
                EditionSwitch.setEdition(edition);
                minecraft.stop();
            } else {
                minecraft.gui.setScreen(parent);
            }
        }, Component.translatable("edition_switch.switch.title." + edition.name().toLowerCase(java.util.Locale.ROOT)),
            message(EditionSwitch.plan(edition)), Component.translatable("edition_switch.switch.confirm"), CommonComponents.GUI_CANCEL);
        this.parent = parent;
    }

    private static Component message(Planner.Plan plan) {
        MutableComponent text = Component.translatable("edition_switch.switch.restart");
        if (!plan.turnOn().isEmpty()) {
            text.append("\n\n").append(Component.translatable("edition_switch.switch.on", names(plan.turnOn())));
        }
        if (!plan.turnOff().isEmpty()) {
            text.append("\n\n").append(Component.translatable("edition_switch.switch.off", names(plan.turnOff())));
        }
        return text;
    }

    private static Component names(List<ModJar> mods) {
        String names = mods.stream().limit(MAX_NAMES).map(ModJar::name).collect(Collectors.joining(", "));
        return mods.size() <= MAX_NAMES ? Component.literal(names)
            : Component.translatable("edition_switch.switch.more", names, mods.size() - MAX_NAMES);
    }

    @Override
    protected void addButtons(LinearLayout buttons) {
        yesButton = buttons.addChild(Button.builder(yesButtonComponent, b -> callback.accept(true)).width(110).build());
        buttons.addChild(Button.builder(Component.translatable("edition_switch.switch.choose"),
            b -> minecraft.gui.setScreen(new ModRulesScreen(parent))).width(90).build());
        noButton = buttons.addChild(Button.builder(noButtonComponent, b -> callback.accept(false)).width(80).build());
    }
}
