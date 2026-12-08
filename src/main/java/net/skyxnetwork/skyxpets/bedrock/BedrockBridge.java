package net.skyxnetwork.skyxpets.bedrock;

import java.util.UUID;

/** Isolates every Floodgate/Cumulus type so the plugin also loads without Floodgate. */
interface BedrockBridge {

    boolean isBedrock(UUID uuid);

    boolean send(UUID uuid, UiForm form);

    boolean sendInput(UUID uuid, UiInputForm form);

    void close(UUID uuid);

    boolean selfTest();
}
