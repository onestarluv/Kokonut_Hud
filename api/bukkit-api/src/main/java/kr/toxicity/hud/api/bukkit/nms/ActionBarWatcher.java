package kr.toxicity.hud.api.bukkit.nms;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Kokonut: tells the system message HUD that visible action bar text is being sent to a player, because both are drawn
 * in the same place. Called on network threads.
 */
public final class ActionBarWatcher {
    private static volatile Consumer<UUID> listener = player -> {};

    private ActionBarWatcher() {
    }

    public static void listen(@NotNull Consumer<UUID> newListener) {
        listener = newListener;
    }

    public static void sent(@NotNull UUID player) {
        listener.accept(player);
    }
}
