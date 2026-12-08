package net.skyxnetwork.skyxpets.bedrock;

import java.util.function.Consumer;
import org.bukkit.entity.Player;

/** One button in a platform-neutral Bedrock form. */
public record UiButton(String text, String iconPath, Consumer<Player> action) {
}
