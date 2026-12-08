package net.skyxnetwork.skyxpets.data;

import java.util.Map;

public record SaveResult(long settingsVersion, Map<String, Long> petVersions) {
}
