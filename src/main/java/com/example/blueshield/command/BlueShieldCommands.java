package com.example.blueshield.command;

import com.example.blueshield.BlueShieldMod;
import com.example.blueshield.shield.ShieldData;
import com.example.blueshield.shield.ShieldManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * {@code /blueshield max ...} — the admin-side maximum shield override.
 *
 * <pre>
 *   /blueshield max set &lt;value&gt; [&lt;targets&gt;]
 *   /blueshield max clear [&lt;targets&gt;]
 *   /blueshield max get [&lt;target&gt;]
 * </pre>
 *
 * <p>Targets are resolved with {@link EntityArgument}, so this works on any {@link LivingEntity}
 * — mobs included. Omitting the target uses the executing entity, which makes testing quick in
 * game. Permission level 2 (operator) is required for the whole tree.</p>
 *
 * <p>Semantics of the override: it replaces the armor/Shield Boost part of
 * {@link ShieldData#effectiveMax(net.minecraft.world.entity.LivingEntity)} while Fracture is still
 * subtracted, so {@code /blueshield max set 100} on a mob gives it 100 shield capacity that its
 * armor no longer controls, but Fracture hits can still eat into it.</p>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID)
public final class BlueShieldCommands {

    private static final SimpleCommandExceptionType NO_ENTITY = new SimpleCommandExceptionType(
            Component.translatable("blueshield.command.no_entity"));
    private static final SimpleCommandExceptionType NO_TARGETS = new SimpleCommandExceptionType(
            Component.translatable("blueshield.command.no_targets"));

    private BlueShieldCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("blueshield")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("max")
                        .then(Commands.literal("set")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0D))
                                        .executes(context -> setMax(context, selfTargets(context),
                                                DoubleArgumentType.getDouble(context, "value")))
                                        .then(Commands.argument("targets", EntityArgument.entities())
                                                .executes(context -> setMax(context,
                                                        EntityArgument.getEntities(context, "targets"),
                                                        DoubleArgumentType.getDouble(context, "value"))))))
                        .then(Commands.literal("clear")
                                .executes(context -> clearMax(context, selfTargets(context)))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(context -> clearMax(context,
                                                EntityArgument.getEntities(context, "targets")))))
                        .then(Commands.literal("get")
                                .executes(context -> getMax(context, selfTarget(context)))
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(context -> getMax(context,
                                                EntityArgument.getEntity(context, "target")))))));
    }

    private static List<LivingEntity> selfTargets(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return List.of(selfTarget(context));
    }

    private static LivingEntity selfTarget(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        Entity entity = context.getSource().getEntity();
        if (entity instanceof LivingEntity living) {
            return living;
        }
        throw NO_ENTITY.create();
    }

    private static int setMax(CommandContext<CommandSourceStack> context,
                              Collection<? extends Entity> targets, double value)
            throws CommandSyntaxException {
        List<LivingEntity> living = livingTargets(targets);
        for (LivingEntity entity : living) {
            ShieldManager.setMaxOverride(entity, (float) value);
        }

        String text = format(value);
        if (living.size() == 1) {
            LivingEntity only = living.get(0);
            context.getSource().sendSuccess(() -> Component.translatable(
                    "blueshield.command.max.set.single", only.getDisplayName(), text), true);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable(
                    "blueshield.command.max.set.multiple", text, living.size()), true);
        }
        return living.size();
    }

    private static int clearMax(CommandContext<CommandSourceStack> context,
                                Collection<? extends Entity> targets)
            throws CommandSyntaxException {
        List<LivingEntity> living = livingTargets(targets);
        for (LivingEntity entity : living) {
            ShieldManager.clearMaxOverride(entity);
        }

        if (living.size() == 1) {
            LivingEntity only = living.get(0);
            context.getSource().sendSuccess(() -> Component.translatable(
                    "blueshield.command.max.clear.single", only.getDisplayName()), true);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable(
                    "blueshield.command.max.clear.multiple", living.size()), true);
        }
        return living.size();
    }

    private static int getMax(CommandContext<CommandSourceStack> context, Entity target)
            throws CommandSyntaxException {
        if (!(target instanceof LivingEntity living)) {
            throw NO_ENTITY.create();
        }

        ShieldData data = ShieldManager.peek(living);
        float current = data == null ? 0.0F : data.getShield();
        float max = ShieldData.effectiveMax(living);
        Component override = data != null && data.hasMaxOverride()
                ? Component.literal(format(data.getMaxOverride()))
                : Component.translatable("blueshield.command.override.none");

        // Reported per target rather than aggregated: an admin wants the exact numbers.
        context.getSource().sendSuccess(() -> Component.translatable(
                "blueshield.command.max.get",
                living.getDisplayName(), format(current), format(max), override), false);
        return 1;
    }

    private static List<LivingEntity> livingTargets(Collection<? extends Entity> targets)
            throws CommandSyntaxException {
        List<LivingEntity> living = new ArrayList<>();
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity livingEntity) {
                living.add(livingEntity);
            }
        }
        if (living.isEmpty()) {
            throw NO_TARGETS.create();
        }
        return living;
    }

    /** Keeps command output readable: shield values are floats but almost always whole. */
    private static String format(double value) {
        if (Math.abs(value - Math.round(value)) < 1.0E-4F) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
