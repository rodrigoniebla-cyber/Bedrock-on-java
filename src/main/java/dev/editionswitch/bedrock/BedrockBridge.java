package dev.editionswitch.bedrock;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.bedrock.ViaFabricPlusBedrock;
import com.viaversion.viafabricplus.bedrock.protocoltranslator.network.BedrockConnectionUtil;
import com.viaversion.viafabricplus.bedrock.protocoltranslator.network.NetherNetLanAddress;
import com.viaversion.viafabricplus.bedrock.screen.impl.friends.BedrockFriendsScreen;
import com.viaversion.viafabricplus.bedrock.screen.impl.realms.BedrockRealmsScreen;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.net.InetSocketAddress;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;

/** Every call into the Bedrock mods. Only use this class when {@code EditionSwitch.bedrockLoaded()} is true. */
public final class BedrockBridge {
    private BedrockBridge() {
    }

    /** Points connections at the chosen edition. In Java mode, any other Java version the player picked is kept. */
    public static void selectProtocol(boolean bedrock) {
        ProtocolVersion bedrockVersion = BedrockProtocolVersion.BEDROCK_LATEST;
        if (bedrock) {
            ViaFabricPlus.api().setTargetVersion(bedrockVersion);
        } else if (bedrockVersion.equals(ViaFabricPlus.api().targetVersion())) {
            ViaFabricPlus.api().setTargetVersion(ProtocolVersion.getProtocol(SharedConstants.getProtocolVersion()));
        }
    }

    public static boolean signedIn() {
        return ViaFabricPlusBedrock.impl().account().get() != null;
    }

    /** The signed-in player's name, or null if it isn't known. */
    public static String accountName() {
        return ViaFabricPlusBedrock.impl().account().displayName();
    }

    public static void signIn() {
        ViaFabricPlusBedrock.impl().account().login();
    }

    public static void openRealms(Screen parent) {
        new BedrockRealmsScreen().open(parent);
    }

    public static void openFriends(Screen parent) {
        new BedrockFriendsScreen().open(parent);
    }

    public static void joinLan(InetSocketAddress address) {
        BedrockConnectionUtil.connectNetherNet(new NetherNetLanAddress(address.getAddress().getHostAddress(), address.getPort()));
    }
}
