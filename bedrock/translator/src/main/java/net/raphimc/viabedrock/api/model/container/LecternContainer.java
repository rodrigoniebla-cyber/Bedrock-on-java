/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.api.model.container;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.mcstructs.text.components.TranslationComponent;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.api.util.TextUtil;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayerActionType;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

/** Bedrock's client shows the book on its own. The server never opens or closes a screen for it. */
public final class LecternContainer extends Container {

    private static final byte ID = 120; // Bedrock servers count up to 100
    private static final int PREVIOUS_PAGE = 1;
    private static final int NEXT_PAGE = 2;
    private static final int TAKE_BOOK = 3;
    private static final int FIRST_JUMP = 100;

    /** Bedrock shows two pages next to each other and counts them as one. */
    private static final int PAGES_PER_SPREAD = 2;

    private int page;

    private LecternContainer(final UserConnection user, final BlockPosition position) {
        super(user, ID, ContainerType.LECTERN, new TranslationComponent("container.lectern"), position, 1, "lectern");
    }

    public static boolean hasBook(final BedrockBlockEntity lectern) {
        return lectern != null && lectern.tag().get("hasBook") instanceof NumberTag hasBook && hasBook.asByte() != 0
            && lectern.tag().get("book") instanceof CompoundTag;
    }

    public static void open(final UserConnection user, final BlockPosition position) {
        final InventoryTracker tracker = user.get(InventoryTracker.class);
        if (tracker.isAnyScreenOpen() || !hasBook(user.get(ChunkTracker.class).getBlockEntity(position))) {
            return;
        }
        final LecternContainer lectern = new LecternContainer(user, position);
        tracker.setCurrentContainer(lectern);
        final PacketWrapper openScreen = PacketWrapper.create(ClientboundPackets26_4.OPEN_SCREEN, user);
        openScreen.write(Types.VAR_INT, (int) lectern.javaContainerId()); // container id
        openScreen.write(Types.VAR_INT, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.LECTERN)); // type
        openScreen.write(Types.TAG, TextUtil.textComponentToNbt(lectern.title())); // title
        openScreen.send(BedrockProtocol.class);
        lectern.update();
    }

    /** Shows the book and the page the block has now. */
    public void update() {
        final BedrockBlockEntity lectern = this.user.get(ChunkTracker.class).getBlockEntity(this.position());
        if (!hasBook(lectern)) {
            PacketFactory.sendJavaContainerClose(this.user, this.javaContainerId());
            this.user.get(InventoryTracker.class).setCurrentContainerClosed(false);
            return;
        }
        this.setItem(0, this.user.get(ItemRewriter.class).bedrockItemFromTag(lectern.tag().getCompoundTag("book")));
        final int spread = lectern.tag().get("page") instanceof NumberTag page ? page.asInt() : 0;
        if (this.page / PAGES_PER_SPREAD != spread) {
            this.page = spread * PAGES_PER_SPREAD;
        }
        PacketFactory.sendJavaContainerSetContent(this.user, this);
        PacketFactory.sendJavaContainerSetData(this.user, this, 0, this.page);
    }

    private int pages() {
        final CompoundTag tag = this.getItem(0).tag();
        return tag != null && tag.get("pages") instanceof ListTag<?> pages ? pages.size() : 0;
    }

    public void press(final int button) {
        if (button == TAKE_BOOK) {
            // On Bedrock the book comes out by hitting the lectern.
            final ClientPlayerEntity player = this.user.get(EntityTracker.class).getClientPlayer();
            player.addAuthInputBlockAction(new ClientPlayerEntity.AuthInputBlockAction(PlayerActionType.StartDestroyBlock, this.position(), 1));
            player.addAuthInputBlockAction(new ClientPlayerEntity.AuthInputBlockAction(PlayerActionType.AbortDestroyBlock, this.position(), 0));
            return;
        }
        final int page = button == PREVIOUS_PAGE ? this.page - 1 : button == NEXT_PAGE ? this.page + 1 : button - FIRST_JUMP;
        if (page < 0 || page >= this.pages()) {
            return;
        }
        final int previous = this.page;
        this.page = page;
        PacketFactory.sendJavaContainerSetData(this.user, this, 0, page);
        if (page / PAGES_PER_SPREAD == previous / PAGES_PER_SPREAD) {
            return;
        }
        final PacketWrapper update = PacketWrapper.create(ServerboundBedrockPackets.LECTERN_UPDATE, this.user);
        update.write(Types.BYTE, (byte) (page / PAGES_PER_SPREAD)); // page
        update.write(Types.BYTE, (byte) this.pages()); // total pages
        update.write(BedrockTypes.BLOCK_POSITION, this.position()); // position
        update.sendToServer(BedrockProtocol.class);
    }

    @Override
    public boolean handleClick(final int revision, final short slot, final byte button, final net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput action) {
        return false;
    }

    @Override
    public FullContainerName getFullContainerName(final int slot) {
        return new FullContainerName(ContainerEnumName.LevelEntityContainer, null);
    }

}
