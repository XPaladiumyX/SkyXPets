package net.skyxnetwork.skyxpets.config;

public record NetworkSettings(String serverId, long lockWaitMs, int lockLeaseSeconds, int lockHeartbeatSeconds, int syncPollSeconds, int syncEventRetentionDays) {
}
