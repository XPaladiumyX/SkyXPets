package net.skyxnetwork.skyxpets.config;

import java.util.List;

public record NamingSettings(int minLength, int maxLength, int timeoutSeconds, String cancelKeyword, List<String> blockedWords, String nameTagFormat) {
}
