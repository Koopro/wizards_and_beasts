package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Who can be seen through a tent's entrance. The game tells a client nothing about creatures in another dimension, so
 * this does, for the few that stand on the far side of a doorway.
 *
 * @param dimension where the viewer is
 * @param door      the viewer's side of the doorway, {@link TentPassage#here()}
 */
@NullMarked
public record TentCompany(ResourceKey<Level> dimension, Vec3 door, List<Seen> seen) implements CustomPacketPayload {

    public static final Type<TentCompany> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "tent_company"));
    /** No more than this many are shown in one entrance. */
    static final int MOST = 24;

    /** What someone looks like, in the game's own packets. */
    public record Looks(ClientboundSetEntityDataPacket data, ClientboundSetEquipmentPacket gear) {
        static final StreamCodec<RegistryFriendlyByteBuf, Looks> STREAM_CODEC = StreamCodec.composite(
                ClientboundSetEntityDataPacket.STREAM_CODEC, Looks::data,
                ClientboundSetEquipmentPacket.STREAM_CODEC, Looks::gear, Looks::new);
    }

    /** @param looks only when they are new to the viewer */
    public record Seen(UUID id, EntityType<?> type, Vec3 at, float yaw, float body, float head, float pitch, Optional<Looks> looks) {

        private static final StreamCodec<RegistryFriendlyByteBuf, EntityType<?>> KIND = ByteBufCodecs.registry(Registries.ENTITY_TYPE);

        static final StreamCodec<RegistryFriendlyByteBuf, Seen> STREAM_CODEC = StreamCodec.of(
                (buf, seen) -> {
                    UUIDUtil.STREAM_CODEC.encode(buf, seen.id);
                    KIND.encode(buf, seen.type);
                    Vec3.STREAM_CODEC.encode(buf, seen.at);
                    buf.writeFloat(seen.yaw);
                    buf.writeFloat(seen.body);
                    buf.writeFloat(seen.head);
                    buf.writeFloat(seen.pitch);
                    buf.writeBoolean(seen.looks.isPresent());
                    seen.looks.ifPresent(looks -> Looks.STREAM_CODEC.encode(buf, looks));
                },
                buf -> new Seen(UUIDUtil.STREAM_CODEC.decode(buf), KIND.decode(buf), Vec3.STREAM_CODEC.decode(buf),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readBoolean() ? Optional.of(Looks.STREAM_CODEC.decode(buf)) : Optional.empty()));

        public static boolean canShow(Entity entity) {
            return entity.isAlive() && !entity.isSpectator() && (entity instanceof LivingEntity || entity instanceof ItemEntity);
        }

        public static Seen of(Entity entity) {
            List<SynchedEntityData.DataValue<?>> data = entity.getEntityData().getNonDefaultValues();
            List<Pair<EquipmentSlot, ItemStack>> gear = new ArrayList<>();
            for (EquipmentSlot slot : EquipmentSlot.VALUES) {
                ItemStack worn = entity instanceof LivingEntity living ? living.getItemBySlot(slot).copy() : ItemStack.EMPTY;
                gear.add(Pair.of(slot, worn));
            }
            float body = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
            return new Seen(entity.getUUID(), entity.getType(), entity.position(), entity.getYRot(), body, entity.getYHeadRot(),
                    entity.getXRot(), Optional.of(new Looks(new ClientboundSetEntityDataPacket(0, data == null ? List.of() : data),
                            new ClientboundSetEquipmentPacket(0, gear))));
        }

        public Seen withoutLooks() {
            return new Seen(id, type, at, yaw, body, head, pitch, Optional.empty());
        }

        /** Equal for looks that need not be sent again. */
        public int looksPrint() {
            int hash = 0;
            if (looks.isPresent()) {
                for (SynchedEntityData.DataValue<?> value : looks.get().data().packedItems()) {
                    hash = hash * 31 + value.id();
                    hash = hash * 31 + (value.value() instanceof ItemStack stack ? print(stack) : Objects.hashCode(value.value()));
                }
                for (Pair<EquipmentSlot, ItemStack> worn : looks.get().gear().getSlots()) {
                    hash = hash * 31 + print(worn.getSecond());
                }
            }
            return hash;
        }

        private static int print(ItemStack stack) {
            return ItemStack.hashItemAndComponents(stack) * 31 + stack.getCount();
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TentCompany> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), TentCompany::dimension,
            Vec3.STREAM_CODEC, TentCompany::door,
            Seen.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), TentCompany::seen,
            TentCompany::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
