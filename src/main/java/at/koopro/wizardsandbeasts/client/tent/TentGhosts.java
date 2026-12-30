package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.tent.TentCompany;
import at.koopro.wizardsandbeasts.tent.TentPassage;
import at.koopro.wizardsandbeasts.tent.TentView;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything in the view through a tent's entrance that is not a plain block: whoever is on the far side, and chests,
 * signs and the like. None of it is in the client's level. They are stand-ins that are only drawn, and nothing else in the
 * game meets them.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
final class TentGhosts {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Ticks a stand-in takes to where its original is; the server reports every second tick. */
    private static final int GLIDE = 3;
    /** Not heard of for this long, they are no longer shown, and later forgotten. */
    private static final int SILENT = 20;
    private static final int FORGOTTEN = 400;

    private record Door(ResourceKey<Level> dimension, Vec3 at) {}

    private static final class Ghost {
        final Entity body;
        Vec3 goal;
        float yaw;
        float turn;
        float head;
        float pitch;
        int left;

        Ghost(Entity body, TentCompany.Seen seen) {
            this.body = body;
            goal = seen.at();
            aim(seen);
            left = 1;
            step();
            body.setOldPosAndRot();
        }

        void aim(TentCompany.Seen seen) {
            goal = seen.at();
            yaw = seen.yaw();
            turn = seen.body();
            head = seen.head();
            pitch = seen.pitch();
            left = GLIDE;
        }

        void step() {
            body.setOldPosAndRot();
            body.tickCount++;
            float part = left > 0 ? 1.0f / left : 1.0f;
            Vec3 before = body.position();
            Vec3 now = before.lerp(goal, part);
            body.setPos(now);
            body.setYRot(Mth.rotLerp(part, body.getYRot(), yaw));
            body.setXRot(Mth.lerp(part, body.getXRot(), pitch));
            if (body instanceof LivingEntity living) {
                living.yBodyRotO = living.yBodyRot;
                living.yHeadRotO = living.yHeadRot;
                living.yBodyRot = Mth.rotLerp(part, living.yBodyRot, turn);
                living.yHeadRot = Mth.rotLerp(part, living.yHeadRot, head);
                float pace = (float) Math.min(1.0, now.subtract(before).horizontalDistance() * 4.0);
                living.walkAnimation.update(pace, 0.4f, living.isBaby() ? 3.0f : 1.0f);
            }
            left = Math.max(0, left - 1);
        }
    }

    private static final class Company {
        Map<UUID, Ghost> ghosts = new HashMap<>();
        int silent;
    }

    private static final Map<Door, Company> COMPANIES = new HashMap<>();
    /** Kinds that could not be drawn outside a level of their own. */
    private static final Set<Object> BROKEN = new HashSet<>();

    private TentGhosts() {}

    static void accept(TentCompany payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Company company = COMPANIES.computeIfAbsent(new Door(payload.dimension(), payload.door()), k -> new Company());
        company.silent = 0;
        Map<UUID, Ghost> now = new HashMap<>();
        for (TentCompany.Seen seen : payload.seen()) {
            Ghost ghost = company.ghosts.get(seen.id());
            if (ghost == null || ghost.body.getType() != seen.type() || ghost.body.level() != mc.level) {
                Entity body = seen.looks().isEmpty() || BROKEN.contains(seen.type()) ? null : body(mc, seen);
                if (body == null) {
                    continue;
                }
                dress(body, seen);
                ghost = new Ghost(body, seen);
            } else {
                dress(ghost.body, seen);
                ghost.aim(seen);
            }
            now.put(seen.id(), ghost);
        }
        company.ghosts = now;
    }

    private static @Nullable Entity body(Minecraft mc, TentCompany.Seen seen) {
        Entity body;
        if (seen.type() == EntityType.PLAYER) {
            PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(seen.id());
            if (info == null) {
                return null;
            }
            body = new RemotePlayer(mc.level, info.getProfile());
        } else {
            body = seen.type().create(mc.level, EntitySpawnReason.LOAD);
        }
        if (body != null) {
            body.setUUID(seen.id());
        }
        return body;
    }

    private static void dress(Entity body, TentCompany.Seen seen) {
        seen.looks().ifPresent(looks -> {
            body.getEntityData().assignValues(looks.data().packedItems());
            if (body instanceof LivingEntity living) {
                looks.gear().getSlots().forEach(worn -> living.setItemSlot(worn.getFirst(), worn.getSecond()));
            }
        });
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (COMPANIES.isEmpty() || mc.isPaused()) {
            return;
        }
        COMPANIES.values().removeIf(company -> {
            company.ghosts.values().forEach(Ghost::step);
            return ++company.silent > FORGOTTEN;
        });
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft.getInstance().execute(COMPANIES::clear);
    }

    /** Which way a sleeper's bed points. The bed is over there, so the renderer finds none in the viewer's own level. */
    private static @Nullable Direction bed(Entity body, TentView view) {
        BlockPos at = body instanceof LivingEntity living ? living.getSleepingPos().orElse(null) : null;
        if (at == null) {
            return null;
        }
        BlockPos in = at.subtract(view.min());
        return in.getX() >= 0 && in.getY() >= 0 && in.getZ() >= 0 && in.getX() < view.sizeX() && in.getY() < view.sizeY()
                && in.getZ() < view.sizeZ()
                ? view.stateAt(in.getX(), in.getY(), in.getZ()).getOptionalValue(BedBlock.FACING).orElse(null) : null;
    }

    /** The chests, signs and the like in {@code view}, to be drawn by their own renderers. */
    static List<BlockEntity> fittings(TentView view) {
        Minecraft mc = Minecraft.getInstance();
        List<BlockEntity> found = new ArrayList<>();
        if (mc.level == null) {
            return found;
        }
        for (int y = 0; y < view.sizeY(); y++) {
            for (int z = 0; z < view.sizeZ(); z++) {
                for (int x = 0; x < view.sizeX(); x++) {
                    BlockState state = view.stateAt(x, y, z);
                    if (!state.hasBlockEntity() || !(state.getBlock() instanceof EntityBlock block)) {
                        continue;
                    }
                    BlockEntity fitting = block.newBlockEntity(view.min().offset(x, y, z), state);
                    if (fitting == null || mc.getBlockEntityRenderDispatcher().getRenderer(fitting) == null) {
                        continue;
                    }
                    fitting.setLevel(mc.level);
                    CompoundTag tag = view.fittings().get(view.index(x, y, z));
                    if (tag != null) {
                        fitting.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, mc.level.registryAccess(), tag));
                    }
                    found.add(fitting);
                }
            }
        }
        return found;
    }

    /**
     * Draws them into the picture of the far side.
     *
     * @param turn from the far side's directions to the screen
     * @param far  the viewer's eye, carried over
     */
    static void draw(Minecraft mc, TentViews.Sight sight, TentView view, RenderTarget picture, Matrix4f turn, Vec3 far,
                     CameraRenderState eye, float partial) {
        Company company = COMPANIES.get(new Door(view.dimension(), view.passage().here()));
        List<Ghost> ghosts = company == null || company.silent > SILENT ? List.of() : List.copyOf(company.ghosts.values());
        if (ghosts.isEmpty() && sight.fittings.isEmpty()) {
            return;
        }
        TentPassage passage = view.passage();
        CameraRenderState camera = new CameraRenderState();
        camera.initialized = true;
        camera.pos = far;
        camera.entityPos = far;
        camera.blockPos = BlockPos.containing(far);
        camera.orientation = new Quaternionf().rotateY((float) Math.toRadians(-90.0 * passage.quarterTurns())).mul(eye.orientation);
        TentCountry country = new TentCountry(view);
        SubmitNodeStorage nodes = mc.gameRenderer.getFeatureRenderDispatcher().getSubmitNodeStorage();
        for (Ghost ghost : ghosts) {
            if (ghost.body.level() == mc.level && !BROKEN.contains(ghost.body.getType())) {
                attempt(ghost.body.getType(), () -> {
                    EntityRenderState state = mc.getEntityRenderDispatcher().extractEntity(ghost.body, partial);
                    state.lightCoords = light(country, BlockPos.containing(ghost.body.getEyePosition(partial)));
                    state.nameTag = null;
                    state.outlineColor = 0;
                    state.shadowPieces.clear();
                    if (state instanceof LivingEntityRenderState lying) {
                        lying.bedOrientation = bed(ghost.body, view);
                    }
                    mc.getEntityRenderDispatcher().submit(state, camera, state.x - far.x, state.y - far.y, state.z - far.z,
                            new PoseStack(), nodes);
                });
            }
        }
        for (BlockEntity fitting : sight.fittings) {
            if (!BROKEN.contains(fitting.getType())) {
                attempt(fitting.getType(), () -> submit(mc, fitting, country, far, camera, partial, nodes));
            }
        }
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(turn);
        RenderSystem.outputColorTextureOverride = picture.getColorTextureView();
        RenderSystem.outputDepthTextureOverride = picture.getDepthTextureView();
        try {
            mc.gameRenderer.getLighting().setupFor(Lighting.Entry.LEVEL);
            mc.gameRenderer.getFeatureRenderDispatcher().renderAllFeatures();
            mc.renderBuffers().bufferSource().endBatch();
        } finally {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            stack.popMatrix();
        }
    }

    private static <E extends BlockEntity> void submit(Minecraft mc, E fitting, TentCountry country, Vec3 far, CameraRenderState camera,
                                                       float partial, SubmitNodeStorage nodes) {
        BlockEntityRenderer<E, BlockEntityRenderState> renderer = mc.getBlockEntityRenderDispatcher().getRenderer(fitting);
        if (renderer == null) {
            return;
        }
        BlockEntityRenderState state = renderer.createRenderState();
        renderer.extractRenderState(fitting, state, partial, far, null);
        BlockPos pos = fitting.getBlockPos();
        state.lightCoords = light(country, pos);
        PoseStack pose = new PoseStack();
        pose.translate(pos.getX() - far.x, pos.getY() - far.y, pos.getZ() - far.z);
        renderer.submit(state, pose, nodes, camera);
    }

    private static int light(TentCountry country, BlockPos at) {
        return LightTexture.pack(country.getBrightness(LightLayer.BLOCK, at), 0);
    }

    /** A renderer that needs more of a level than there is here must not take the game down with it. */
    private static void attempt(Object kind, Runnable draw) {
        try {
            draw.run();
        } catch (RuntimeException e) {
            BROKEN.add(kind);
            LOGGER.error("Not shown through tent entrances from now on: {}", kind, e);
        }
    }
}
