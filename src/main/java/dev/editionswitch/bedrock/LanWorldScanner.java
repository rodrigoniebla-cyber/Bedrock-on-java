package dev.editionswitch.bedrock;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetDiscovery;
import org.cloudburstmc.netty.channel.nethernet.signaling.PongData;
import org.cloudburstmc.netty.channel.nethernet.signaling.ServerData;

/** Asks the local network for open Bedrock worlds, the same way the Bedrock game does. */
public final class LanWorldScanner implements AutoCloseable {
    public static final int DISCOVERY_PORT = 7551;
    private static final long FORGET_AFTER_NANOS = TimeUnit.SECONDS.toNanos(10);

    public record LanWorld(long id, InetSocketAddress address, String worldName, String hostName, int players, int maxPlayers, String version) {
    }

    private record Seen(LanWorld world, long at) {
    }

    private final Map<Long, Seen> worlds = new ConcurrentHashMap<>();
    private final Discovery discovery = new Discovery();
    private final Collection<InetSocketAddress> targets;

    public LanWorldScanner() throws SocketException {
        this(broadcastTargets());
    }

    LanWorldScanner(Collection<InetSocketAddress> targets) {
        this.targets = targets;
        discovery.bind(0);
    }

    /** Sends one round of requests. Answers arrive in the background. */
    public void search() {
        for (InetSocketAddress target : targets) {
            discovery.sendDiscoveryRequest(target, discovery::onAnswer);
        }
    }

    public List<LanWorld> worlds() {
        long now = System.nanoTime();
        worlds.values().removeIf(seen -> now - seen.at() > FORGET_AFTER_NANOS);
        return worlds.values().stream().map(Seen::world)
            .sorted(Comparator.comparing(LanWorld::worldName, String.CASE_INSENSITIVE_ORDER).thenComparing(LanWorld::id))
            .toList();
    }

    @Override
    public void close() {
        discovery.close();
    }

    private static Set<InetSocketAddress> broadcastTargets() throws SocketException {
        Set<InetSocketAddress> targets = new LinkedHashSet<>();
        targets.add(new InetSocketAddress("255.255.255.255", DISCOVERY_PORT));
        // Bedrock running on this same computer.
        targets.add(new InetSocketAddress(InetAddress.getLoopbackAddress(), DISCOVERY_PORT));
        for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (network.isUp() && !network.isLoopback()) {
                for (InterfaceAddress address : network.getInterfaceAddresses()) {
                    if (address.getBroadcast() != null) {
                        targets.add(new InetSocketAddress(address.getBroadcast(), DISCOVERY_PORT));
                    }
                }
            }
        }
        return targets;
    }

    /** The library reports who answered but not from where, so the sender is noted before it handles each packet. */
    private final class Discovery extends NetherNetDiscovery {
        private InetSocketAddress sender;

        private Discovery() {
            super(ThreadLocalRandom.current().nextLong());
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) throws Exception {
            sender = packet.sender();
            super.channelRead0(ctx, packet);
        }

        private void onAnswer(long id, ByteBuf payload) {
            try {
                PongData data = ServerData.decode(payload);
                if (data != null) {
                    // Hosts answer once per data version, and only newer ones include the game version.
                    Seen known = worlds.get(id);
                    String version = data.dataVersion() >= 7 ? data.version() : known != null ? known.world().version() : "";
                    worlds.put(id, new Seen(new LanWorld(id, sender, data.levelName(), data.serverName(),
                        data.playerCount(), data.maxPlayerCount(), version), System.nanoTime()));
                }
            } finally {
                payload.release();
            }
        }
    }
}
