package io.github.vorelas12.gofishing;

import io.github.vorelas12.gridinventory.RodPart;
import io.github.vorelas12.gridinventory.FishingWorkshop;
import java.util.Set;
import java.util.function.IntPredicate;

record RodSetup(boolean reinforced, int maxDepth, FloatType floatType) {
    static final String IRON = "Ingredient_Bar_Iron";
    static final String PIKE = "Vorelas12_Fish_Pike";
    static final String EEL = "Vorelas12_Fish_Eel";
    private static final String RIVER_FISH = "Vorelas12_CaughtFish";
    private static final String PERCH = "Vorelas12_Fish_Perch";
    private static final String CARP = "Vorelas12_Fish_Carp";

    enum FloatType { NONE, SURFACE, DEEP, SALVAGE }

    static RodSetup from(Set<RodPart> parts) {
        FloatType floatType = FloatType.NONE;
        if (parts.contains(RodPart.SALVAGE_BOBBER)) {
            floatType = FloatType.SALVAGE;
        } else if (parts.contains(RodPart.BOBBER)) {
            floatType = FloatType.DEEP;
        } else if (parts.contains(RodPart.STARTER_BOBBER)) {
            floatType = FloatType.SURFACE;
        }
        return new RodSetup(parts.contains(RodPart.BODY), parts.contains(RodPart.LINE) ? 5 : 1, floatType);
    }

    int waterDepth(IntPredicate containsWater) {
        int depth = 1;
        while (depth < maxDepth && containsWater.test(depth)) {
            depth++;
        }
        return depth;
    }

    String lootAtRoll(int depth, int roll) {
        return switch (floatType) {
            case NONE -> roll < 55 ? FishingWorkshop.PEBBLE : FishingWorkshop.SHELL;
            case SURFACE -> roll < 45 ? RIVER_FISH : roll < 75 ? PERCH : CARP;
            case DEEP -> deepLoot(depth, roll);
            case SALVAGE -> roll < 50 ? IRON : roll < 80 ? PERCH : RIVER_FISH;
        };
    }

    private static String deepLoot(int depth, int roll) {
        int rareChance = (depth - 1) * 11;
        if (roll < rareChance) {
            return roll < (rareChance * 2 + 2) / 3 ? PIKE : EEL;
        }
        return roll < 55 ? PERCH : CARP;
    }

    static boolean isFish(String itemId) {
        return switch (itemId) {
            case RIVER_FISH, PERCH, CARP, PIKE, EEL -> true;
            default -> false;
        };
    }

    boolean requiresReelChallenge(String itemId) {
        return floatType == FloatType.SALVAGE && isFish(itemId);
    }

    boolean rodFails(String itemId, int roll) {
        if (!isFish(itemId)) {
            return false;
        }
        boolean heavy = CARP.equals(itemId) || PIKE.equals(itemId) || EEL.equals(itemId);
        int chance = reinforced ? (heavy ? 12 : 5) : (heavy ? 32 : 18);
        return roll < chance;
    }
}
