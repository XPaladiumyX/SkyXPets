package net.skyxnetwork.skyxpets.config;

import net.skyxnetwork.skyxpets.level.XpCurve;

public record LevelSettings(int maxLevel, String formula, XpCurve curve, LevelRewards rewards, ProgressBarSettings progressBar) {
}
