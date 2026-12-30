package dev.editionswitch.bedrock;

import dev.editionswitch.EditionSwitch;
import dev.editionswitch.bedrock.LanWorldScanner.LanWorld;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Lists the Bedrock worlds that are open on the same network. */
public final class LanWorldsScreen extends Screen {
    private static final int SEARCH_EVERY_TICKS = 40;

    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final Screen parent;
    private LanWorldScanner scanner;
    private boolean failed;
    private int ticks;
    private WorldList list;
    private Button joinButton;

    public LanWorldsScreen(Screen parent) {
        super(Component.translatable("edition_switch.lan.title"));
        this.parent = parent;
    }

    @Override
    public void added() {
        super.added();
        try {
            scanner = new LanWorldScanner();
            failed = false;
        } catch (Exception e) {
            EditionSwitch.LOGGER.error("Couldn't search the local network", e);
            failed = true;
        }
        ticks = 0;
    }

    @Override
    public void removed() {
        if (scanner != null) {
            scanner.close();
            scanner = null;
        }
        super.removed();
    }

    @Override
    protected void init() {
        layout.addTitleHeader(title, font);
        list = layout.addToContents(new WorldList());
        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        joinButton = footer.addChild(Button.builder(Component.translatable("edition_switch.lan.join"), b -> join()).width(150).build());
        footer.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).width(150).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
        refresh();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        list.updateSize(width, layout);
    }

    @Override
    public void tick() {
        super.tick();
        if (scanner != null && ticks++ % SEARCH_EVERY_TICKS == 0) {
            try {
                scanner.search();
            } catch (RuntimeException e) {
                EditionSwitch.LOGGER.warn("Couldn't search the local network", e);
            }
        }
        refresh();
    }

    private void refresh() {
        list.show(scanner == null ? List.of() : scanner.worlds());
        joinButton.active = list.getSelected() != null;
    }

    private void join() {
        Row row = list.getSelected();
        if (row != null) {
            BedrockBridge.joinLan(row.world.address());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (list.children().isEmpty()) {
            Component status = Component.translatable(failed ? "edition_switch.lan.failed" : "edition_switch.lan.searching");
            int y = height / 2 - font.lineHeight;
            graphics.centeredText(font, status, width / 2, y, 0xFFFFFFFF);
            if (!failed) {
                graphics.centeredText(font, Component.translatable("edition_switch.lan.hint"), width / 2, y + font.lineHeight + 4, 0xFFA0A0A0);
            }
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class WorldList extends ObjectSelectionList<Row> {
        private List<LanWorld> shown = List.of();

        private WorldList() {
            super(LanWorldsScreen.this.minecraft, LanWorldsScreen.this.width, layout.getContentHeight(), layout.getHeaderHeight(), 28);
        }

        private void show(List<LanWorld> worlds) {
            if (worlds.equals(shown)) {
                return;
            }
            shown = worlds;
            Row selected = getSelected();
            replaceEntries(worlds.stream().map(Row::new).toList());
            setSelected(selected == null ? null
                : children().stream().filter(row -> row.world.id() == selected.world.id()).findFirst().orElse(null));
        }

        @Override
        public int getRowWidth() {
            return Math.min(305, width - 20);
        }
    }

    private final class Row extends ObjectSelectionList.Entry<Row> {
        private final LanWorld world;

        private Row(LanWorld world) {
            this.world = world;
        }

        @Override
        public Component getNarration() {
            return Component.translatable("edition_switch.lan.narration", world.worldName(), world.hostName());
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            Component players = Component.translatable("edition_switch.lan.players", world.players(), world.maxPlayers());
            int playersWidth = font.width(players);
            int versionWidth = font.width(world.version());
            int x = getContentX() + 2;
            int right = getContentRight() - 2;
            int y = getContentY() + 2;
            graphics.text(font, font.plainSubstrByWidth(world.worldName(), right - x - playersWidth - 8), x, y, 0xFFFFFFFF);
            graphics.text(font, players, right - playersWidth, y, 0xFFFFFFFF);
            y += font.lineHeight + 3;
            graphics.text(font, font.plainSubstrByWidth(world.hostName(), right - x - versionWidth - 8), x, y, 0xFFA0A0A0);
            graphics.text(font, world.version(), right - versionWidth, y, 0xFFA0A0A0);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            list.setSelected(this);
            if (doubleClick) {
                join();
            }
            return super.mouseClicked(event, doubleClick);
        }
    }
}
