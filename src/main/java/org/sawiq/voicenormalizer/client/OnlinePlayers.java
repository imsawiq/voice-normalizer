package org.sawiq.voicenormalizer.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Who is on the server, copied from the tab list on the game thread now and
 * then, so names can be shown for the voices Voice Normalizer hears.
 */
final class OnlinePlayers {
    private volatile Map<UUID, String> names = Map.of();
    private volatile UUID self;

    /** Game thread only. */
    void refresh(Minecraft client) {
        this.self = client.player == null ? null : client.player.getUUID();
        ClientPacketListener connection = client.getConnection();
        if (connection == null) {
            this.names = Map.of();
            return;
        }
        Map<UUID, String> current = new HashMap<>();
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            current.put(info.getProfile().id(), info.getProfile().name());
        }
        this.names = Map.copyOf(current);
    }

    /** Everyone but the player, by name. */
    List<OtherPlayer> others() {
        List<OtherPlayer> others = new ArrayList<>();
        this.names.forEach((id, name) -> {
            if (!id.equals(this.self)) {
                others.add(new OtherPlayer(id, name));
            }
        });
        others.sort(Comparator.comparing(OtherPlayer::name, String.CASE_INSENSITIVE_ORDER));
        return others;
    }

    /** The player's name, or null for a voice that is not a player on this server. */
    String nameOf(UUID id) {
        return this.names.get(id);
    }
}
