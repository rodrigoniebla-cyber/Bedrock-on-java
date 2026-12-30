package dev.editionswitch.bedrock;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.screen.impl.bedrock.BedrockWorldsScreen;
import com.viaversion.viafabricplus.screen.impl.realms.BedrockRealmsScreen;
import com.viaversion.viafabricplus.settings.impl.BedrockSettings;
import com.viaversion.viafabricplus.settings.type.ButtonSetting;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;

/** Every call into ViaFabricPlusPeaks. Only use this class when {@code EditionSwitch.bedrockLoaded()} is true. */
public final class BedrockBridge {
    private BedrockBridge() {
    }

    /**
     * Uses everything this class needs once, so that a version of ViaFabricPlusPeaks that changed too much is noticed
     * at the home screen, where the update can still be undone.
     */
    public static void check() {
        accountName();
        signInSetting();
        new BedrockRealmsScreen();
        new BedrockWorldsScreen();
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

    private static BedrockAuthManager account() {
        return SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
    }

    public static boolean signedIn() {
        return account() != null;
    }

    /** The signed-in player's name, or null if it isn't known. */
    public static String accountName() {
        BedrockAuthManager account = account();
        return account == null || !account.getMinecraftMultiplayerToken().hasValue() ? null
            : account.getMinecraftMultiplayerToken().getCached().getDisplayName();
    }

    public static void signIn() {
        signInSetting().getValue().run();
    }

    /** ViaFabricPlusPeaks only offers its sign-in as a button on its settings screen, where it comes first. */
    private static ButtonSetting signInSetting() {
        return BedrockSettings.INSTANCE.settings().stream().filter(ButtonSetting.class::isInstance).map(ButtonSetting.class::cast)
            .findFirst().orElseThrow();
    }

    public static void openRealms(Screen parent) {
        new BedrockRealmsScreen().open(parent);
    }

    /** Worlds of Xbox friends and on the same network. */
    public static void openWorlds(Screen parent) {
        new BedrockWorldsScreen().open(parent);
    }
}
