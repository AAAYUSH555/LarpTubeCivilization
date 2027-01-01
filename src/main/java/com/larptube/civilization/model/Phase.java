package com.larptube.civilization.model;

public record Phase(
        String id,
        String display,
        String instruction,
        int durationSeconds,
        boolean pvp,
        Boolean oneLifeOverride,
        Boolean friendlyFireOverride,
        Boolean lockEntryOverride,
        Boolean startGrace,
        double hungerMultiplier,
        boolean waitAtEnd,
        String borderMode
) {
}
