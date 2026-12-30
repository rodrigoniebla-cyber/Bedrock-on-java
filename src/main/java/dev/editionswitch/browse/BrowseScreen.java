package dev.editionswitch.browse;

import dev.editionswitch.Catalog;
import dev.editionswitch.Catalog.Kind;
import dev.editionswitch.EditionSwitch;
import dev.editionswitch.core.Modrinth.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Finds mods and texture packs, by name or by what they are similar to. */
public final class BrowseScreen extends Screen {
    private static final int TYPING_PAUSE_TICKS = 10;

    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 66, 33);
    private final Screen parent;
    private Kind kind = Kind.MOD;
    /** What the results are similar to, or null for a search or suggestions. */
    private Project similarTo;
    private List<Project> results = List.of();
    private Component status = Component.empty();
    private Component notice;
    private int request;
    private int searchIn;
    private String text = "";
    private boolean loaded;
    private ResultList list;
    private EditBox search;

    private interface Lookup {
        Found run() throws Exception;
    }

    private record Found(Component heading, List<Project> projects) {
    }

    public BrowseScreen(Screen parent) {
        super(Component.translatable("edition_switch.browse.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        LinearLayout header = layout.addToHeader(LinearLayout.vertical().spacing(5));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(title, font));
        LinearLayout row = header.addChild(LinearLayout.horizontal().spacing(6));
        row.addChild(CycleButton.<Kind>builder(value -> Component.translatable("edition_switch.browse." + value.name().toLowerCase(Locale.ROOT)), kind)
            .withValues(Kind.values()).displayOnlyValue()
            .create(0, 0, 100, 20, Component.translatable("edition_switch.browse.kind"), (b, value) -> {
                kind = value;
                similarTo = null;
                refresh();
            }));
        search = row.addChild(new EditBox(font, 0, 0, 200, 20, Component.translatable("edition_switch.browse.search")));
        search.setHint(Component.translatable("edition_switch.browse.search"));
        search.setMaxLength(100);
        search.setValue(text);
        search.setResponder(value -> {
            if (!value.equals(text)) {
                text = value;
                similarTo = null;
                searchIn = TYPING_PAUSE_TICKS;
            }
        });
        list = layout.addToContents(new ResultList());
        list.show(results);
        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(Component.translatable("edition_switch.browse.packs"), b -> openPacks()).width(150).build());
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).width(150).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
        if (!loaded) {
            loaded = true;
            refresh();
        }
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        list.updateSize(width, layout);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    @Override
    public void tick() {
        super.tick();
        if (searchIn > 0 && --searchIn == 0) {
            refresh();
        }
    }

    private void refresh() {
        searchIn = 0;
        Kind wanted = kind;
        Path packs = minecraft.getResourcePackDirectory();
        if (similarTo != null) {
            Project project = similarTo;
            look(() -> new Found(Component.translatable("edition_switch.browse.similar_to", project.title()), Catalog.similar(wanted, project)));
        } else if (text.isBlank()) {
            look(() -> {
                Catalog.Suggestions suggestions = Catalog.suggestions(wanted, packs);
                return new Found(Component.translatable(suggestions.similar() ? "edition_switch.browse.suggestions"
                    : "edition_switch.browse.popular"), suggestions.projects());
            });
        } else {
            String query = text.strip();
            look(() -> new Found(Component.translatable("edition_switch.browse.results", query), Catalog.search(wanted, query)));
        }
    }

    private void look(Lookup lookup) {
        int current = ++request;
        notice = null;
        status = Component.translatable("edition_switch.browse.loading");
        results = List.of();
        list.show(results);
        Thread.ofVirtual().name("Edition Switch search").start(() -> {
            Found found = null;
            try {
                found = lookup.run();
            } catch (Exception e) {
                EditionSwitch.LOGGER.warn("Couldn't search Modrinth", e);
            }
            Found result = found;
            minecraft.execute(() -> {
                if (current == request) {
                    results = result == null ? List.of() : result.projects();
                    status = result == null ? Component.translatable("edition_switch.browse.failed")
                        : result.projects().isEmpty() ? Component.translatable("edition_switch.browse.nothing") : result.heading();
                    list.show(results);
                }
            });
        });
    }

    private void install(Row row) {
        Kind installing = kind;
        Path packs = minecraft.getResourcePackDirectory();
        row.install.active = false;
        row.install.setMessage(Component.translatable("edition_switch.browse.installing"));
        Thread.ofVirtual().name("Edition Switch install").start(() -> {
            Component message;
            boolean installed = false;
            try {
                Catalog.Outcome outcome = Catalog.install(installing, row.project, packs);
                installed = Catalog.isInstalled(row.project);
                message = Component.translatable("edition_switch.browse." + outcome.name().toLowerCase(Locale.ROOT), row.project.title());
            } catch (Exception e) {
                EditionSwitch.LOGGER.warn("Couldn't install {}", row.project.title(), e);
                message = Component.translatable("edition_switch.browse.install_failed", row.project.title());
            }
            Component shown = message;
            boolean done = installed;
            minecraft.execute(() -> {
                notice = shown;
                row.showInstalled(done);
            });
        });
    }

    private void openPacks() {
        Minecraft game = minecraft;
        game.gui.setScreen(new PackSelectionScreen(game.getResourcePackRepository(), repository -> {
            game.options.updateResourcePacks(repository);
            game.gui.setScreen(this);
        }, game.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        Component line = notice != null ? notice : status;
        graphics.centeredText(font, font.plainSubstrByWidth(line.getString(), width - 20), width / 2, layout.getHeaderHeight() - 13,
            notice != null ? 0xFFFFFF55 : 0xFFA0A0A0);
    }

    @Override
    public void onClose() {
        request++;
        minecraft.gui.setScreen(parent);
    }

    private static String shortNumber(long number) {
        return number >= 1_000_000 ? String.format(Locale.ROOT, "%.1fM", number / 1_000_000.0)
            : number >= 1_000 ? String.format(Locale.ROOT, "%.0fk", number / 1_000.0) : Long.toString(number);
    }

    private final class ResultList extends ContainerObjectSelectionList<Row> {
        private ResultList() {
            super(BrowseScreen.this.minecraft, BrowseScreen.this.width, layout.getContentHeight(), layout.getHeaderHeight(), 30);
        }

        private void show(List<Project> projects) {
            replaceEntries(projects.stream().map(Row::new).toList());
            setScrollAmount(0);
        }

        @Override
        public int getRowWidth() {
            return Math.min(420, width - 20);
        }
    }

    private final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final Project project;
        private final Button similar;
        private final Button install;

        private Row(Project project) {
            this.project = project;
            Tooltip details = Tooltip.create(Component.literal(project.title() + "\n\n" + project.description()));
            similar = Button.builder(Component.translatable("edition_switch.browse.similar"), b -> {
                similarTo = project;
                refresh();
            }).size(56, 20).tooltip(details)
                .createNarration(name -> Component.translatable("edition_switch.browse.similar_to", project.title())).build();
            install = Button.builder(Component.empty(), b -> install(this)).size(64, 20).tooltip(details)
                .createNarration(name -> Component.literal(name.get().getString() + ", " + project.title() + ", " + project.description())).build();
            showInstalled(Catalog.isInstalled(project));
        }

        private void showInstalled(boolean installed) {
            install.active = !installed;
            install.setMessage(Component.translatable(installed ? "edition_switch.browse.installed" : "edition_switch.browse.install"));
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int y = getContentY();
            install.setPosition(getContentRight() - install.getWidth(), y + 2);
            similar.setPosition(install.getX() - similar.getWidth() - 4, y + 2);
            int room = similar.getX() - getContentX() - 8;
            String downloads = Component.translatable("edition_switch.browse.downloads", shortNumber(project.downloads())).getString();
            int titleRoom = room - font.width(downloads) - 8;
            String name = font.plainSubstrByWidth(project.title(), titleRoom);
            graphics.text(font, name, getContentX(), y + 2, 0xFFFFFFFF);
            graphics.text(font, downloads, getContentX() + font.width(name) + 8, y + 2, 0xFF808080);
            graphics.text(font, font.plainSubstrByWidth(project.description(), room), getContentX(), y + 14, 0xFFA0A0A0);
            similar.extractRenderState(graphics);
            install.extractRenderState(graphics);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(similar, install);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(similar, install);
        }
    }
}
