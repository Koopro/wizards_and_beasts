package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.form.def.FormRig;
import com.google.gson.JsonElement;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws a form whose body is a vanilla entity (a fox, a horse): Mojang's own model, its own animation, its own coats.
 *
 * <p>A client-only stand-in entity per player and coat is kept (never added to the level), moved onto the player each
 * frame, and drawn by its own vanilla renderer from a render state whose movement fields (walk cycle, body and head
 * yaw, pitch, hurt flash, light) are the player's. Coats are data components set on the stand-in through each
 * component's own codec, so no animal needs code here.
 */
@NullMarked
final class VanillaFormRenderer {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Entity> STAND_INS = new ConcurrentHashMap<>();

    private VanillaFormRenderer() {}

    static boolean render(UUID playerId, FormRig.VanillaBody body, String variant, LivingEntityRenderState player,
                          PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return false;
        }
        Entity standIn = standIn(level, playerId, body, variant);
        Player source = level.getPlayerByUUID(playerId);
        if (standIn == null || source == null) {
            return false;
        }
        follow(standIn, source);
        @SuppressWarnings("unchecked")
        EntityRenderer<Entity, EntityRenderState> renderer =
                (EntityRenderer<Entity, EntityRenderState>) mc.getEntityRenderDispatcher().getRenderer(standIn);
        EntityRenderState state = renderer.createRenderState(standIn, player.partialTick);
        state.lightCoords = player.lightCoords;
        // The stand-in is an animal, so senses that outline animals (a scent-tracking wolf's own nose) would paint it
        // as a flat glowing silhouette. It shows exactly what the player's body would: their outline, their
        // invisibility, nothing of its own.
        state.outlineColor = player.outlineColor;
        state.isInvisible = player.isInvisible;
        state.ageInTicks = player.ageInTicks;
        state.partialTick = player.partialTick;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = player.bodyRot;
            living.yRot = player.yRot;
            living.xRot = player.xRot;
            living.walkAnimationPos = player.walkAnimationPos;
            living.walkAnimationSpeed = player.walkAnimationSpeed;
            living.hasRedOverlay = player.hasRedOverlay;
            living.deathTime = player.deathTime;
            living.isInWater = player.isInWater;
        }
        renderer.submit(state, poseStack, collector, camera);
        return true;
    }

    private static void follow(Entity standIn, Player source) {
        standIn.setPos(source.position());
        standIn.xo = source.xo;
        standIn.yo = source.yo;
        standIn.zo = source.zo;
        standIn.setYRot(source.getYRot());
        standIn.setXRot(source.getXRot());
        standIn.setOnGround(source.onGround());
        standIn.tickCount = source.tickCount;
        if (standIn instanceof LivingEntity living) {
            living.yBodyRot = source.yBodyRot;
            living.yBodyRotO = source.yBodyRotO;
            living.yHeadRot = source.yHeadRot;
            living.yHeadRotO = source.yHeadRotO;
        }
    }

    private static @Nullable Entity standIn(ClientLevel level, UUID playerId, FormRig.VanillaBody body, String variant) {
        String key = playerId + "|" + body.entity() + "|" + variant;
        Entity existing = STAND_INS.get(key);
        if (existing != null && existing.level() == level) {
            return existing;
        }
        Entity made = create(level, body, variant);
        if (made != null) {
            STAND_INS.put(key, made);
        }
        return made;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable Entity create(ClientLevel level, FormRig.VanillaBody body, String variant) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(body.entity()).orElse(null);
        if (type == null) {
            LOGGER.warn("[Forms] vanilla body names an unknown entity {}", body.entity());
            return null;
        }
        Entity entity = type.create(level, EntitySpawnReason.LOAD);
        if (entity == null) {
            return null;
        }
        var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
        for (Map.Entry<Identifier, JsonElement> component : body.variants().getOrDefault(variant, Map.of()).entrySet()) {
            DataComponentType<?> componentType = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(component.getKey());
            if (componentType == null || componentType.codec() == null) {
                LOGGER.warn("[Forms] vanilla body {} names an unknown component {}", body.entity(), component.getKey());
                continue;
            }
            componentType.codec().parse(ops, component.getValue())
                    .resultOrPartial(err -> LOGGER.warn("[Forms] {} {}: {}", body.entity(), component.getKey(), err))
                    .ifPresent(value -> entity.setComponent((DataComponentType) componentType, value));
        }
        return entity;
    }

    /** Drop every stand-in (logout, level change). */
    static void clear() {
        STAND_INS.clear();
    }
}
