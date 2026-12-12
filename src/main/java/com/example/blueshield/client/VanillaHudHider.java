package com.example.blueshield.client;

import com.example.blueshield.BlueShieldMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Cancels the vanilla survival overlays that {@link CustomHudOverlay} replaces.
 *
 * <p>Kept on the Forge bus so it runs even if the custom overlay registration is changed. Air
 * bubbles are intentionally left alone; the custom bar stack sits above the air row.</p>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID, value = Dist.CLIENT)
public final class VanillaHudHider {

    private VanillaHudHider() {
    }

    @SubscribeEvent
    public static void onRenderOverlayPre(RenderGuiOverlayEvent.Pre event) {
        // Fail safe: if the custom HUD failed to register, keep the vanilla HUD visible.
        if (!CustomHudOverlay.isRegistered()) {
            return;
        }

        ResourceLocation id = event.getOverlay().id();
        if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id())
                || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())
                || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id())
                || id.equals(VanillaGuiOverlay.MOUNT_HEALTH.id())) {
            event.setCanceled(true);
        }
    }
}
