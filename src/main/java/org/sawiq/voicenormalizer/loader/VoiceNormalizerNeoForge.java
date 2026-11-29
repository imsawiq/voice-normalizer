package org.sawiq.voicenormalizer.loader;

//? if neoforge {
/*import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.sawiq.voicenormalizer.VoiceNormalizer;
import org.sawiq.voicenormalizer.client.VoiceNormalizerClient;
import org.sawiq.voicenormalizer.client.KeyBindings;
import org.sawiq.voicenormalizer.client.ui.SettingsScreen;
import org.sawiq.voicenormalizer.voice.plasmo.PlasmoVoiceAddon;

// NeoForge entrypoint, client only. Simple Voice Chat finds its plugin by the
// @ForgeVoicechatPlugin annotation; Plasmo Voice is handed its addon here,
// and only when it is installed.
@Mod(value = VoiceNormalizer.NEOFORGE_MOD_ID, dist = Dist.CLIENT)
public final class VoiceNormalizerNeoForge {
    private final KeyMapping.Category category = new KeyMapping.Category(KeyBindings.CATEGORY_ID);
    private final KeyBindings keys = new KeyBindings(this.category);

    public VoiceNormalizerNeoForge(IEventBus modEventBus, ModContainer container) {
        VoiceNormalizerClient.INSTANCE.initialize(FMLPaths.CONFIGDIR.get(), this.keys);
        if (ModList.get().isLoaded("plasmovoice")) {
            PlasmoVoiceAddon.register();
        }
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SettingsScreen(parent));

        modEventBus.addListener(this::registerKeys);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onShutdown);
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(this.category);
        this.keys.all().forEach(event::register);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        VoiceNormalizerClient.INSTANCE.tick(Minecraft.getInstance());
    }

    private void onShutdown(GameShuttingDownEvent event) {
        VoiceNormalizerClient.INSTANCE.shutdown();
    }
}
*///?}
