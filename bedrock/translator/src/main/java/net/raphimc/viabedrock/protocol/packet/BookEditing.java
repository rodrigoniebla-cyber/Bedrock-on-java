/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.protocol.packet;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.AuthData;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.ArrayList;
import java.util.List;

/** Java sends a whole book at once, while Bedrock edits it one page at a time. */
final class BookEditing {

    static final int MAX_PAGES = 50;
    static final int MAX_PAGE_LENGTH = 256;
    static final int MAX_TITLE_LENGTH = 16;
    private static final int REPLACE_PAGE = 0;
    private static final int ADD_PAGE = 1;
    private static final int DELETE_PAGE = 2;
    private static final int FINALIZE = 4;

    record Edit(int action, int page, String text) {
    }

    private BookEditing() {
    }

    static void handle(final PacketWrapper wrapper) {
        wrapper.cancel();
        final UserConnection user = wrapper.user();
        final int slot = wrapper.read(Types.VAR_INT);
        final int count = wrapper.read(Types.VAR_INT);
        final List<String> pages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pages.add(wrapper.read(Types.STRING));
        }
        final String title = wrapper.read(Types.BOOLEAN) ? wrapper.read(Types.STRING) : null;

        // Bedrock only opens books from the main hand.
        if (slot < 0 || slot > 8) {
            return;
        }
        final BedrockItem book = user.get(InventoryTracker.class).getInventoryContainer().getItem(slot);
        if (book.isEmpty() || !"minecraft:writable_book".equals(user.get(ItemRewriter.class).getItems().inverse().get(book.identifier()))) {
            return;
        }
        for (Edit edit : edits(pages(book.tag()), bedrockPages(pages))) {
            final PacketWrapper packet = create(user, slot, edit.action());
            packet.write(BedrockTypes.VAR_INT, edit.page());
            if (edit.action() != DELETE_PAGE) {
                packet.write(BedrockTypes.STRING, edit.text());
                packet.write(BedrockTypes.STRING, ""); // photo name
            }
            packet.sendToServer(BedrockProtocol.class);
        }
        if (title != null) {
            final AuthData auth = user.get(AuthData.class);
            final PacketWrapper packet = create(user, slot, FINALIZE);
            packet.write(BedrockTypes.STRING, truncate(title, MAX_TITLE_LENGTH));
            packet.write(BedrockTypes.STRING, auth.getDisplayName() != null ? auth.getDisplayName() : user.getProtocolInfo().getUsername());
            packet.write(BedrockTypes.STRING, auth.getXuid() != null ? auth.getXuid() : "");
            packet.sendToServer(BedrockProtocol.class);
        }
    }

    private static PacketWrapper create(final UserConnection user, final int slot, final int action) {
        final PacketWrapper packet = PacketWrapper.create(ServerboundBedrockPackets.BOOK_EDIT, user);
        packet.write(BedrockTypes.VAR_INT, slot);
        packet.write(BedrockTypes.UNSIGNED_VAR_INT, action);
        return packet;
    }

    static List<String> pages(final CompoundTag tag) {
        final List<String> pages = new ArrayList<>();
        if (tag != null && tag.get("pages") instanceof ListTag<?> list) {
            for (Object page : list) {
                pages.add(page instanceof CompoundTag pageTag ? pageTag.getString("text", "") : "");
            }
        }
        return pages;
    }

    /** Java fits more on a page, so the rest of a long page moves onto one of its own. */
    static List<String> bedrockPages(final List<String> pages) {
        final List<String> result = new ArrayList<>();
        for (String page : pages) {
            String rest = page;
            do {
                final String part = truncate(rest, MAX_PAGE_LENGTH);
                result.add(part);
                rest = rest.substring(part.length());
            } while (!rest.isEmpty());
        }
        return result.size() > MAX_PAGES ? result.subList(0, MAX_PAGES) : result;
    }

    static List<Edit> edits(final List<String> before, final List<String> after) {
        final List<Edit> edits = new ArrayList<>();
        for (int i = 0; i < after.size(); i++) {
            if (i >= before.size()) {
                edits.add(new Edit(ADD_PAGE, i, after.get(i)));
            } else if (!before.get(i).equals(after.get(i))) {
                edits.add(new Edit(REPLACE_PAGE, i, after.get(i)));
            }
        }
        for (int i = before.size() - 1; i >= after.size(); i--) {
            edits.add(new Edit(DELETE_PAGE, i, ""));
        }
        return edits;
    }

    private static String truncate(final String text, final int length) {
        if (text.length() <= length) {
            return text;
        }
        return text.substring(0, Character.isHighSurrogate(text.charAt(length - 1)) ? length - 1 : length);
    }

}
