package com.example.blueshield.client;

import com.example.blueshield.BlueShieldMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Complete custom survival HUD.
 *
 * <p>{@link RenderGuiOverlayEvent.Pre} cancels every vanilla heart/armor/food overlay;
 * {@link RenderGuiOverlayEvent.Post} draws the whole custom HUD after the hotbar.</p>
 *
 * <pre>
 *   absorption (gold, current / 16, only while > 0)
 *   shield     (blue, current / max)
 *   health     (red, 8 px, current / max)
 *   hunger     (yellow, current / 20)
 * </pre>
 *
 * <p>The left and right sides of the hotbar show the vanilla-style iron chestplate icon with
 * the armor value, and the diamond chestplate icon with the armor toughness value.</p>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID, value = Dist.CLIENT)
public final class CustomHudOverlay {

    private static final int WIDTH = 182;
    private static final int HEALTH_HEIGHT = 8;
    private static final int SMALL_HEIGHT = 6;
    private static final int GAP = 2;

    /** Distance from the bottom of the screen to the top of the hunger bar. */
    private static final int STACK_BOTTOM_OFFSET = 59;

    /** Damage absorption is always measured against 16 points. */
    private static final float MAX_ABSORPTION = 16.0F;
    private static final int ABSORPTION_GOLD = 0xFFFFD700;

    private static final ResourceLocation BAR_BG = texture("bar_bg");
    private static final ResourceLocation BAR_RED = texture("bar_red");
    private static final ResourceLocation BAR_BLUE = texture("bar_blue");
    private static final ResourceLocation BAR_YELLOW = texture("bar_yellow");
    private static final ResourceLocation ICON_ARMOR = texture("icon_armor");
    private static final ResourceLocation ICON_TOUGHNESS = texture("icon_toughness");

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
        if (minecraft == null || minecraft.player == null || minecraft.options.hideGui) {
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
        drawShield(graphics, minecraft.font, left, shieldY);
        drawAbsorption(graphics, minecraft.font, player, left, absorptionY);

        if (!creative && !mounted) {
            drawHunger(graphics, minecraft.font, player, left, hungerY);
        }

        drawGearStats(graphics, minecraft.font, player, screenWidth, screenHeight);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static void drawHealth(GuiGraphics graphics, Font font, int left, int y,
                                   float health, float maxHealth, float ratio) {
        blit(graphics, BAR_BG, left, y, WIDTH, HEALTH_HEIGHT);

        if (ratio > 0.0F) {
            float brightness = 1.0F;
            if (ratio < 0.25F) {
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

    private static void drawShield(GuiGraphics graphics, Font font, int left, int y) {
        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        float maxShield = ClientShieldData.getMax();
        float shield = ClientShieldData.getShield();
        if (maxShield > 0.0F) {
            if (shield > 0.0F) {
                blitFill(graphics, BAR_BLUE, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2,
                        clamp(shield / maxShield));
            }
            drawBarText(graphics, font, Math.round(shield) + " / " + Math.round(maxShield),
                    left + WIDTH / 2, y - 1);
        }
    }

    /**
     * Damage absorption bar above the blue shield bar. The maximum is fixed at 16, so the fill
     * ratio is {@code min(1, absorption / 16)}. If the player has no absorption, nothing is drawn.
     */
    private static void drawAbsorption(GuiGraphics graphics, Font font, Player player, int left, int y) {
        float absorption = player.getAbsorptionAmount();
        if (absorption <= 0.0F) {
            return;
        }

        float ratio = clamp(absorption / MAX_ABSORPTION);

        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        int fillWidth = Math.max(1, Math.round((WIDTH - 2) * ratio));
        graphics.fill(left + 1, y + 1, left + 1 + fillWidth, y + SMALL_HEIGHT - 1, ABSORPTION_GOLD);

        drawBarText(graphics, font, Math.round(absorption) + " / 16", left + WIDTH / 2, y - 1);
    }

    /**
     * Iron chestplate icon + armor number on the left, diamond chestplate icon + toughness number
     * on the right. Both groups are vertically aligned with the bottom of the bar stack so they
     * stay clear of the hotbar and the offhand slot.
     */
    private static void drawGearStats(GuiGraphics graphics, Font font, Player player,
                                      int screenWidth, int screenHeight) {
        int center = screenWidth / 2;
        int textY = screenHeight - STACK_BOTTOM_OFFSET + SMALL_HEIGHT - 8;
        int iconY = textY - 4;

        int armorValue = player.getArmorValue();
        drawIconStat(graphics, font, ICON_ARMOR, Integer.toString(armorValue),
                center - 110, iconY, textY, screenWidth);

        AttributeInstance toughnessAttribute = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        double toughness = toughnessAttribute == null ? 0.0D : toughnessAttribute.getValue();
        drawIconStat(graphics, font, ICON_TOUGHNESS, Long.toString(Math.round(toughness)),
                center + 110, iconY, textY, screenWidth);
    }

    private static void drawIconStat(GuiGraphics graphics, Font font, ResourceLocation icon,
                                     String value, int groupCenterX, int iconY, int textY,
                                     int screenWidth) {
        int textWidth = font.width(value);
        int groupWidth = 16 + 2 + textWidth;
        int groupX = groupCenterX - groupWidth / 2;
        if (groupX < 2) {
            groupX = 2;
        }
        if (groupX + groupWidth > screenWidth - 2) {
            groupX = screenWidth - 2 - groupWidth;
        }

        graphics.blit(icon, groupX, iconY, 16, 16, 0.0F, 0.0F, 16, 16, 16, 16);
        graphics.drawString(font, value, groupX + 18, textY, 0xFFFFFF, true);
    }

    private static void drawHunger(GuiGraphics graphics, Font font, Player player, int left, int y) {
        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        FoodData food = player.getFoodData();
        float foodRatio = clamp(food.getFoodLevel() / 20.0F);
        if (foodRatio > 0.0F) {
            blitFill(graphics, BAR_YELLOW, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2, foodRatio);
        }

        float saturationRatio = clamp(food.getSaturationLevel() / 20.0F);
        if (saturationRatio > 0.0F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.35F);
            blitFill(graphics, BAR_YELLOW, left + 1, y + 1, WIDTH - 2, SMALL_HEIGHT - 2, saturationRatio);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        drawBarText(graphics, font, food.getFoodLevel() + " / 20", left + WIDTH / 2, y - 1);
    }

    private static void drawBarText(GuiGraphics graphics, Font font, String text,
                                    int centerX, int y) {
        int width = font.width(text);
        graphics.drawString(font, text, centerX - width / 2, y, 0xFFFFFF, true);
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                             int width, int height) {
        graphics.blit(texture, x, y, width, height, 0.0F, 0.0F, 256, 16, 256, 16);
    }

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
