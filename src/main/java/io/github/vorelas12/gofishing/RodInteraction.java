package io.github.vorelas12.gofishing;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.plugin.PluginManager;

public final class RodInteraction extends SimpleInstantInteraction {
    public static final BuilderCodec<RodInteraction> CODEC = BuilderCodec.builder(
            RodInteraction.class, RodInteraction::new, SimpleInstantInteraction.CODEC).build();

    @Override
    protected void firstRun(InteractionType type, InteractionContext context, CooldownHandler cooldown) {
        var rod = context.getHeldItem();
        if (type == InteractionType.Secondary && rod != null && FishingPlugin.ROD_ID.equals(rod.getItemId())) {
            var plugin = PluginManager.get().getPlugin(FishingPlugin.class);
            if (plugin != null && plugin.isEnabled()) {
                plugin.useRod(context);
            }
        }
    }
}
