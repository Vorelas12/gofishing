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
    private int marker;
    private int seconds = 5;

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

    boolean expired(long now) {
        return challenge.expired(now);
    }

    boolean hits(long now) {
        return challenge.hits(marker, now);
    }

    void advance(long now) {
        marker = challenge.marker(now);
        var commands = new UICommandBuilder();
        commands.setObject("#ReelMarker.Anchor", anchor(marker - 3, 0, 6, 24));
        int left = challenge.secondsLeft(now);
        if (seconds != left) {
            seconds = left;
            commands.set("#ReelTime.Text", Integer.toString(seconds));
        }
        update(false, commands);
    }

    @Override
    protected void build(UICommandBuilder commands) {
        commands.append("GoFishing/Reel.ui");
        commands.set("#ReelTitle.Text", Message.translation("server.gofishing.reelTitle"));
        commands.set("#ReelHint.Text", Message.translation("server.gofishing.reelHint"));
        commands.set("#ReelTime.Text", Integer.toString(seconds));
        commands.setObject("#ReelZone.Anchor", anchor(challenge.zoneStart(), 4, ReelChallenge.ZONE_WIDTH, 16));
        commands.setObject("#ReelMarker.Anchor", anchor(marker - 3, 0, 6, 24));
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
