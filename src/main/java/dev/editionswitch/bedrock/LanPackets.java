package dev.editionswitch.bedrock;

import io.netty.buffer.ByteBuf;

/**
 * Reads the wrapped messages that Bedrock 1.26.71 uses to answer someone joining over the local network.
 *
 * <p>A wrapped message (id 3) is sent repeatedly until the join completes. All fields are little endian:
 * id (2 bytes), sender (8), padding (8), recipient (8), session (8), sequence (8), then the length (2) and
 * content of an ordinary message (id 2). ViaFabricPlus Bedrock 1.3.0 doesn't know id 3 and drops it, so joins time out.
 */
public final class LanPackets {
    /** Answers can be larger than the 2048 bytes that are read by default. */
    public static final int MAX_PACKET_SIZE = 65535;
    private static final int MESSAGE = 2;
    private static final int WRAPPED_MESSAGE = 3;
    private static final int CONTENT_OFFSET = 2 + 8 + 8 + 8 + 8 + 8 + 2;

    private LanPackets() {
    }

    /** Skips the wrapper if there is one. Any other packet is left as it is. */
    public static ByteBuf unwrap(ByteBuf packet) {
        int start = packet.readerIndex();
        if (packet.readableBytes() >= CONTENT_OFFSET + 2
            && packet.getUnsignedShortLE(start) == WRAPPED_MESSAGE
            && packet.getUnsignedShortLE(start + CONTENT_OFFSET) == MESSAGE) {
            packet.skipBytes(CONTENT_OFFSET);
        }
        return packet;
    }
}
