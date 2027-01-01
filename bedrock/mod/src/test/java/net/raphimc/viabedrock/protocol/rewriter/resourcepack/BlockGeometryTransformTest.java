package net.raphimc.viabedrock.protocol.rewriter.resourcepack;

import com.viaversion.nbt.tag.ByteTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.FloatTag;
import com.viaversion.nbt.tag.ListTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class BlockGeometryTransformTest {

    @Test
    void quarterTurnMovesTheNorthSideToTheWest() {
        final var turn = BlockGeometry.Transform.rotation(0, 90, 0, 8, 8, 8);
        final double[] matrix = turn.matrix();
        final double[] north = {8, 8, 0};
        final double x = matrix[0] * north[0] + matrix[1] * north[1] + matrix[2] * north[2] + turn.offset()[0];
        final double z = matrix[6] * north[0] + matrix[7] * north[1] + matrix[8] * north[2] + turn.offset()[2];
        assertEquals(0, x, 1.0E-6);
        assertEquals(8, z, 1.0E-6);
    }

    @Test
    void fullCubesHaveNoOwnShape() {
        assertNull(CustomBlockResourceRewriter.shape(new CompoundTag()));
    }

    @Test
    void fencesKeepTheirTallCollision() {
        final CompoundTag box = new CompoundTag();
        final float[] values = {0, 0, 6, 10, 24, 10};
        final String[] names = {"minX", "minY", "minZ", "maxX", "maxY", "maxZ"};
        for (int i = 0; i < names.length; i++) {
            box.put(names[i], new FloatTag(values[i]));
        }
        final ListTag<CompoundTag> boxes = new ListTag<>(CompoundTag.class);
        boxes.add(box);
        final CompoundTag collision = new CompoundTag();
        collision.put("enabled", new ByteTag((byte) 1));
        collision.put("boxes", boxes);
        final CompoundTag components = new CompoundTag();
        components.put("minecraft:collision_box", collision);
        assertEquals(List.of(List.of(0D, 0D, 0.375D, 0.625D, 1.5D, 0.625D)), CustomBlockResourceRewriter.shape(components).collision());
        collision.put("enabled", new ByteTag((byte) 0));
        assertEquals(List.of(), CustomBlockResourceRewriter.shape(components).collision());
    }

    @Test
    void spawnEggsUseBothColors() {
        final var egg = SpawnEggResourceRewriter.draw(0x112233, 0x445566);
        assertEquals(0, egg.getRGB(0, 0));
        assertEquals(0xFF112233, egg.getRGB(6, 1));
        assertEquals(0xFF445566, egg.getRGB(8, 2));
    }
}
