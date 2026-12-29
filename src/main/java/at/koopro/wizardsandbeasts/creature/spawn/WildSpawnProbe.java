package at.koopro.wizardsandbeasts.creature.spawn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.gametest.WizardTestSupport;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Counts what really spawns around a player, biome by biome, in a world the generator made. The spawn rules can be read
 * and tested one by one, but only this says whether anything turns up.
 *
 * <p>Development only, and inert unless {@code WB_WILD_PROBE} is set: a comma-separated list of biome ids, or
 * {@code all} for one site per kind of country. The {@code wildProbe} run configuration gives it its own game directory
 * ({@code build/wild-probe}). A stand-in player is put down in each biome for {@code WB_WILD_PROBE_TICKS} ticks (default
 * 24000), half of them by day and half by night, with the server sprinting. Results go to
 * {@code wild_probe_report.txt}.
 *
 * <p>With {@code WB_WILD_PROBE_SURE=1} rarity and distance are left out and every arrival is taken away again, which
 * answers what can come at all rather than how often.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class WildSpawnProbe {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final @Nullable String MODE = FMLEnvironment.isProduction() ? null : System.getenv("WB_WILD_PROBE");
    private static final Path REPORT = Path.of("wild_probe_report.txt");
    private static final List<String> COUNTRY = List.of("forest", "dark_forest", "birch_forest", "plains", "meadow", "taiga",
            "snowy_taiga", "swamp", "mangrove_swamp", "savanna", "jungle", "bamboo_jungle", "cherry_grove", "badlands", "desert",
            "windswept_hills", "stony_peaks", "snowy_slopes", "river", "beach", "ocean", "deep_ocean", "warm_ocean",
            "nether_wastes", "soul_sand_valley", "basalt_deltas");
    private static final int SEARCH_RADIUS = 12_800;
    private static final int SETTLE_TICKS = 200;
    private static final int DAY = 1_000;
    private static final int NIGHT = 14_000;
    /** Eight days on, so every night is a full moon and the werewolf has its chance. */
    private static final long MOON = 8 * 24_000L;

    private static final List<String> lines = new ArrayList<>();
    private static final Deque<String> sites = new ArrayDeque<>();
    private static final Map<String, Integer> came = new TreeMap<>();
    private static final Map<String, Integer> total = new TreeMap<>();
    private static final List<Entity> arrivals = new ArrayList<>();
    private static int half = 12_000;
    private static @Nullable ServerPlayer player;
    private static String site = "";
    private static int age = -1;
    private static int aliveSamples;
    private static int aliveSum;
    private static long begun;

    private WildSpawnProbe() {}

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        if (MODE == null) {
            return;
        }
        WildSpawnRules.surely = "1".equals(System.getenv("WB_WILD_PROBE_SURE"));
        String ticks = System.getenv("WB_WILD_PROBE_TICKS");
        half = ticks == null ? half : Integer.parseInt(ticks.trim()) / 2;
        sites.addAll("all".equals(MODE) ? COUNTRY : Arrays.asList(MODE.split(",")));
        ServerLevel level = event.getServer().overworld();
        say("seed " + level.getSeed() + "; " + 2 * half + " ticks a site, half by day, half by night; spawn " + level.getRespawnData().pos());
        player = WizardTestSupport.placeMockPlayer(level, "wild-probe", UUID.nameUUIDFromBytes(new byte[] {4, 2}), GameType.CREATIVE);
        next(event.getServer());
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (MODE == null || age < SETTLE_TICKS || !(event.getEntity() instanceof Mob mob) || event.loadedFromDisk()) {
            return;
        }
        if (mob.getSpawnType() == EntitySpawnReason.NATURAL && ours(mob)) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
            came.merge(id, 1, Integer::sum);
            total.merge(id, 1, Integer::sum);
            if (WildSpawnRules.surely) {
                arrivals.add(mob);
            }
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (MODE == null || age < 0 || player == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = player.level();
        WizardTestSupport.drainClientbound(player);
        arrivals.forEach(Entity::discard);
        arrivals.clear();
        age++;
        if (age == SETTLE_TICKS) {
            // Chunks are there: stand on them, and start the count at sunrise.
            settle(level);
            hour(server, DAY);
            begun = System.nanoTime();
        } else if (age == SETTLE_TICKS + half) {
            hour(server, NIGHT);
        } else if (age >= SETTLE_TICKS + 2 * half) {
            report(level);
            next(server);
            return;
        }
        if (age > SETTLE_TICKS && age % 400 == 200) {
            aliveSamples++;
            aliveSum += alive(level).values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    private static void next(MinecraftServer server) {
        while (!sites.isEmpty()) {
            site = sites.poll();
            ServerLevel level = server.getLevel(List.of("nether_wastes", "soul_sand_valley", "basalt_deltas", "crimson_forest",
                    "warped_forest").contains(site) ? Level.NETHER : Level.OVERWORLD);
            BlockPos from = level.dimension() == Level.OVERWORLD ? level.getRespawnData().pos() : new BlockPos(0, 64, 0);
            // From 600 blocks out, past the ring the dangerous ones keep clear of the spawn point.
            var found = level.findClosestBiome3d(biome -> biome.is(net.minecraft.resources.Identifier.withDefaultNamespace(site)),
                    from.offset(600, 0, 600), SEARCH_RADIUS, 64, 64);
            if (found == null) {
                say(site + ": none within " + SEARCH_RADIUS + " blocks");
                continue;
            }
            came.clear();
            aliveSamples = 0;
            aliveSum = 0;
            BlockPos at = found.getFirst();
            player.setNoGravity(true);
            player.teleportTo(level, at.getX() + 0.5, level.dimension() == Level.NETHER ? at.getY() : 120, at.getZ() + 0.5,
                    java.util.Set.of(), 0, 0, true);
            level.getChunkSource().move(player);
            age = 0;
            server.tickRateManager().requestGameToSprint(SETTLE_TICKS + 2 * half + 20);
            return;
        }
        age = -1;
        say("over all sites: " + total);
        List<String> missing = WildHabits.all().stream().map(WildHabits.Habit::id).filter(id -> !total.containsKey(id)).toList();
        say("never came: " + missing);
        try {
            Files.write(REPORT, lines);
        } catch (IOException e) {
            LOGGER.error("Could not write the wild probe's report", e);
        }
        server.halt(false);
    }

    private static void settle(ServerLevel level) {
        if (level.dimension() == Level.NETHER) {
            return;
        }
        BlockPos at = player.blockPosition();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 3;
        player.teleportTo(at.getX() + 0.5, y, at.getZ() + 0.5);
        level.getChunkSource().move(player);
    }

    private static void hour(MinecraftServer server, int hour) {
        for (ServerLevel level : server.getAllLevels()) {
            level.setDayTime(level.getDayTime() - Math.floorMod(level.getDayTime(), MOON) + MOON + hour);
        }
    }

    private static boolean ours(Entity entity) {
        return entity.getType().getCategory() == WildCategory.WILD
                || "inferius".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath());
    }

    private static Map<String, Integer> alive(ServerLevel level) {
        Map<String, Integer> out = new TreeMap<>();
        for (Entity entity : level.getAllEntities()) {
            if (ours(entity)) {
                out.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath(), 1, Integer::sum);
            }
        }
        return out;
    }

    private static void report(ServerLevel level) {
        int animals = 0;
        for (Entity entity : level.getAllEntities()) {
            animals += entity.getType().getCategory() == MobCategory.CREATURE ? 1 : 0;
        }
        int count = came.values().stream().mapToInt(Integer::intValue).sum();
        double msPerTick = (System.nanoTime() - begun) / 1e6 / (2.0 * half);
        say(String.format(java.util.Locale.ROOT, "%s at %s: %d came %s; %.1f around on average; at the end %s; %d animals; %.2f ms a tick",
                site, player.blockPosition().toShortString(), count, came,
                aliveSamples == 0 ? 0.0 : (double) aliveSum / aliveSamples, alive(level), animals, msPerTick));
    }

    private static void say(String line) {
        lines.add(line);
        LOGGER.info("[WildProbe] {}", line);
    }
}
