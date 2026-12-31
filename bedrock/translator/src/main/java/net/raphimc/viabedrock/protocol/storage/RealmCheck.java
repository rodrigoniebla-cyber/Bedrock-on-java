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
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.AbilitiesIndex;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;

/**
 * Test builds only: writes to the log why breaking and using blocks does or doesn't work.
 * Never logs names, addresses, account data or positions.
 */
public final class RealmCheck implements StorableObject {

    private static final int MAX_LINES = 400;
    private static final long WATCH_NANOS = 6_000_000_000L;

    private final UserConnection user;
    private int lines;
    private BlockPosition watched;
    private long watchedSince;
    private int corrections;
    private long correctionsSince = System.nanoTime();

    public RealmCheck(final UserConnection user) {
        this.user = user;
    }

    public static void log(final UserConnection user, final String text) {
        final RealmCheck check = user.get(RealmCheck.class);
        if (check != null) {
            check.write(text);
        }
    }

    private void write(final String text) {
        if (this.lines++ < MAX_LINES) {
            ViaBedrock.getPlatform().getLogger().info("[RealmCheck] " + text);
        }
    }

    /** Logs an action on a block with everything that could stop it, and watches for the server's answer. */
    public static void action(final UserConnection user, final String action, final BlockPosition position) {
        final RealmCheck check = user.get(RealmCheck.class);
        if (check == null) {
            return;
        }
        check.watched = position;
        check.watchedSince = System.nanoTime();
        check.write(action + " " + check.block(user.get(ChunkTracker.class).getBlockState(position)) + " | " + check.state());
    }

    public static void blockUpdate(final UserConnection user, final BlockPosition position, final int state) {
        final RealmCheck check = user.get(RealmCheck.class);
        if (check != null && position.equals(check.watched) && System.nanoTime() - check.watchedSince < WATCH_NANOS) {
            check.write("server set that block to " + check.block(state) + " after " + (System.nanoTime() - check.watchedSince) / 1_000_000 + " ms");
        }
    }

    public static void correction(final UserConnection user) {
        final RealmCheck check = user.get(RealmCheck.class);
        if (check == null) {
            return;
        }
        check.corrections++;
        final long now = System.nanoTime();
        if (now - check.correctionsSince > 10_000_000_000L) {
            check.write("moved back by the server " + check.corrections + " times in " + (now - check.correctionsSince) / 1_000_000_000L + " s");
            check.corrections = 0;
            check.correctionsSince = now;
        }
    }

    public static void state(final UserConnection user, final String cause) {
        final RealmCheck check = user.get(RealmCheck.class);
        if (check != null) {
            check.write(cause + " | " + check.state());
        }
    }

    private String block(final int state) {
        final var blockState = this.user.get(BlockStateRewriter.class).blockState(state);
        return blockState == null ? "unknown block" : blockState.namespacedIdentifier();
    }

    private String state() {
        final ClientPlayerEntity player = this.user.get(EntityTracker.class).getClientPlayer();
        final GameSessionStorage session = this.user.get(GameSessionStorage.class);
        final StringBuilder text = new StringBuilder("mode=" + player.javaGameMode() + " (player " + player.gameType() + ", world " + session.getLevelGameType() + ")")
            .append(" readOnlyWorld=").append(session.isImmutableWorld()).append(" dead=").append(player.isDead())
            .append(' ').append(player.realmCheckState())
            .append(" screenOpen=").append(this.user.get(InventoryTracker.class).isAnyScreenOpen())
            .append(" role=").append(player.abilities().playerPermission()).append('/').append(player.abilities().commandPermission());
        for (AbilitiesIndex ability : new AbilitiesIndex[]{AbilitiesIndex.Mine, AbilitiesIndex.Build, AbilitiesIndex.DoorsAndSwitches, AbilitiesIndex.OpenContainers}) {
            text.append(' ').append(ability).append('=').append(player.abilities().getBooleanValue(ability));
        }
        player.abilities().abilityLayers().forEach((layer, values) ->
            text.append(" [").append(layer).append(" sets ").append(values.abilitiesSet().size()).append(", on: ").append(values.abilityValues()).append(']'));
        return text.toString();
    }

}
