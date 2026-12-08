package net.skyxnetwork.skyxpets.data;

import java.time.Instant;
import java.util.UUID;

public record SessionLock(UUID token, String serverId, Instant expiresAt) {
}
