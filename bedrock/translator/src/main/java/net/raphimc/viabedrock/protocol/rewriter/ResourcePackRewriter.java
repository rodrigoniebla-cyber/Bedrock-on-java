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
package net.raphimc.viabedrock.protocol.rewriter;

import com.viaversion.viaversion.libs.gson.JsonObject;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.resourcepack.content.Content;
import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.CustomAttachableResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.CustomBlockResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.CustomEntityResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.CustomItemTextureResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.SpawnEggResourceRewriter;
import net.raphimc.viabedrock.protocol.rewriter.resourcepack.GlyphSheetResourceRewriter;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;

public final class ResourcePackRewriter {

    private static final List<Rewriter> REWRITERS = new ArrayList<>();

    static {
        REWRITERS.add(new GlyphSheetResourceRewriter());
        REWRITERS.add(new CustomItemTextureResourceRewriter());
        REWRITERS.add(new SpawnEggResourceRewriter());
        REWRITERS.add(new CustomBlockResourceRewriter());
        REWRITERS.add(new CustomAttachableResourceRewriter());
        REWRITERS.add(new CustomEntityResourceRewriter());
    }

    public static Content bedrockToJava(final ResourcePackStorage resourcePackStorage) throws InterruptedException {
        final ExecutorService executor = new ForkJoinPool(Runtime.getRuntime().availableProcessors(), pool -> {
            final ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
            thread.setName("ViaBedrock ResourcePack Rewriter");
            return thread;
        }, null, true);
        final List<CompletableFuture<Content>> tasks = new ArrayList<>();

        final Consumer<Supplier<Content>> submitter = task -> tasks.add(CompletableFuture.supplyAsync(task, executor));
        for (Rewriter rewriter : REWRITERS) {
            rewriter.submitTasks(resourcePackStorage, submitter);
        }
        executor.shutdown();
        if (!executor.awaitTermination(5, TimeUnit.MINUTES)) {
            executor.shutdownNow();
            ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Converting the resource packs took too long, some of their content will be missing");
        }

        final Content javaContent = new InMemoryContent();
        for (CompletableFuture<Content> task : tasks) {
            try {
                final Content content = task.getNow(null);
                if (content != null) {
                    javaContent.putAll(content);
                }
            } catch (final CompletionException | CancellationException e) {
                // One broken model or texture must not cost the player the whole pack.
                ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Left out part of a resource pack that could not be converted", e.getCause() != null ? e.getCause() : e);
            }
        }
        try {
            CustomBlockResourceRewriter.bakeTerrain(resourcePackStorage, javaContent);
        } catch (final RuntimeException e) {
            ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Could not bake resource pack blocks into the terrain", e);
        }
        javaContent.putJson("pack.mcmeta", createPackManifest());
        return javaContent;
    }

    public static JsonObject createPackManifest() {
        final JsonObject pack = new JsonObject();
        pack.addProperty("description", "ViaBedrock Resource Pack");
        pack.addProperty("min_format", ProtocolConstants.JAVA_PACK_VERSION);
        pack.addProperty("max_format", ProtocolConstants.JAVA_PACK_VERSION);
        final JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    private ResourcePackRewriter() {
    }

    public interface Rewriter {

        void submitTasks(final ResourcePackStorage resourcePackStorage, final Consumer<Supplier<Content>> submitter);

    }

}
