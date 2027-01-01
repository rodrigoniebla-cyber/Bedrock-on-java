/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.connection.StorableObject;

/** Counts failed ticks, so that a single one doesn't end the session but a broken session doesn't fail forever. */
public final class TickErrorTracker implements StorableObject {

    static final int MAX_ERRORS = 200;
    static final long WINDOW = 10_000_000_000L;

    private long windowStart;
    private int errors;

    /** @return whether there were too many errors in a short time */
    public boolean failed(final long now) {
        if (this.errors == 0 || now - this.windowStart > WINDOW) {
            this.windowStart = now;
            this.errors = 0;
        }
        return ++this.errors >= MAX_ERRORS;
    }

    public boolean shouldLog() {
        return this.errors <= 3;
    }

}
