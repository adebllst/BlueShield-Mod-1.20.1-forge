package com.example.blueshield.client;

import com.example.blueshield.BlueShieldMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Replaces the vanilla survival HUD with a compact bottom-centre bar stack.
 *
 * <p>Registration deliberately uses {@link RegisterGuiOverlaysEvent} instead of drawing from
 * {@code RenderGuiOverlayEvent.Post}: the ordered overlay registry always calls the overlay, even
 * when the hotbar or experience bar is hidden, which is what makes the UI appear reliably in
 * survival, creative and mounted states. Vanilla overlays are cancelled separately in
 * {@link VanillaHudHider}.</p>
 *
 * <pre>
 *   absorption (gold, only while > 0)
 *   shield     (blue)
 *   health     (red, with "current / max" text)
 *   hunger     (yellow, hidden in creative or while riding)
 * </pre>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CustomHudOverlay {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean registered;

    private static final int WIDTH = 182;
    private static final int HEALTH_HEIGHT = 8;
    private static final int SMALL_HEIGHT = 6;
    private static final int GAP = 2;

    /** Distance from the bottom of the screen to the top of the hunger bar. */
    private static final int STACK_BOTTOM_OFFSET = 59;

    private static final ResourceLocation BAR_BG = texture("bar_bg");
    private static final ResourceLocation BAR_RED = texture("bar_red");
    private static final ResourceLocation BAR_BLUE = texture("bar_blue");
    private static final ResourceLocation BAR_YELLOW = texture("bar_yellow");
    private static final ResourceLocation BAR_GOLD = texture("bar_gold");

    private CustomHudOverlay() {
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(BlueShieldMod.MODID, "textures/gui/" + name + ".png");
    }

    @SubscribeEvent
    public static void registerOverlay(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "custom_hud", CustomHudOverlay::render);
        registered = true;
        LOGGER.info("Blue Shield bar HUD registered");
    }

    /** True once the overlay registry has accepted the bar HUD. */
    public static boolean isRegistered() {
        return registered;
    }

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick,
                               int screenWidth, int screenHeight) {
        Minecraft minecraft = gui.getMinecraft();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        Player player = minecraft.player;
        if (player.isSpectator()) {
            return;
        }

        LivingEntity mount = null;
        if (player.getVehicle() instanceof LivingEntity vehicle) {
            mount = vehicle;
        }
        boolean mounted = mount != null;
        boolean creative = player.isCreative();

        float health = mounted ? mount.getHealth() : player.getHealth();
        float maxHealth = mounted ? mount.getMaxHealth() : player.getMaxHealth();
        float healthRatio = maxHealth <= 0.0F ? 0.0F : clamp(health / maxHealth);

        int left = (screenWidth - WIDTH) / 2;
        int hungerY = screenHeight - STACK_BOTTOM_OFFSET;
        int healthY = hungerY - GAP - HEALTH_HEIGHT;
        int shieldY = healthY - GAP - SMALL_HEIGHT;
        int absorptionY = shieldY - GAP - SMALL_HEIGHT;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        drawHealth(graphics, minecraft.font, left, healthY, health, maxHealth, healthRatio);
        drawShield(graphics, left, shieldY);
        drawAbsorption(graphics, player, left, absorptionY);

        if (!creative && !mounted) {
            drawHunger(graphics, player, left, hungerY);
        }

        if (!mounted) {
            drawGearStats(graphics, minecraft.font, player, screenWidth, screenHeight);
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static void drawHealth(GuiGraphics graphics, Font font, int left, int y,
                                   float health, float maxHealth, float ratio) {
        blit(graphics, BAR_BG, left, y, WIDTH, HEALTH_HEIGHT);

        if (ratio > 0.0F) {
            float brightness = 1.0F;
            if (ratio < 0.25F) {
                // Low-health pulse: dim the red fill with a sine wave so it visibly throbs.
                double wave = (Math.sin(System.currentTimeMillis() / 180.0D) + 1.0D) * 0.5D;
                brightness = 0.55F + 0.45F * (float) wave;
            }
            RenderSystem.setShaderColor(brightness, brightness, brightness, 1.0F);
            blitFill(graphics, BAR_RED, left + 1, y + 1, WIDTH - 2, HEALTH_HEIGHT - 2, ratio);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        String text = Math.round(health) + " / " + Math.round(maxHealth);
        int textWidth = font.width(text);
        graphics.drawString(font, text, left + (WIDTH - textWidth) / 2, y, 0xFFFFFF, true);
    }

    private static void drawShield(GuiGraphics graphics, int left, int y) {
        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        float maxShield = ClientShieldData.getMax();
        float shield = ClientShieldData.getShield();
        if (maxShield > 0.0F && shield > 0.0F) {
            blitFill(graphics, BAR_BLUE, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2,
                    clamp(shield / maxShield));
        }
    }

    private static void drawAbsorption(GuiGraphics graphics, Player player, int left, int y) {
        float absorption = player.getAbsorptionAmount();
        if (absorption <= 0.0F) {
            return;
        }

        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);
        float maxAbsorption = Math.max(player.getMaxHealth(), absorption);
        blitFill(graphics, BAR_GOLD, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2,
                clamp(absorption / maxAbsorption));
    }

    /**
     * Armor and armor-toughness values on the left/right of the hotbar. The text baseline is
     * aligned with the hotbar centre, and the values are hidden while riding (the mount replaces
     * the health bar) and while in spectator mode (the whole overlay returns earlier).
     */
    private static void drawGearStats(GuiGraphics graphics, Font font, Player player,
                                      int screenWidth, int screenHeight) {
        int center = screenWidth / 2;
        int y = screenHeight - 15;

        String armorText = "ARMOR " + Math.round(player.getAttributeValue(Attributes.ARMOR));
        int armorWidth = font.width(armorText);
        int armorX = Math.max(2, center - 95 - armorWidth);
        graphics.drawString(font, armorText, armorX, y, 0xFFFFFF, true);

        String toughnessText = "TOUGHNESS " + Math.round(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        int toughnessWidth = font.width(toughnessText);
        int toughnessX = center + 95;
        if (toughnessX + toughnessWidth > screenWidth - 2) {
            toughnessX = screenWidth - 2 - toughnessWidth;
        }
        graphics.drawString(font, toughnessText, toughnessX, y, 0xFFFFFF, true);
    }

    private static void drawHunger(GuiGraphics graphics, Player player, int left, int y) {
        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        FoodData food = player.getFoodData();
        float foodRatio = clamp(food.getFoodLevel() / 20.0F);
        if (foodRatio > 0.0F) {
            blitFill(graphics, BAR_YELLOW, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2, foodRatio);
        }

        float saturationRatio = clamp(food.getSaturationLevel() / 20.0F);
        if (saturationRatio > 0.0F) {
            // Translucent light-yellow overlay showing the saturation buffer.
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.35F);
            blitFill(graphics, BAR_YELLOW, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2, saturationRatio);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    /** Draws the full 256x16 texture scaled into the destination rectangle. */
    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                             int width, int height) {
        graphics.blit(texture, x, y, width, height, 0.0F, 0.0F, 256, 16, 256, 16);
    }

    /**
     * Draws a proportional fill: the source texture is cropped to the same ratio and stretched
     * into the destination width. This keeps the gradient/highlight while clipping the bar.
     */
    private static void blitFill(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                 int width, int height, float ratio) {
        if (ratio <= 0.0F) {
            return;
        }

        float clamped = clamp(ratio);
        int drawWidth = Math.max(1, Math.round(width * clamped));
        int sourceWidth = Math.max(1, Math.round(256 * clamped));
        graphics.blit(texture, x, y, drawWidth, height, 0.0F, 0.0F,
                sourceWidth, 16, 256, 16);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
