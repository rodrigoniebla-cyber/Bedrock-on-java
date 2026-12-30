package dev.editionswitch.bedrock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LanPacketsTest {
    /** The start of an answer captured from the official Bedrock server 1.26.71.1. */
    private static final String WRAPPED = "03005369efdeda20162d010000000000000044b679edf179371892f130c5143279100500000000000000"
        + "5702" + "02005369efdeda20162d010000000000000044b679edf17937183d020000";

    @Test
    void findsTheOrdinaryMessageInsideAWrappedOne() {
        ByteBuf packet = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(WRAPPED), "CONNECTRESPONSE 1 v=0".getBytes(StandardCharsets.UTF_8));
        ByteBuf message = LanPackets.unwrap(packet);
        assertEquals(2, message.readUnsignedShortLE());
        assertEquals(0x2d1620dadeef6953L, message.readLongLE());
        message.skipBytes(8 + 8 + 4);
        assertEquals("CONNECTRESPONSE 1 v=0", message.toString(StandardCharsets.UTF_8));
    }

    @Test
    void leavesOtherPacketsAlone() {
        for (String hex : new String[] {"", "03", "0300", "02005369efdeda20162d", WRAPPED.substring(0, 80)}) {
            ByteBuf packet = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(hex));
            assertEquals(hex, ByteBufUtil.hexDump(LanPackets.unwrap(packet)));
        }
    }
}
