package io.github.vorelas12.gofishing;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.ui.Anchor;
import com.hypixel.hytale.server.core.ui.Value;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;

final class ReelHud extends CustomUIHud {
    private static final String KEY = "Vorelas12.GoFishing.Reel";
    private final HudManager manager;
    private final ReelChallenge challenge;

    ReelHud(PlayerRef ref, HudManager manager, ReelChallenge challenge) {
        super(ref, KEY);
        this.manager = manager;
        this.challenge = challenge;
    }

    void open() {
        manager.addCustomHud(getPlayerRef(), this);
    }

    void close() {
        if (manager.getCustomHud(KEY) == this && getPlayerRef().isValid()) {
            manager.removeCustomHud(getPlayerRef(), KEY);
        }
    }

    static void clear(PlayerRef ref, HudManager manager) {
        manager.removeCustomHud(ref, KEY);
    }

    ReelChallenge.Outcome advance(long now, boolean lifting) {
        var result = challenge.advance(now, lifting);
        if (result == ReelChallenge.Outcome.ACTIVE) {
            var commands = new UICommandBuilder();
            drawTrack(commands);
            update(false, commands);
        }
        return result;
    }

    @Override
    protected void build(UICommandBuilder commands) {
        commands.append("GoFishing/Reel.ui");
        commands.set("#ReelTitle.Text", Message.translation("server.gofishing.reelTitle"));
        commands.set("#ReelHint.Text", Message.translation("server.gofishing.reelHint"));
        drawTrack(commands);
    }

    private void drawTrack(UICommandBuilder commands) {
        int height = challenge.progressHeight();
        commands.setObject("#ReelZone.Anchor", anchor(3, challenge.zoneTop(), 50, ReelChallenge.ZONE_HEIGHT));
        commands.setObject("#ReelMarker.Anchor", anchor(9, challenge.fishTop(), 38, 12));
        commands.setObject("#ReelProgress.Anchor", anchor(1, ReelChallenge.TRACK_HEIGHT - height, 12, height));
    }

    private static Anchor anchor(int left, int top, int width, int height) {
        var anchor = new Anchor();
        anchor.setLeft(Value.of(left));
        anchor.setTop(Value.of(top));
        anchor.setWidth(Value.of(width));
        anchor.setHeight(Value.of(height));
        return anchor;
    }
}
