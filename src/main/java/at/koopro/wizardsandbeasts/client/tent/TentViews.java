package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.tent.TentCompany;
import at.koopro.wizardsandbeasts.tent.TentPassage;
import at.koopro.wizardsandbeasts.tent.TentView;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** What this client was told lies behind the tent entrances around it, on both sides. */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class TentViews {

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final double SIGHT = 34.0;
    /** Entrances shown at once. */
    private static final int AT_ONCE = 3;
    private static final int KEPT = 12;

    private record Door(ResourceKey<Level> dimension, Vec3 at) {}

    /** One entrance; the picture before stays up until the next one is built. */
    static final class Sight {
        TentView view;
        @Nullable TentView shown;
        @Nullable TentMesh mesh;
        List<BlockEntity> fittings = List.of();
        @Nullable CompletableFuture<TentMesh.Draft> work;

        Sight(TentView view) {
            this.view = view;
        }

        void refresh() {
            if (work == null && shown != view) {
                TentView next = view;
                work = CompletableFuture.supplyAsync(() -> TentMesh.draft(next), Util.backgroundExecutor());
                building = next;
            } else if (work != null && work.isDone()) {
                try (TentMesh.Draft draft = work.join()) {
                    TentMesh next = new TentMesh(draft);
                    if (mesh != null) {
                        mesh.close();
                    }
                    mesh = next;
                    fittings = building == null ? List.of() : TentGhosts.fittings(building);
                } catch (RuntimeException e) {
                    LOGGER.error("The view through a tent's entrance could not be built", e);
                }
                shown = building;
                work = null;
            }
        }

        private @Nullable TentView building;

        void drop() {
            if (work != null) {
                work.thenAccept(TentMesh.Draft::close);
            }
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
        }
    }

    private static final Map<Door, Sight> SIGHTS = new LinkedHashMap<>();

    private TentViews() {}

    public static void accept(TentCompany company) {
        TentGhosts.accept(company);
    }

    public static void accept(TentView view) {
        Door door = new Door(view.dimension(), view.passage().here());
        Sight sight = SIGHTS.remove(door);
        if (sight == null) {
            sight = new Sight(view);
        } else {
            sight.view = view;
        }
        SIGHTS.put(door, sight);
        if (SIGHTS.size() > KEPT) {
            Iterator<Sight> oldest = SIGHTS.values().iterator();
            oldest.next().drop();
            oldest.remove();
        }
    }

    /** What was last shown outside the tent {@code eye} has just come out of. */
    static @Nullable Sight outside(Vec3 eye) {
        return SIGHTS.values().stream().filter(s -> s.mesh != null && s.shown != null && s.shown.darken() >= 0
                && s.shown.passage().there().distanceToSqr(eye) < 9.0).findFirst().orElse(null);
    }

    /** The entrances to draw for someone looking from {@code eye}, nearest last. */
    static List<Sight> before(Level level, Vec3 eye) {
        if (!Config.showTentInterior || !ModuleManager.isEnabled(Module.POCKET_DIMENSIONS)) {
            return List.of();
        }
        List<Sight> near = SIGHTS.values().stream()
                .filter(s -> s.view.dimension().equals(level.dimension()) && s.view.passage().here().distanceToSqr(eye) < SIGHT * SIGHT
                        && s.view.passage().depth(eye) < TentWindow.depth(s.view) && stands(level, s.view))
                .sorted(Comparator.comparingDouble(s -> s.view.passage().here().distanceToSqr(eye)))
                .limit(AT_ONCE).toList();
        near.forEach(Sight::refresh);
        return near.stream().filter(s -> s.mesh != null).toList().reversed();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player.isSpectator() || player.isPassenger() || !player.onGround()) {
            return;
        }
        Vec2 keys = player.input.getMoveVector();
        if (keys.lengthSquared() == 0.0f) {
            return;
        }
        Vec3 wish = new Vec3(keys.x, 0.0, keys.y).yRot(-player.getYRot() * Mth.DEG_TO_RAD);
        for (Sight sight : SIGHTS.values()) {
            TentPassage passage = sight.view.passage();
            if (sight.view.dimension().equals(player.level().dimension()) && passage.here().distanceToSqr(player.position()) < 4.0
                    && stands(player.level(), sight.view)) {
                Vec3 step = passage.lead(player.position(), wish);
                if (step != Vec3.ZERO) {
                    player.move(MoverType.SELF, step);
                    return;
                }
            }
        }
    }

    /** Whether the tent is still there. A room's own way out always is. */
    private static boolean stands(Level level, TentView view) {
        if (view.darken() >= 0 || level.dimension().equals(at.koopro.wizardsandbeasts.registry.ModDimensions.EXTENSION_REALM)) {
            return true;
        }
        TentPassage passage = view.passage();
        BlockPos centre = BlockPos.containing(passage.here().add(passage.into().getUnitVec3().scale(1.375)));
        return level.getBlockState(centre).is(ModBlocks.TENT_CANVAS.get());
    }

    /** Whether {@code eye} is at an entrance, a step before or past the threshold. */
    static boolean atDoor(Level level, Vec3 eye) {
        return SIGHTS.values().stream().anyMatch(s -> s.view.dimension().equals(level.dimension())
                && Math.abs(s.view.passage().depth(eye)) < 2.0 && s.view.passage().here().distanceToSqr(eye) < 9.0);
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft.getInstance().execute(() -> {
            SIGHTS.values().forEach(Sight::drop);
            SIGHTS.clear();
        });
    }
}
