package io.github.vorelas12.gofishing;

import io.github.vorelas12.gridinventory.RodPart;
import java.util.Set;

record RodSetup(int castRange, int retrieveRange, int biteWindowSeconds, boolean bait, boolean luck) {
    static RodSetup from(Set<RodPart> parts) {
        int rangeBonus = parts.contains(RodPart.BODY) ? 6 : 0;
        return new RodSetup(12 + rangeBonus, 14 + rangeBonus + (parts.contains(RodPart.LINE) ? 5 : 0),
                parts.contains(RodPart.BOBBER) ? 5 : 3, parts.contains(RodPart.BAIT), parts.contains(RodPart.RUNE));
    }

    long biteDelay(long milliseconds) {
        return bait ? milliseconds * 3 / 4 : milliseconds;
    }

    String fishAtRoll(int roll) {
        if (roll < (luck ? 24 : 32)) {
            return "Vorelas12_CaughtFish";
        }
        if (roll < (luck ? 44 : 58)) {
            return "Vorelas12_Fish_Perch";
        }
        if (roll < (luck ? 60 : 76)) {
            return "Vorelas12_Fish_Carp";
        }
        return roll < (luck ? 84 : 90) ? "Vorelas12_Fish_Pike" : "Vorelas12_Fish_Eel";
    }
}
