package at.koopro.wizardsandbeasts.azkaban.command;

import at.koopro.wizardsandbeasts.azkaban.AzkabanDamageTypes;
import at.koopro.wizardsandbeasts.util.ChatReport;
import at.koopro.wizardsandbeasts.azkaban.attachment.AzkabanTrespasserData;
import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructure;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import at.koopro.wizardsandbeasts.network.azkaban.AzkabanTrespasserSyncPayload;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class AzkabanCommands {

    private AzkabanCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("azkaban")

                .then(Commands.literal("locate")
                        .executes(ctx -> locate(ctx.getSource())))

                .then(Commands.literal("teleport")
                        .executes(ctx -> teleport(ctx.getSource())))

                .then(Commands.literal("force_generate")
                        .executes(ctx -> forceGenerate(ctx.getSource())))

                .then(Commands.literal("info")
                        .executes(ctx -> dumpInfo(ctx.getSource())))

                .then(Commands.literal("summon_dementor")
                        .executes(ctx -> summonDementor(ctx.getSource())))

                .then(Commands.literal("dissipate_nearby")
                        .executes(ctx -> dissipateNearby(ctx.getSource())))

                .then(Commands.literal("imprison")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> imprison(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        Config.azkabanSentenceMinutes))
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 240))
                                        .executes(ctx -> imprison(ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                IntegerArgumentType.getInteger(ctx, "minutes"))))))

                .then(Commands.literal("release")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> release(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))

                .then(Commands.literal("tag")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> setTag(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), true))))

                .then(Commands.literal("untag")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> setTag(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), false))))

                .then(Commands.literal("chill")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amplifier", IntegerArgumentType.integer(0, 3))
                                        .executes(ctx -> applyChill(ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                IntegerArgumentType.getInteger(ctx, "amplifier"))))))

                .then(Commands.literal("kiss")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> applyKiss(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player")))));
    }

    // -------------------------------------------------------------------------
    // New worldgen subcommands
    // -------------------------------------------------------------------------

    private static int locate(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        BlockPos center = findCenter(level);
        if (center == null) {
            src.sendFailure(Component.literal("No Azkaban Fortress found within search range."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(
                "Azkaban Fortress: " + center.getX() + ", " + center.getY() + ", " + center.getZ()), false);
        return 1;
    }

    private static int teleport(CommandSourceStack src)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ServerLevel level = player.level();
        BlockPos center = findCenter(level);
        if (center == null) {
            src.sendFailure(Component.literal("No Azkaban Fortress found within search range."));
            return 0;
        }
        BlockPos pier = AzkabanStructure.pier(center);
        level.getChunk(pier);                    // the pier must stand before somebody is put on it
        player.teleportTo(pier.getX() + 0.5, pier.getY(), pier.getZ() + 0.5);
        src.sendSuccess(() -> Component.literal("Teleported to Azkaban's pier."), true);
        return 1;
    }

    private static int forceGenerate(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        BlockPos center = locate(level);
        if (center == null) {
            src.sendFailure(Component.literal("No Azkaban Fortress found within search range to force-generate."));
            return 0;
        }
        ChunkPos target = new ChunkPos(center);
        // Load the chunks the island spans so postProcess runs and blocks place.
        for (int dx = -5; dx <= 6; dx++) {
            for (int dz = -5; dz <= 6; dz++) {
                level.getChunk(target.x + dx, target.z + dz);
            }
        }
        src.sendSuccess(() -> Component.literal(
                "Forced generation around Azkaban at chunk " + target), true);
        return 1;
    }

    private static int dumpInfo(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        BlockPos center = findCenter(level);
        if (center == null) {
            src.sendFailure(Component.literal("No Azkaban Fortress found within search range."));
            return 0;
        }
        ChunkPos chunkPos = new ChunkPos(center);
        int seaLevel = level.getSeaLevel();
        int seabedY = level.getChunk(chunkPos.x, chunkPos.z)
                .getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                        center.getX(), center.getZ());
        net.minecraft.core.BlockPos spawnPos = level.getRespawnData().pos();
        double dist = Math.sqrt(
                Math.pow(center.getX() - spawnPos.getX(), 2) +
                Math.pow(center.getZ() - spawnPos.getZ(), 2));
        String biomeName = level.getBiome(center)
                .unwrapKey()
                .map(net.minecraft.resources.ResourceKey::toString)
                .orElse("unknown");

        // One component with embedded newlines was the wrong shape twice over: it invented a third
        // header style, and the chat log renders a multi-line component as one wrapped entry, so the
        // columns it was drawing collapsed anyway.
        ChatReport.of("Azkaban")
                .row("Center", center.getX() + ", " + center.getY() + ", " + center.getZ())
                .row("Chunk", "[" + chunkPos.x + ", " + chunkPos.z + "]")
                .row("Biome", biomeName)
                .row("Sea level", String.valueOf(seaLevel))
                .row("Seabed Y", String.valueOf(seabedY))
                .row("From spawn", (int) dist + " blocks")
                .send(src);
        return 1;
    }

    /**
     * Returns the Azkaban center: the cached/saved center if the structure has
     * generated, otherwise the place it will generate at. Null while the module is off.
     */
    private static @Nullable BlockPos findCenter(ServerLevel level) {
        BlockPos cached = AzkabanStructures.getCenter(level);
        if (cached != null) return cached;
        return locate(level);
    }

    private static @Nullable BlockPos locate(ServerLevel level) {
        StructureStart start = AzkabanStructures.findStart(level);
        return start == null ? null : AzkabanStructure.centerIn(start.getChunkPos(), level.getSeaLevel());
    }

    // -------------------------------------------------------------------------
    // Existing subcommands (unchanged)
    // -------------------------------------------------------------------------

    /** Locks a player up as if sentenced for an Unforgivable, without a trial and with nothing on the file. */
    private static int imprison(CommandSourceStack src, ServerPlayer target, int minutes) {
        if (!AzkabanSentences.active()) {
            src.sendFailure(Component.literal("Sentences need the Ministry and Azkaban modules, and azkabanSentenceMinutes above 0."));
            return 0;
        }
        if (!AzkabanSentences.begin(target, MagicalOffence.CRUCIO, minutes * SentenceRules.TICKS_PER_MINUTE)) {
            src.sendFailure(Component.literal("There is no Azkaban in this world, or it has no cell to spare."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(target.getName().getString() + " is taken to Azkaban for "
                + minutes + " minutes."), true);
        return 1;
    }

    private static int release(CommandSourceStack src, ServerPlayer target) {
        if (!AzkabanSentences.release(target, AzkabanSentences.Release.PARDONED)) {
            src.sendFailure(Component.literal(target.getName().getString() + " is not a prisoner."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(target.getName().getString() + " is released from Azkaban."), true);
        return 1;
    }

    private static int summonDementor(CommandSourceStack src)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer executor = src.getPlayerOrException();
        ServerLevel level = executor.level();
        DementorEntity dementor = new DementorEntity(ModEntities.DEMENTOR.get(), level);
        dementor.setPos(executor.getX(), executor.getY(), executor.getZ());
        level.addFreshEntity(dementor);
        src.sendSuccess(() -> Component.literal("Dementor summoned."), true);
        return 1;
    }

    private static int dissipateNearby(CommandSourceStack src)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer executor = src.getPlayerOrException();
        ServerLevel level = executor.level();
        AABB box = executor.getBoundingBox().inflate(32);
        List<DementorEntity> dementors = level.getEntitiesOfClass(DementorEntity.class, box, LivingEntity::isAlive);
        for (DementorEntity d : dementors) {
            d.hurt(level.damageSources().source(AzkabanDamageTypes.DEMENTOR_DISSIPATE), Float.MAX_VALUE);
        }
        int count = dementors.size();
        src.sendSuccess(() -> Component.literal("Dissipated " + count + " Dementor(s)."), true);
        return count;
    }

    private static int setTag(CommandSourceStack src, ServerPlayer target, boolean tagged) {
        target.setData(ModAttachments.AZKABAN_TRESPASSER_TAG.get(),
                new AzkabanTrespasserData(tagged));
        PacketDistributor.sendToPlayer(target, new AzkabanTrespasserSyncPayload(tagged));
        src.sendSuccess(() -> Component.literal(
                (tagged ? "Tagged" : "Untagged") + " " + target.getName().getString() +
                " as Azkaban trespasser."), true);
        return 1;
    }

    private static int applyChill(CommandSourceStack src, ServerPlayer target, int amplifier) {
        target.addEffect(new MobEffectInstance(ModEffects.DEMENTOR_CHILL, 200, amplifier, false, true, true));
        src.sendSuccess(() -> Component.literal(
                "Applied DEMENTOR_CHILL amp=" + amplifier + " to " + target.getName().getString()), true);
        return 1;
    }

    private static int applyKiss(CommandSourceStack src, ServerPlayer target) {
        if (!(target.level() instanceof ServerLevel sl)) return 0;
        target.addEffect(new MobEffectInstance(
                ModEffects.SOUL_DRAINED, Integer.MAX_VALUE / 20, 0, false, true, true));
        target.hurt(sl.damageSources().source(AzkabanDamageTypes.DEMENTOR_KISS), 4.0f);
        src.sendSuccess(() -> Component.literal(
                target.getName().getString() + " was Kissed by a Dementor."), true);
        return 1;
    }
}
