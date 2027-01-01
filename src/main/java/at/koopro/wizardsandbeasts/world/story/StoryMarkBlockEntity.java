package at.koopro.wizardsandbeasts.world.story;

import at.koopro.wizardsandbeasts.artefact.portrait.PortraitMind;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a {@link StoryMarkBlock} is. {@code story} names the text ({@code story.wizards_and_beasts.<story>.<n>}), the
 * {@link OldTrace} or the painting, depending on the {@link Kind}.
 */
@NullMarked
public final class StoryMarkBlockEntity extends BlockEntity {

    public enum Kind implements StringRepresentable {
        /** Invisible ink: Aparecium shows it for a while. */
        WRITING("writing"),
        /** Cut or chalked, there for anybody to read. */
        CARVING("carving"),
        /** What somebody did here once: Appare Vestigium shows it again. */
        TRACE("trace"),
        /** Hangs a portrait with a password, once, and is gone. A template cannot hold a turned painting itself. */
        PORTRAIT("portrait"),
        /** Something has moved into the cupboard under this mark. */
        BOGGART("boggart"),
        /** The sign at the Potters' gate. */
        MEMORIAL("memorial");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String id;

        Kind(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    private static final int LOOK_TICKS = 20;
    private static final double RATTLE_RANGE = 7.0;

    private Kind kind = Kind.CARVING;
    private String story = "";
    private String word = "";
    /** Who wrote on the memorial, oldest first. */
    private List<String> names = List.of();

    /** Client only: since when the renderer has seen it shown, or gone. */
    public long changedAt = Long.MIN_VALUE;
    public boolean wasShown;

    public StoryMarkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STORY_MARK.get(), pos, state);
    }

    public Kind kind() {
        return kind;
    }

    public String story() {
        return story;
    }

    public List<String> names() {
        return names;
    }

    /** For tests: what a template would have stored. */
    public void become(Kind kind, String story, String word) {
        this.kind = kind;
        this.story = story;
        this.word = word;
        setChanged();
    }

    public void addName(String name) {
        List<String> next = new ArrayList<>(names);
        next.add(name);
        while (next.size() > Memorial.MOST_NAMES) {
            next.removeFirst();
        }
        names = List.copyOf(next);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void tick(ServerLevel level, BlockState state) {
        switch (kind) {
            case PORTRAIT -> hang(level, state);
            case BOGGART -> {
                if ((level.getGameTime() + worldPosition.asLong()) % 70 == 0) {
                    rattle(level);
                }
            }
            case MEMORIAL -> {
                if (level.getGameTime() % LOOK_TICKS == 0) {
                    Memorial.look(level, worldPosition, state);
                }
            }
            default -> { }
        }
    }

    private void hang(ServerLevel level, BlockState state) {
        var key = ResourceKey.create(Registries.PAINTING_VARIANT, Identifier.parse(story));
        level.removeBlock(worldPosition, false);
        level.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT).get(key).ifPresent(variant -> {
            Painting painting = new Painting(level, worldPosition, state.getValue(StoryMarkBlock.FACING), variant);
            if (!painting.survives()) {
                return;
            }
            if (!word.isEmpty()) {
                // Nobody in this world set it, so nobody in this world may change it.
                painting.setData(ModAttachments.PORTRAIT_MIND.get(),
                        PortraitMind.EMPTY.guarding(Optional.of(new PortraitMind.Watchword(word, Util.NIL_UUID))));
            }
            level.addFreshEntity(painting);
        });
    }

    private void rattle(ServerLevel level) {
        Vec3 at = Vec3.atCenterOf(worldPosition.below());
        Player near = level.getNearestPlayer(at.x, at.y, at.z, RATTLE_RANGE, EntitySelector.NO_SPECTATORS);
        if (near == null) {
            return;
        }
        level.playSound(null, worldPosition.below(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.35f,
                0.6f + level.getRandom().nextFloat() * 0.2f);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.WHITE_ASH, at.x, at.y + 0.6, at.z, 8, 0.35, 0.2, 0.35, 0.0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("kind", Kind.CODEC, kind);
        output.putString("story", story);
        if (!word.isEmpty()) {
            output.putString("word", word);
        }
        if (!names.isEmpty()) {
            output.store("names", Codec.STRING.listOf(), names);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        kind = input.read("kind", Kind.CODEC).orElse(Kind.CARVING);
        story = input.getStringOr("story", "");
        word = input.getStringOr("word", "");
        names = input.read("names", Codec.STRING.listOf()).orElse(List.of());
    }

    /** What a client may know: never a portrait's password, and not that there is a Boggart or a trace. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (kind == Kind.WRITING || kind == Kind.CARVING || kind == Kind.MEMORIAL) {
            tag = saveCustomOnly(registries);
            tag.remove("word");
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
