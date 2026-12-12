package com.example.blueshield.client;

import com.example.blueshield.BlueShieldMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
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
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Complete replacement for the vanilla survival HUD.
 *
 * <p>This single class does both jobs:</p>
 * <ul>
 *   <li>cancels vanilla health / armor / hunger / mount-health overlays in
 *       {@link RenderGuiOverlayEvent.Pre};</li>
 *   <li>draws the custom bar stack through {@link RegisterGuiOverlaysEvent}.</li>
 * </ul>
 *
 * <p>Because the annotation puts this class on the mod bus, it also registers itself on the Forge
 * bus from {@link #registerOverlay(RegisterGuiOverlaysEvent)} so the cancellation method receives
 * render events. If that registration ever fails, {@link #registered} stays false and the vanilla
 * HUD is left visible instead of ending up with no HUD at all.</p>
 *
 * <pre>
 *   absorption (pure gold, only while > 0)
 *   shield     (blue)
 *   health     (red, 8 px, "current / max" text)
 *   hunger     (yellow, hidden in creative or while riding)
 * </pre>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CustomHudOverlay {

    private static final Logger LOGGER = LogUtils.getLogger();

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

    /** ARGB pure gold used for the absorption fill. */
    private static final int ABSORPTION_GOLD = 0xFFFFD700;

    private static boolean registered;

    private CustomHudOverlay() {
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(BlueShieldMod.MODID, "textures/gui/" + name + ".png");
    }

    @SubscribeEvent
    public static void registerOverlay(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "custom_hud", CustomHudOverlay::render);

        // The annotation puts this class on the mod bus; render events are on the Forge bus.
        MinecraftForge.EVENT_BUS.register(ForgeEvents.class);
        registered = true;
        LOGGER.info("Blue Shield HUD registered (bars + absorption + armor/toughness text)");
    }

    public static boolean isRegistered() {
        return registered;
    }

    /**
     * Forge-bus listener. Kept as a nested class so the mod-bus event handler is not re-registered
     * on the Forge bus.
     */
    public static final class ForgeEvents {

        private ForgeEvents() {
        }

        @SubscribeEvent
        public static void onRenderOverlayPre(RenderGuiOverlayEvent.Pre event) {
            // Fail safe: never hide the vanilla HUD unless our replacement is actually registered.
            if (!registered) {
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

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick,
                               int screenWidth, int screenHeight) {
        Minecraft minecraft = gui.getMinecraft();
        if (minecraft == null || minecraft.player == null || minecraft.options.hideGui) {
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
     * Absorption bar above the blue shield bar. The background is the shared dark frame; the fill
     * is a solid pure-gold rectangle (0xFFFFD700), so it is visible even if the optional
     * bar_gold.png texture is absent.
     */
    private static void drawAbsorption(GuiGraphics graphics, Font font, Player player, int left, int y) {
        float absorption = player.getAbsorptionAmount();
        if (absorption <= 0.0F) {
            return;
        }

        float maxAbsorption = Math.max(player.getMaxHealth(), absorption);
        if (maxAbsorption <= 0.0F) {
            maxAbsorption = absorption;
        }
        float ratio = clamp(absorption / maxAbsorption);

        blit(graphics, BAR_BG, left, y, WIDTH, SMALL_HEIGHT);

        int fillWidth = Math.max(1, Math.round((WIDTH - 2) * ratio));
        graphics.fill(left + 1, y + 1, left + 1 + fillWidth, y + SMALL_HEIGHT - 1, ABSORPTION_GOLD);

        drawBarText(graphics, font, Math.round(absorption) + " / " + Math.round(maxAbsorption),
                left + WIDTH / 2, y - 1);
    }

    /**
     * Armor on the left of the hotbar and armor toughness on the right.
     *
     * <p>The armor value uses {@code player.getArmorValue()}; toughness is read from the attribute
     * with an explicit null check. The text baseline is aligned with the hotbar centre.</p>
     */
    private static void drawGearStats(GuiGraphics graphics, Font font, Player player,
                                      int screenWidth, int screenHeight) {
        int center = screenWidth / 2;
        int y = screenHeight - STACK_BOTTOM_OFFSET + SMALL_HEIGHT - 8;

        int armorValue = player.getArmorValue();
        String armorText = "护甲: " + armorValue;
        int armorWidth = font.width(armorText);
        int armorX = center - 120 - armorWidth / 2;
        if (armorX < 2) {
            armorX = 2;
        }
        graphics.fill(armorX - 2, y - 1, armorX + armorWidth + 2, y + 9, 0x66000000);
        graphics.drawString(font, armorText, armorX, y, 0xFFFFFF, true);

        AttributeInstance toughnessAttribute = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        double toughnessValue = toughnessAttribute == null ? 0.0D : toughnessAttribute.getValue();
        String toughnessText = "韧性: " + Math.round(toughnessValue);
        int toughnessWidth = font.width(toughnessText);
        int toughnessX = center + 100;
        if (toughnessX + toughnessWidth > screenWidth - 4) {
            toughnessX = screenWidth - 4 - toughnessWidth;
        }
        graphics.fill(toughnessX - 2, y - 1, toughnessX + toughnessWidth + 2, y + 9, 0x66000000);
        graphics.drawString(font, toughnessText, toughnessX, y, 0xFFFFFF, true);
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

    /** Draws the full 256x16 texture scaled into the destination rectangle. */
    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                             int width, int height) {
        graphics.blit(texture, x, y, width, height, 0.0F, 0.0F, 256, 16, 256, 16);
    }

    /**
     * Draws a proportional fill: the source texture is cropped to the same ratio and stretched
     * into the destination width while keeping the gradient and top highlight.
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
