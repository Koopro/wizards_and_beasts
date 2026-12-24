package at.koopro.wizardsandbeasts.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.util.List;

/**
 * Datapack dimensions for the game-test server. {@link GameTestServer} bakes its world from an empty dimension registry,
 * so it only ever has the overworld, the Nether and the End; every other server has these levels from the start.
 */
@NullMarked
final class GameTestDimensions {

    private GameTestDimensions() {}

    /**
     * The level, opened from its datapack file if this is a game-test server that came up without it. The server owns it
     * from then on: it ticks, saves and closes with the others. {@code null} if there is no such dimension.
     */
    @SuppressWarnings("deprecation") // NeoForge's own way to add a level to a running server
    static @Nullable ServerLevel open(MinecraftServer server, ResourceKey<Level> key) {
        ServerLevel there = server.getLevel(key);
        if (there != null || !(server instanceof GameTestServer)) {
            return there;
        }
        Identifier file = key.identifier().withPath(path -> "dimension/" + path + ".json");
        var resource = server.getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        LevelStem stem;
        try (Reader reader = resource.get().openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), json)
                    .getOrThrow(error -> new IllegalStateException(file + ": " + error));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + file, e);
        }
        ServerLevel overworld = server.overworld();
        var world = server.getWorldData();
        ServerLevel level = new ServerLevel(server, server.executor, server.storageSource,
                new DerivedLevelData(world, world.overworldData()), key, stem, world.isDebugWorld(),
                BiomeManager.obfuscateSeed(world.worldGenOptions().seed()), List.of(), false, overworld.getRandomSequences());
        server.forgeGetWorldMap().put(key, level);
        server.markWorldsDirty();
        level.getWorldBorder().setAbsoluteMaxSize(server.getAbsoluteMaxWorldSize());
        server.getPlayerList().addWorldborderListener(level);
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        return level;
    }
}
