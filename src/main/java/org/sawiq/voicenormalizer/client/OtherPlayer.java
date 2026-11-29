package org.sawiq.voicenormalizer.client;

import java.util.UUID;

/** Another player on the server, as the tab list names them. */
public record OtherPlayer(UUID id, String name) {
}
