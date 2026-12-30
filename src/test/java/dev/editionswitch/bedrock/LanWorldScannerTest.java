package dev.editionswitch.bedrock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.List;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetDiscovery;
import org.cloudburstmc.netty.channel.nethernet.signaling.PongData;
import org.junit.jupiter.api.Test;

class LanWorldScannerTest {
    @Test
    void findsAWorldAndWhereToJoinIt() throws Exception {
        int port;
        try (DatagramSocket free = new DatagramSocket(0)) {
            port = free.getLocalPort();
        }
        InetSocketAddress address = new InetSocketAddress("127.0.0.1", port);
        NetherNetDiscovery host = new NetherNetDiscovery(42);
        host.setPongData(new PongData.Builder().setServerName("Alex").setLevelName("Skyblock")
            .setPlayerCount(2).setMaxPlayerCount(8).setVersion("1.26.70").build());
        host.bind(address);
        try (LanWorldScanner scanner = new LanWorldScanner(List.of(address))) {
            scanner.search();
            for (int i = 0; i < 100 && (scanner.worlds().isEmpty() || scanner.worlds().getFirst().version().isEmpty()); i++) {
                Thread.sleep(50);
            }
            assertEquals(List.of(new LanWorldScanner.LanWorld(42, address, "Skyblock", "Alex", 2, 8, "1.26.70")), scanner.worlds());
        } finally {
            host.close();
        }
    }
}
