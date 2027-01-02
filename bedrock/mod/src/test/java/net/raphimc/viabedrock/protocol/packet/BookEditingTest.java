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

import net.raphimc.viabedrock.protocol.packet.BookEditing.Edit;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookEditingTest {

    @Test
    void sendsOnlyChangedPages() {
        assertEquals(List.of(new Edit(0, 1, "new"), new Edit(1, 2, "added")),
            BookEditing.edits(List.of("same", "old"), List.of("same", "new", "added")));
        assertEquals(List.of(new Edit(2, 2, ""), new Edit(2, 1, "")),
            BookEditing.edits(List.of("a", "b", "c"), List.of("a")));
    }

    @Test
    void keepsTheRestOfALongPage() {
        assertEquals(List.of("x".repeat(256), "x".repeat(44), "", "next"),
            BookEditing.bedrockPages(List.of("x".repeat(300), "", "next")));
        assertEquals(50, BookEditing.bedrockPages(Collections.nCopies(100, "page")).size());
    }

}
