package net.skyxnetwork.skyxpets.bedrock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.response.CustomFormResponse;
import org.geysermc.cumulus.response.SimpleFormResponse;
import org.geysermc.cumulus.util.FormImage;
import org.geysermc.floodgate.api.FloodgateApi;

/** Floodgate implementation, loaded only when Floodgate is present. */
final class FloodgateBridge implements BedrockBridge {

    private final Plugin plugin;
    private final FloodgateApi api;

    FloodgateBridge(Plugin plugin) {
        this.plugin = plugin;
        this.api = FloodgateApi.getInstance();
        if (this.api == null) {
            throw new IllegalStateException("Floodgate API is not available");
        }
    }

    @Override
    public boolean isBedrock(UUID uuid) {
        return this.api.isFloodgatePlayer(uuid);
    }

    @Override
    public void close(UUID uuid) {
        this.api.closeForm(uuid);
    }

    @Override
    public boolean selfTest() {
        SimpleForm.builder().title("SkyXPets").content("Bedrock forms").button("OK").build();
        CustomForm.builder().title("SkyXPets").label("Bedrock forms").input("Name").build();
        return true;
    }

    @Override
    public boolean send(UUID uuid, UiForm form) {
        SimpleForm.Builder builder = SimpleForm.builder()
            .title(form.title())
            .content(form.content());
        List<Consumer<Player>> actions = new ArrayList<>(form.buttons().size());
        for (UiButton button : form.buttons()) {
            if (button.iconPath() == null || button.iconPath().isBlank()) {
                builder.button(button.text());
            } else {
                builder.button(button.text(), FormImage.Type.PATH, button.iconPath());
            }
            actions.add(button.action());
        }
        builder.validResultHandler((SimpleFormResponse response) -> {
            int index = response.clickedButtonId();
            if (index < 0 || index >= actions.size()) {
                return;
            }
            Consumer<Player> action = actions.get(index);
            if (action == null) {
                return;
            }
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    action.accept(player);
                }
            });
        });
        builder.closedOrInvalidResultHandler(() -> {
            // Closing a form needs no follow-up.
        });
        return this.api.sendForm(uuid, builder.build());
    }

    @Override
    public boolean sendInput(UUID uuid, UiInputForm form) {
        CustomForm.Builder builder = CustomForm.builder().title(form.title());
        if (form.content() != null && !form.content().isBlank()) {
            builder.label(form.content());
        }
        builder.input(form.inputLabel(), form.placeholder(), form.defaultValue());
        builder.validResultHandler((CustomFormResponse response) -> {
            String input;
            try {
                input = response.asInput(0);
            } catch (Throwable first) {
                try {
                    input = response.asInput(1);
                } catch (Throwable second) {
                    return;
                }
            }
            String value = input == null ? "" : input;
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    form.submitAction().accept(player, value);
                }
            });
        });
        builder.closedOrInvalidResultHandler(() -> {
            // Closing a form needs no follow-up.
        });
        return this.api.sendForm(uuid, builder.build());
    }
}
