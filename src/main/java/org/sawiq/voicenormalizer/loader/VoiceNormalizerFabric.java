package org.sawiq.voicenormalizer.loader;

//? if fabric {
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.client.KeyBindings;
import org.sawiq.voicenormalizer.voice.plasmo.PlasmoVoiceAddon;

/**
 * Fabric entrypoint. Simple Voice Chat finds its plugin through the
 * "voicechat" entrypoint in fabric.mod.json; Plasmo Voice is handed its addon
 * here, and only when it is installed, so its classes are never touched
 * without it.
 */
public final class VoiceNormalizerFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBindings keys = new KeyBindings(KeyMapping.Category.register(KeyBindings.CATEGORY_ID));
        keys.all().forEach(KeyMappingHelper::registerKeyMapping);

        VoiceNormalizerClient client = VoiceNormalizerClient.INSTANCE;
        client.initialize(FabricLoader.getInstance().getConfigDir(), keys);
        if (FabricLoader.getInstance().isModLoaded("plasmovoice")) {
            PlasmoVoiceAddon.register();
        }

        ClientTickEvents.END_CLIENT_TICK.register(client::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> client.shutdown());
    }
}
//?}
