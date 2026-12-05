package io.github.vorelas12.gofishing;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.TargetUtil;
import io.github.vorelas12.gridinventory.GridInventoryPlugin;
import org.joml.Vector3i;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public final class FishingPlugin extends JavaPlugin {
    static final String ROD_ID = "Tool_Vorelas12_FishingRod";
    private static final String FISH_ID = "Vorelas12_CaughtFish";
    private static final Set<String> WATER_IDS = Set.of("Water", "Water_Source", "Water_Finite");
    private static final double CAST_RANGE = 12;
    private static final double RETRIEVE_RANGE = 14;
    private static final int BITE_WINDOW_SECONDS = 3;

    private final ConcurrentHashMap<UUID, Cast> casts = new ConcurrentHashMap<>();

    public FishingPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        getCodecRegistry(Interaction.CODEC).register("Vorelas12_Fish", RodInteraction.class, RodInteraction.CODEC);
        getEventRegistry().register(PlayerDisconnectEvent.class, event -> casts.remove(event.getPlayerRef().getUuid()));
    }

    @Override
    protected void shutdown() {
        casts.clear();
    }

    void useRod(InteractionContext context) {
        var entity = context.getEntity();
        var commands = context.getCommandBuffer();
        var player = commands.getComponent(entity, PlayerRef.getComponentType());
        if (player == null) {
            return;
        }

        World world = commands.getExternalData().getWorld();
        UUID uuid = player.getUuid();
        Cast active = casts.get(uuid);
        if (active != null && active.entity.equals(entity)) {
            reelIn(player, active);
            return;
        }

        var look = TargetUtil.getLook(entity, commands);
        var eye = look.getPosition();
        var direction = look.getDirection();
        var target = TargetUtil.getTargetBlock(world, (blockId, fluidId) -> {
            var block = BlockType.getAssetMap().getAsset(blockId);
            return fluidId != Fluid.EMPTY_ID || (block != null && block.getMaterial() == BlockMaterial.Solid);
        }, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z, CAST_RANGE);
        if (target == null || !hasWater(world, target)) {
            tell(player, "aimAtWater");
            return;
        }

        Cast cast = new Cast(entity, target);
        casts.put(uuid, cast);
        tell(player, "cast");
        long delay = ThreadLocalRandom.current().nextLong(2500, 5501);
        world.scheduleAfter(() -> bite(player, world, cast), delay, TimeUnit.MILLISECONDS);
    }

    private void bite(PlayerRef player, World world, Cast cast) {
        UUID uuid = player.getUuid();
        if (casts.get(uuid) != cast) {
            return;
        }
        if (!canRetrieve(player, cast)) {
            casts.remove(uuid, cast);
            return;
        }

        cast.biting = true;
        tell(player, "bite");
        world.scheduleAfter(() -> {
            if (casts.remove(uuid, cast) && cast.entity.equals(player.getReference())) {
                tell(player, "escaped");
            }
        }, BITE_WINDOW_SECONDS, TimeUnit.SECONDS);
    }

    private void reelIn(PlayerRef player, Cast cast) {
        UUID uuid = player.getUuid();
        if (!canRetrieve(player, cast)) {
            casts.remove(uuid, cast);
            tell(player, "lostLine");
            return;
        }
        if (!cast.biting) {
            casts.remove(uuid, cast);
            tell(player, "tooEarly");
            return;
        }

        var inventory = PluginManager.get().getPlugin(GridInventoryPlugin.class);
        var fish = Item.getAssetMap().getAsset(FISH_ID);
        if (inventory == null || !inventory.isEnabled() || fish == null) {
            tell(player, "storageError");
            return;
        }
        if (!casts.remove(uuid, cast)) {
            return;
        }
        try {
            inventory.grantItem(cast.entity, cast.entity.getStore(), player, FISH_ID);
        } catch (IOException error) {
            getLogger().atWarning().withCause(error).log("Could not save catch for %s", uuid);
            tell(player, "storageError");
            return;
        }

        player.sendMessage(Message.translation("server.gofishing.caught").param("fish", fish.getTranslationMessage()));
    }

    private static boolean canRetrieve(PlayerRef player, Cast cast) {
        if (!cast.entity.isValid() || !cast.entity.equals(player.getReference())) {
            return false;
        }
        var store = cast.entity.getStore();
        var transform = store.getComponent(cast.entity, TransformComponent.getComponentType());
        return transform != null
                && transform.getPosition().distanceSquared(cast.target.x + 0.5, cast.target.y + 0.5,
                        cast.target.z + 0.5) <= RETRIEVE_RANGE * RETRIEVE_RANGE
                && hasWater(store.getExternalData().getWorld(), cast.target);
    }

    private static boolean hasWater(World world, Vector3i block) {
        var section = world.getChunkStore().getChunkSectionReferenceAtBlock(block.x, block.y, block.z);
        if (section == null || !section.isValid()) {
            return false;
        }
        var fluids = section.getStore().getComponent(section, FluidSection.getComponentType());
        if (fluids == null) {
            return false;
        }
        var fluid = Fluid.getAssetMap().getAsset(fluids.getFluidId(block.x, block.y, block.z));
        return fluid != null && WATER_IDS.contains(fluid.getId());
    }

    private static void tell(PlayerRef player, String key) {
        player.sendMessage(Message.translation("server.gofishing." + key));
    }

    private static final class Cast {
        private final Ref<EntityStore> entity;
        private final Vector3i target;
        private boolean biting;

        private Cast(Ref<EntityStore> entity, Vector3i target) {
            this.entity = entity;
            this.target = target;
        }
    }
}
