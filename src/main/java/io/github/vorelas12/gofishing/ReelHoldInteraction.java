package io.github.vorelas12.gofishing;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChargingInteraction;
import com.hypixel.hytale.server.core.plugin.PluginManager;

public final class ReelHoldInteraction extends ChargingInteraction {
    public static final BuilderCodec<ReelHoldInteraction> CODEC = BuilderCodec.builder(
            ReelHoldInteraction.class, ReelHoldInteraction::new, ChargingInteraction.CODEC).build();

    @Override
    protected void tick0(boolean first, float time, InteractionType type, InteractionContext context,
                         CooldownHandler cooldown) {
        super.tick0(first, time, type, context, cooldown);
        var plugin = PluginManager.get().getPlugin(FishingPlugin.class);
        if (type == InteractionType.Secondary && plugin != null && plugin.isEnabled()) {
            var client = context.getClientState();
            boolean held = client != null && client.chargeValue == -1.0f
                    && context.getState().state == InteractionState.NotFinished;
            plugin.updateReelHold(context, held);
        }
    }
}
