package net.skyxnetwork.skyxpets.data;

import java.util.UUID;

public record SyncEvent(long eventId, UUID playerId, String reason) {
}
