package net.skyxnetwork.skyxpets.config;

public record SoundSettings(boolean enabled, SoundSpec menuClick, SoundSpec levelUp, SoundSpec feed, SoundSpec error, SoundSpec open) {
}
