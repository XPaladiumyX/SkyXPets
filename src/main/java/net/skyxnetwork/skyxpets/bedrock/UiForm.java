package net.skyxnetwork.skyxpets.bedrock;

import java.util.List;

/** A platform-neutral simple form, converted to Cumulus by the Floodgate bridge. */
record UiForm(String title, String content, List<UiButton> buttons) {

    UiForm {
        buttons = List.copyOf(buttons);
    }
}
