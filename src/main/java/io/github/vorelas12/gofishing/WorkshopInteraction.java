package io.github.vorelas12.gofishing;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import io.github.vorelas12.gridinventory.GridInventoryPlugin;

public final class WorkshopInteraction extends SimpleInstantInteraction {
    public static final BuilderCodec<WorkshopInteraction> CODEC = BuilderCodec.builder(
            WorkshopInteraction.class, WorkshopInteraction::new, SimpleInstantInteraction.CODEC).build();

    @Override
    protected void firstRun(InteractionType type, InteractionContext context, CooldownHandler cooldown) {
        if (type != InteractionType.Use) {
            return;
        }
        var target = context.getTargetBlock();
        if (target == null) {
            target = context.getTargetBlockRaw();
        }
        var inventory = PluginManager.get().getPlugin(GridInventoryPlugin.class);
        if (target != null && inventory != null && inventory.isEnabled()) {
            var entity = context.getEntity();
            var position = target;
            context.getCommandBuffer().run(store -> inventory.openFishingWorkshop(entity, store, position));
        }
    }
}
