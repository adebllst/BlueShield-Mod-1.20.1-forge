package com.example.blueshield.client;

import com.example.blueshield.BlueShieldMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Replaces the vanilla survival HUD (health / armor / hunger / mount health) with a compact
 * bottom-centre bar stack:
 *
 * <pre>
 *   absorption (gold, only while > 0)
 *   shield     (blue)
 *   health     (red, with "current / max" text)
 *   hunger     (yellow, hidden in creative or while riding)
 * </pre>
 *
 * <p>All bars are 182 px wide and centred, sitting above the hotbar and experience bar. The
 * vanilla overlays are cancelled in {@link RenderGuiOverlayEvent.Pre}; the custom stack is drawn
 * after the hotbar overlay in {@link RenderGuiOverlayEvent.Post}.</p>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID, value = Dist.CLIENT)
public final class CustomHudOverlay {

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
    public static void onRenderOverlayPre(RenderGuiOverlayEvent.Pre event) {
        ResourceLocation id = event.getOverlay().id();
        if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id())
                || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())
                || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id())
                || id.equals(VanillaGuiOverlay.MOUNT_HEALTH.id())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        render(event.getGuiGraphics(), minecraft, minecraft.player,
                event.getWindow().getGuiScaledWidth(),
                event.getWindow().getGuiScaledHeight());
    }

    private static void render(GuiGraphics graphics, Minecraft minecraft, Player player,
                               int screenWidth, int screenHeight) {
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
