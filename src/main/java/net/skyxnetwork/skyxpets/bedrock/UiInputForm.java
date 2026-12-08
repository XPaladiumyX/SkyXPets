package net.skyxnetwork.skyxpets.bedrock;

import java.util.function.BiConsumer;
import org.bukkit.entity.Player;

/** A Cumulus CustomForm with one text input. */
record UiInputForm(
    String title,
    String content,
    String inputLabel,
    String placeholder,
    String defaultValue,
    BiConsumer<Player, String> submitAction
) {
}
