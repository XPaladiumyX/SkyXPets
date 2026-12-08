package net.skyxnetwork.skyxpets.bedrock;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Small Floodgate/Cumulus bridge used by the Bedrock pet menu.
 *
 * <p>The Floodgate-specific class is loaded reflectively so SkyXPets still
 * starts on servers without Floodgate.</p>
 */
public final class BedrockForms {

    private final SkyXPetsPlugin plugin;
    private final BedrockBridge bridge;

    public BedrockForms(SkyXPetsPlugin plugin) {
        this.plugin = plugin;
        this.bridge = this.createBridge();
    }

    private BedrockBridge createBridge() {
        if (Bukkit.getPluginManager().getPlugin("floodgate") == null) {
            return null;
        }

        try {
            Class<?> type = Class.forName("net.skyxnetwork.skyxpets.bedrock.FloodgateBridge");
            Constructor<?> constructor = type.getDeclaredConstructor(Plugin.class);
            constructor.setAccessible(true);
            BedrockBridge candidate = (BedrockBridge) constructor.newInstance(this.plugin);
            if (!candidate.selfTest()) {
                this.plugin.getLogger().warning("Floodgate form self-test failed; Bedrock forms are disabled.");
                return null;
            }
            this.plugin.getLogger().info("Floodgate Bedrock pet forms enabled.");
            return candidate;
        } catch (Throwable throwable) {
            this.plugin.getLogger().warning("Could not hook into Floodgate; Bedrock forms are disabled: " + throwable);
            return null;
        }
    }

    public boolean available() {
        return this.bridge != null;
    }

    public boolean isBedrock(Player player) {
        return this.bridge != null && player != null && this.bridge.isBedrock(player.getUniqueId());
    }

    public boolean openDynamic(Player player, String title, String content, List<UiButton> buttons) {
        if (this.bridge == null || player == null || !player.isOnline() || !this.isBedrock(player)) {
            return false;
        }

        List<UiButton> safeButtons = new ArrayList<>(buttons == null ? 0 : buttons.size());
        if (buttons != null) {
            for (UiButton button : buttons) {
                if (button != null) {
                    safeButtons.add(button);
                }
            }
        }
        if (safeButtons.isEmpty()) {
            safeButtons.add(new UiButton("§cClose", null, this::close));
        }

        return this.bridge.send(player.getUniqueId(), new UiForm(title, content, safeButtons));
    }

    public boolean openInput(
        Player player,
        String title,
        String content,
        String label,
        String placeholder,
        String defaultValue,
        BiConsumer<Player, String> submitAction
    ) {
        if (this.bridge == null || player == null || !player.isOnline() || !this.isBedrock(player) || submitAction == null) {
            return false;
        }

        return this.bridge.sendInput(
            player.getUniqueId(),
            new UiInputForm(title, content, label, placeholder == null ? "" : placeholder, defaultValue == null ? "" : defaultValue, submitAction)
        );
    }

    public void close(Player player) {
        if (this.bridge != null && player != null) {
            this.bridge.close(player.getUniqueId());
        }
    }
}
