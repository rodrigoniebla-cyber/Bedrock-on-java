package dev.editionswitch.ui;

import dev.editionswitch.EditionSwitch;
import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.Planner;
import dev.editionswitch.core.Rule;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Lets the player choose which edition each mod is on for. */
public final class ModRulesScreen extends Screen {
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 44, 33);
    private final Screen parent;
    private RuleList list;

    public ModRulesScreen(Screen parent) {
        super(Component.translatable("edition_switch.mods.title"));
        this.parent = parent;
        EditionSwitch.rescan();
    }

    @Override
    protected void init() {
        LinearLayout header = layout.addToHeader(LinearLayout.vertical().spacing(4));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(title, font));
        header.addChild(new StringWidget(Component.translatable("edition_switch.mods.hint").withColor(0xA0A0A0), font));
        list = layout.addToContents(new RuleList());
        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(CycleButton.onOffBuilder(EditionSwitch.settings().autoUpdate)
            .create(0, 0, 150, 20, Component.translatable("edition_switch.update.auto"),
                (b, on) -> EditionSwitch.settings().autoUpdate = on));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).width(150).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        list.updateSize(width, layout);
    }

    @Override
    public void onClose() {
        EditionSwitch.save();
        minecraft.gui.setScreen(parent);
    }

    private final class RuleList extends ContainerObjectSelectionList<Row> {
        private RuleList() {
            super(ModRulesScreen.this.minecraft, ModRulesScreen.this.width, layout.getContentHeight(), layout.getHeaderHeight(), 24);
            Set<String> added = new HashSet<>();
            for (ModJar mod : EditionSwitch.mods()) {
                boolean ours = mod.enabled() || EditionSwitch.settings().turnedOff.contains(mod.id());
                if (ours && !mod.id().equals(Planner.OWN_ID) && added.add(mod.id())) {
                    addEntry(new Row(mod));
                }
            }
        }

        @Override
        public int getRowWidth() {
            return Math.min(320, width - 20);
        }
    }

    private final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final ModJar mod;
        private final CycleButton<Rule> button;

        private Row(ModJar mod) {
            this.mod = mod;
            var settings = EditionSwitch.settings();
            button = CycleButton.<Rule>builder(rule -> Component.translatable("edition_switch.rule." + rule.name().toLowerCase(Locale.ROOT)),
                    Planner.rule(mod, settings))
                .withValues(Rule.values())
                .displayOnlyValue()
                .create(0, 0, 100, 20, Component.literal(mod.name()), (b, rule) -> {
                    if (rule == Planner.defaultRule(mod, settings)) {
                        settings.rules.remove(mod.id());
                    } else {
                        settings.rules.put(mod.id(), rule);
                    }
                });
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            button.setPosition(getContentRight() - button.getWidth(), getContentY());
            graphics.text(font, font.plainSubstrByWidth(mod.name(), getContentWidth() - button.getWidth() - 8),
                getContentX(), getContentY() + 6, 0xFFFFFFFF);
            button.extractRenderState(graphics);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(button);
        }
    }
}
