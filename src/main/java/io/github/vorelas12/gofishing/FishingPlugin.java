package io.github.vorelas12.gofishing;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.RemovedPlayerFromWorldEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.TargetUtil;
import io.github.vorelas12.gridinventory.GridInventoryPlugin;
import org.joml.Vector3d;
import org.joml.Vector3i;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public final class FishingPlugin extends JavaPlugin {
    static final String ROD_ID = "Tool_Vorelas12_FishingRod";
    private static final String ROD_ANIMATIONS = "Vorelas12_FishingRod";
    private static final String BITE_SOUND = "SFX_Vorelas12_Fishing_Bite";
    private static final String SNAP_SOUND = "SFX_Vorelas12_Fishing_Snap";
    private static final String CATCH_SOUND = "SFX_Vorelas12_Fishing_Catch";
    private static final String HOOK_MODEL = "Vorelas12_FishingHook";
    private static final String BOBBER_MODEL = "Vorelas12_FishingBobber";
    private static final String LINE_MODEL = "Vorelas12_FishingLine";
    // The forward sweep releases the line on frame 28 at 60 frames per second.
    private static final long CAST_RELEASE_MILLIS = 467;
    private static final long FLIGHT_NANOS = TimeUnit.MILLISECONDS.toNanos(500);
    private static final long MOTION_UPDATE_MILLIS = 16;
    private static final int CAST_RANGE = 12;
    private static final int RETRIEVE_RANGE = 14;
    private static final Set<String> WATER_IDS = Set.of("Water", "Water_Source", "Water_Finite");

    private final ConcurrentHashMap<UUID, Cast> casts = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<Ref<EntityStore>, Object> rodAnimations = new ConcurrentHashMap<>();

    public FishingPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        getCodecRegistry(Interaction.CODEC).register("Vorelas12_Fish", RodInteraction.class, RodInteraction.CODEC);
        getCodecRegistry(Interaction.CODEC).register("Vorelas12_ReelHold", ReelHoldInteraction.class, ReelHoldInteraction.CODEC);
        getCodecRegistry(Interaction.CODEC).register(
                "Vorelas12_OpenFishingWorkshop", WorkshopInteraction.class, WorkshopInteraction.CODEC);
        getEventRegistry().register(PlayerDisconnectEvent.class, event -> {
            Cast cast = casts.remove(event.getPlayerRef().getUuid());
            if (cast != null) {
                cast.world.execute(() -> clearCast(cast));
            }
        });
        getEventRegistry().registerGlobal(RemovedPlayerFromWorldEvent.class, event -> {
            var player = event.getHolder().getComponent(Player.getComponentType());
            var ref = event.getHolder().getComponent(PlayerRef.getComponentType());
            if (player != null && ref != null) {
                CatchHud.clear(player, ref);
                ReelHud.clear(ref, player.getHudManager());
                Cast cast = casts.get(ref.getUuid());
                if (cast != null && cast.world == event.getWorld() && casts.remove(ref.getUuid(), cast)) {
                    cast.world.execute(() -> clearCast(cast));
                }
            }
        });
    }

    @Override
    protected void shutdown() {
        casts.forEach((uuid, cast) -> {
            if (casts.remove(uuid, cast)) {
                cast.world.execute(() -> clearCast(cast));
            }
        });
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
            reelIn(player, active, commands);
            return;
        }

        var inventory = PluginManager.get().getPlugin(GridInventoryPlugin.class);
        if (inventory == null || !inventory.isEnabled()) {
            return;
        }
        RodSetup rod;
        try {
            rod = RodSetup.from(inventory.getRodParts(entity, entity.getStore(), player));
        } catch (IOException error) {
            getLogger().atWarning().withCause(error).log("Could not read rod equipment for %s", uuid);
            return;
        }

        var look = TargetUtil.getLook(entity, commands);
        var eye = look.getPosition();
        var direction = look.getDirection();
        var target = TargetUtil.getTargetBlock(world, (blockId, fluidId) -> {
            var block = BlockType.getAssetMap().getAsset(blockId);
            return fluidId != Fluid.EMPTY_ID || (block != null && block.getMaterial() == BlockMaterial.Solid);
        }, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z, CAST_RANGE);
        Vector3d landing = target == null ? null : waterSurface(world, target, CAST_RANGE);
        if (landing == null || eye.distanceSquared(landing) > CAST_RANGE * CAST_RANGE) {
            return;
        }

        String modelId = switch (rod.floatType()) {
            case NONE -> HOOK_MODEL;
            case SURFACE -> "Vorelas12_StarterFloat";
            default -> BOBBER_MODEL;
        };
        var model = ModelAsset.getAssetMap().getAsset(modelId);
        if (model == null) {
            getLogger().atWarning().log("Missing model: %s", modelId);
            return;
        }

        int depth = hookDepth(world, target, rod);
        var cast = new Cast(world, entity, Model.createUnitScaleModel(model), target, landing, rod, depth);
        Cast previous = casts.put(uuid, cast);
        if (previous != null) {
            previous.world.execute(() -> clearCast(previous));
        }
        playRodAnimation(entity, "Cast", commands);
        scheduleUpdate(player, cast, CAST_RELEASE_MILLIS);
    }

    private void scheduleUpdate(PlayerRef player, Cast cast, long milliseconds) {
        cast.world.scheduleAfter(() -> updateCast(player, cast), milliseconds, TimeUnit.MILLISECONDS);
    }

    private void updateCast(PlayerRef player, Cast cast) {
        UUID uuid = player.getUuid();
        if (casts.get(uuid) != cast) {
            return;
        }
        if (!canRetrieve(player, cast) || (cast.bobber != null && !cast.bobber.isValid())) {
            if (casts.remove(uuid, cast)) {
                clearCast(cast);
            }
            return;
        }

        long now = System.nanoTime();
        var store = cast.entity.getStore();
        boolean holdingRod = isHoldingRod(cast.entity, store);
        if (cast.bobber == null) {
            if (!holdingRod) {
                casts.remove(uuid, cast);
                return;
            }
            releaseBobber(cast, now);
            scheduleUpdate(player, cast, MOTION_UPDATE_MILLIS);
            return;
        }
        if (cast.reelHud != null) {
            boolean pulling = now - cast.pullUntil < 0;
            var result = cast.reelHud.advance(now, pulling);
            if (result == ReelChallenge.Outcome.ACTIVE) {
                updateReelAnimation(cast, pulling && holdingRod, store);
                updateLine(cast, holdingRod, now);
                scheduleUpdate(player, cast, MOTION_UPDATE_MILLIS);
            } else if (casts.remove(uuid, cast)) {
                clearCast(cast);
                if (result == ReelChallenge.Outcome.CAUGHT) {
                    awardCatch(player, cast, store, cast.hookedItem);
                } else {
                    SoundUtil.playSoundEvent2dToPlayer(player, SNAP_SOUND, SoundCategory.SFX);
                }
            }
            return;
        }
        long elapsed = now - cast.releasedAt;
        var transform = cast.bobber.getStore().getComponent(cast.bobber, TransformComponent.getComponentType());
        if (elapsed < FLIGHT_NANOS) {
            double progress = (double) elapsed / FLIGHT_NANOS;
            double arc = 4 * cast.flightHeight * progress * (1 - progress);
            transform.setPosition(new Vector3d(cast.origin).lerp(cast.landing, progress)
                    .add(0, arc, 0));
            updateLine(cast, holdingRod, now);
            scheduleUpdate(player, cast, MOTION_UPDATE_MILLIS);
            return;
        }

        if (cast.biting && now - cast.expires >= 0) {
            if (casts.remove(uuid, cast)) {
                removeBobber(cast);
            }
            return;
        }
        if (!cast.biting && now - cast.biteAt >= 0) {
            cast.biting = true;
            cast.biteStartedAt = now;
            cast.expires = now + TimeUnit.SECONDS.toNanos(3);
            if (holdingRod) {
                playRodAnimation(cast.entity, "Bite", store);
            }
            SoundUtil.playSoundEvent2dToPlayer(player, BITE_SOUND, SoundCategory.SFX);
        }
        long afloat = elapsed - FLIGHT_NANOS;
        double height = 0.035 * Math.sin(afloat / 210_000_000.0);
        if (cast.biting) {
            // Ease into the first dip from the normal surface position.
            double dip = Math.sin((now - cast.biteStartedAt) / 170_000_000.0);
            height -= 0.16 * dip * dip;
        }
        transform.setPosition(new Vector3d(cast.landing).add(0, height, 0));
        updateLine(cast, holdingRod, now);
        scheduleUpdate(player, cast, 33);
    }

    private static void releaseBobber(Cast cast, long now) {
        var store = cast.entity.getStore();
        var eye = TargetUtil.getLook(cast.entity, store).getPosition();
        var aim = new Vector3d(cast.landing).sub(eye);
        double distance = Math.hypot(aim.x, aim.z);
        double forward = Math.min(1.75, distance * 0.65);
        double facingX = distance > 0 ? aim.x / distance : 0;
        double facingZ = distance > 0 ? aim.z / distance : 0;
        cast.origin.set(eye).add(facingX * forward - facingZ * 0.35, -0.22,
                facingZ * forward + facingX * 0.35);
        cast.flightHeight = Math.clamp(distance * 0.10, 0.45, 1.25);

        var holder = EntityStore.REGISTRY.newHolder();
        holder.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
        holder.addComponent(NetworkId.getComponentType(), new NetworkId(store.getExternalData().takeNextNetworkId()));
        holder.addComponent(TransformComponent.getComponentType(), new TransformComponent(cast.origin, new Rotation3f()));
        holder.addComponent(ModelComponent.getComponentType(), new ModelComponent(cast.bobberModel));
        cast.bobber = store.addEntity(holder, AddReason.SPAWN);
        cast.releasedAt = now;
        updateLine(cast, true, now);
        cast.biteAt = now + FLIGHT_NANOS + TimeUnit.MILLISECONDS.toNanos(
                ThreadLocalRandom.current().nextLong(2500, 5501));
    }

    private static void updateLine(Cast cast, boolean visible, long now) {
        var store = cast.bobber.getStore();
        if (!visible) {
            removeLine(cast);
            return;
        }

        // The server can read the aim but not the animated pose of the held item.
        var look = TargetUtil.getLook(cast.entity, store);
        var aim = look.getDirection();
        double yaw = Math.atan2(aim.x, aim.z);
        double forward = Math.sin(yaw);
        double depth = Math.cos(yaw);
        double settle = Math.clamp((double) (now - cast.releasedAt) / FLIGHT_NANOS, 0, 1);
        var tip = new Vector3d(look.getPosition()).add(
                forward * (1.75 - 0.35 * settle) - depth * 0.35,
                -0.22 + 1.05 * settle, depth * (1.75 - 0.35 * settle) + forward * 0.35);
        var bobber = store.getComponent(cast.bobber, TransformComponent.getComponentType());
        double tieHeight = (cast.rod.floatType() == RodSetup.FloatType.NONE ? 4.0 : 6.0) / 32;
        var end = new Vector3d(bobber.getPosition()).add(0, tieHeight, 0);
        var delta = new Vector3d(end).sub(tip);
        float length = (float) delta.length();
        var midpoint = tip.lerp(end, 0.5);
        var rotation = Rotation3f.lookAt(delta);
        if (cast.line == null || !cast.line.isValid()) {
            var asset = ModelAsset.getAssetMap().getAsset(LINE_MODEL);
            if (asset == null) {
                return;
            }
            var holder = EntityStore.REGISTRY.newHolder();
            holder.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
            holder.addComponent(NetworkId.getComponentType(), new NetworkId(store.getExternalData().takeNextNetworkId()));
            holder.addComponent(TransformComponent.getComponentType(), new TransformComponent(midpoint, rotation));
            holder.addComponent(ModelComponent.getComponentType(), new ModelComponent(Model.createUnitScaleModel(asset)));
            holder.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(length));
            cast.line = store.addEntity(holder, AddReason.SPAWN);
        } else {
            var transform = store.getComponent(cast.line, TransformComponent.getComponentType());
            transform.setPosition(midpoint);
            transform.setRotation(rotation);
            store.getComponent(cast.line, EntityScaleComponent.getComponentType()).setScale(length);
        }
    }

    private static void removeLine(Cast cast) {
        if (cast.line != null && cast.line.isValid()) {
            cast.line.getStore().removeEntity(cast.line, RemoveReason.REMOVE);
        }
        cast.line = null;
    }

    void updateReelHold(InteractionContext context, boolean held) {
        var entity = context.getEntity();
        var player = context.getCommandBuffer().getComponent(entity, PlayerRef.getComponentType());
        if (player == null) {
            return;
        }
        var cast = casts.get(player.getUuid());
        if (cast != null && cast.reelHud != null && cast.entity.equals(entity)) {
            long now = System.nanoTime();
            cast.pullUntil = held ? now + TimeUnit.MILLISECONDS.toNanos(250) : now;
        }
    }

    private void reelIn(PlayerRef player, Cast cast, CommandBuffer<EntityStore> commands) {
        long now = System.nanoTime();
        if (cast.bobber == null) {
            return;
        }
        if (!cast.bobber.isValid() || !canRetrieve(player, cast)) {
            finishReeling(player, cast, commands);
            return;
        }
        if (cast.reelHud != null) {
            return;
        }
        if (!cast.biting || now - cast.expires >= 0) {
            finishReeling(player, cast, commands);
            return;
        }

        var random = ThreadLocalRandom.current();
        int depth = Math.min(cast.depth, hookDepth(cast.world, cast.target, cast.rod));
        String itemId = cast.rod.lootAtRoll(depth, random.nextInt(100));
        if (cast.rod.requiresReelChallenge(itemId)) {
            var entityPlayer = commands.getComponent(cast.entity, Player.getComponentType());
            if (entityPlayer == null) {
                finishReeling(player, cast, commands);
                return;
            }
            cast.hookedItem = itemId;
            cast.reelHud = new ReelHud(player, entityPlayer.getHudManager(), new ReelChallenge(now, random.nextDouble(-0.15, 0.15)));
            cast.reelHud.open();
        } else if (finishReeling(player, cast, commands)) {
            awardCatch(player, cast, commands, itemId);
        }
    }

    private boolean finishReeling(PlayerRef player, Cast cast, CommandBuffer<EntityStore> commands) {
        if (!casts.remove(player.getUuid(), cast)) {
            return false;
        }
        if (cast.line != null && cast.line.isValid()) {
            commands.tryRemoveEntity(cast.line, RemoveReason.REMOVE);
        }
        if (cast.bobber != null && cast.bobber.isValid()) {
            commands.tryRemoveEntity(cast.bobber, RemoveReason.REMOVE);
        }
        if (cast.reelHud != null) {
            updateReelAnimation(cast, false, commands);
            cast.reelHud.close();
        }
        return true;
    }

    private void awardCatch(PlayerRef player, Cast cast, ComponentAccessor<EntityStore> components, String itemId) {
        if (cast.rod.rodFails(itemId, ThreadLocalRandom.current().nextInt(100))) {
            SoundUtil.playSoundEvent2dToPlayer(player, SNAP_SOUND, SoundCategory.SFX);
            return;
        }
        var inventory = PluginManager.get().getPlugin(GridInventoryPlugin.class);
        var loot = Item.getAssetMap().getAsset(itemId);
        if (inventory == null || !inventory.isEnabled() || loot == null) {
            getLogger().atWarning().log("Could not award %s: GridInventory or item asset unavailable", itemId);
            return;
        }
        try {
            if (RodSetup.isFish(itemId)) {
                inventory.grantCatch(cast.entity, cast.entity.getStore(), player, itemId);
            } else {
                inventory.grantItem(cast.entity, cast.entity.getStore(), player, itemId);
            }
        } catch (IOException error) {
            getLogger().atWarning().withCause(error).log("Could not save catch for %s", player.getUuid());
            return;
        }

        if (isHoldingRod(cast.entity, components)) {
            playRodAnimation(cast.entity, "Catch", components);
        }
        SoundUtil.playSoundEvent2dToPlayer(player, CATCH_SOUND, SoundCategory.UI);
        var entityPlayer = components.getComponent(cast.entity, Player.getComponentType());
        if (entityPlayer != null) {
            CatchHud.show(entityPlayer, player, cast.world, loot);
        }
    }

    private void clearCast(Cast cast) {
        removeBobber(cast);
        if (cast.reelHud != null) {
            if (cast.entity.isValid()) {
                updateReelAnimation(cast, false, cast.entity.getStore());
            }
            cast.reelHud.close();
        }
    }

    private static boolean isHoldingRod(Ref<EntityStore> entity, ComponentAccessor<EntityStore> components) {
        var held = InventoryComponent.getItemInHand(components, entity);
        return held != null && ROD_ID.equals(held.getItemId());
    }

    private void playRodAnimation(Ref<EntityStore> entity, String animation,
                                  ComponentAccessor<EntityStore> components) {
        var token = new Object();
        rodAnimations.put(entity, token);
        AnimationUtils.playAnimation(entity, AnimationSlot.Action, ROD_ANIMATIONS, animation, true, components);
        long duration = switch (animation) {
            case "Cast" -> 1100;
            case "Bite" -> 600;
            case "Catch" -> 1050;
            default -> 0;
        };
        if (duration > 0) {
            components.getExternalData().getWorld().scheduleAfter(() -> {
                if (rodAnimations.remove(entity, token) && entity.isValid()) {
                    AnimationUtils.stopAnimation(entity, AnimationSlot.Action, true, entity.getStore());
                }
            }, duration, TimeUnit.MILLISECONDS);
        }
    }

    private void updateReelAnimation(Cast cast, boolean reeling, ComponentAccessor<EntityStore> components) {
        if (cast.reelAnimating == reeling) {
            return;
        }
        cast.reelAnimating = reeling;
        if (reeling) {
            playRodAnimation(cast.entity, "Reel", components);
        } else {
            rodAnimations.remove(cast.entity);
            AnimationUtils.stopAnimation(cast.entity, AnimationSlot.Action, true, components);
        }
    }

    private static void removeBobber(Cast cast) {
        removeLine(cast);
        if (cast.bobber != null && cast.bobber.isValid()) {
            cast.bobber.getStore().removeEntity(cast.bobber, RemoveReason.REMOVE);
        }
    }

    private static boolean canRetrieve(PlayerRef player, Cast cast) {
        if (!cast.entity.isValid() || !cast.entity.equals(player.getReference())) {
            return false;
        }
        var store = cast.entity.getStore();
        var transform = store.getComponent(cast.entity, TransformComponent.getComponentType());
        return transform != null
                && transform.getPosition().distanceSquared(cast.landing) <= RETRIEVE_RANGE * RETRIEVE_RANGE
                && waterHeight(cast.world, cast.target) > 0;
    }

    private static Vector3d waterSurface(World world, Vector3i target, int castRange) {
        double height = waterHeight(world, target);
        if (height <= 0) {
            return null;
        }
        for (int step = 0; step < castRange; step++) {
            double above = waterHeight(world, new Vector3i(target.x, target.y + 1, target.z));
            if (above <= 0) {
                return new Vector3d(target.x + 0.5, target.y + height, target.z + 0.5);
            }
            target.y++;
            height = above;
        }
        return null;
    }

    private static int hookDepth(World world, Vector3i surface, RodSetup rod) {
        return rod.waterDepth(offset -> waterHeight(world,
                new Vector3i(surface.x, surface.y - offset, surface.z)) > 0);
    }

    private static double waterHeight(World world, Vector3i block) {
        var section = world.getChunkStore().getChunkSectionReferenceAtBlock(block.x, block.y, block.z);
        if (section == null || !section.isValid()) {
            return 0;
        }
        var blocks = section.getStore().getComponent(section, BlockSection.getComponentType());
        if (blocks != null) {
            var type = BlockType.getAssetMap().getAsset(blocks.get(block.x, block.y, block.z));
            if (type != null && type.getMaterial() == BlockMaterial.Solid) {
                return 0;
            }
        }
        var fluids = section.getStore().getComponent(section, FluidSection.getComponentType());
        if (fluids == null) {
            return 0;
        }
        var fluid = Fluid.getAssetMap().getAsset(fluids.getFluidId(block.x, block.y, block.z));
        if (fluid == null || !WATER_IDS.contains(fluid.getId())) {
            return 0;
        }
        return Math.clamp((double) fluids.getFluidLevel(block.x, block.y, block.z)
                / Math.max(1, fluid.getMaxFluidLevel()), 0.125, 1.0);
    }

    private static final class Cast {
        private final World world;
        private final Ref<EntityStore> entity;
        private final Model bobberModel;
        private final Vector3i target;
        private final Vector3d origin = new Vector3d();
        private final Vector3d landing;
        private final RodSetup rod;
        private final int depth;
        private Ref<EntityStore> bobber;
        private Ref<EntityStore> line;
        private double flightHeight;
        private long releasedAt;
        private long biteAt;
        private long biteStartedAt;
        private long expires;
        private boolean biting;
        private String hookedItem;
        private ReelHud reelHud;
        private boolean reelAnimating;
        private long pullUntil = System.nanoTime();

        private Cast(World world, Ref<EntityStore> entity, Model bobberModel, Vector3i target,
                     Vector3d landing, RodSetup rod, int depth) {
            this.world = world;
            this.entity = entity;
            this.bobberModel = bobberModel;
            this.target = target;
            this.landing = landing;
            this.rod = rod;
            this.depth = depth;
        }
    }
}
