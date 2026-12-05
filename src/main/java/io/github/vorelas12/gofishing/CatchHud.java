package io.github.vorelas12.gofishing;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;

import java.util.concurrent.TimeUnit;

final class CatchHud extends CustomUIHud {
    private static final String KEY = "Vorelas12.GoFishing.Catch";
    private final Item fish;

    private CatchHud(PlayerRef player, Item fish) {
        super(player, KEY);
        this.fish = fish;
    }

    static void show(Player player, PlayerRef ref, World world, Item fish) {
        var manager = player.getHudManager();
        var hud = new CatchHud(ref, fish);
        manager.addCustomHud(ref, hud);
        world.scheduleAfter(() -> {
            if (ref.isValid() && manager.getCustomHud(KEY) == hud) {
                manager.removeCustomHud(ref, KEY);
            }
        }, 4, TimeUnit.SECONDS);
    }

    static void clear(Player player, PlayerRef ref) {
        player.getHudManager().removeCustomHud(ref, KEY);
    }

    @Override
    protected void build(UICommandBuilder commands) {
        commands.append("GoFishing/Catch.ui");
        commands.set("#CatchTitle.Text", Message.translation("server.gofishing.catchTitle"));
        commands.set("#CatchName.Text", fish.getTranslationMessage());
        commands.set("#CatchIcon.ItemId", fish.getId());
    }
}
