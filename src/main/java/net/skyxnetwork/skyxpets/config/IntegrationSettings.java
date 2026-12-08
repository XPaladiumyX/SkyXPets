package net.skyxnetwork.skyxpets.config;

import java.util.List;

public record IntegrationSettings(boolean bedrockEnabled, boolean forceSolidNames, List<String> vanishMetadataKeys) {
}
