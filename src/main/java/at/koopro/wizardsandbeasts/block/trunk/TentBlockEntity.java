package at.koopro.wizardsandbeasts.block.trunk;

import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.tent.TentRecord;
import at.koopro.wizardsandbeasts.tent.TentRegistryData;
import at.koopro.wizardsandbeasts.tent.TentService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * The tents' block entity. The canvas tent keeps the id of the room that belongs to it, which goes with it when it is
 * packed up; the grand tent is only to look at. One class backs both {@code tent_canvas} and
 * {@code tent_grand}, each under its own {@link BlockEntityType}; which model renders is decided entirely by
 * which {@code DefaultedBlockGeoModel} identifier the renderer factory for that type closes over
 * ({@code GeoRendererHelper.simpleBlock}), mirroring how the mod's simple GeckoLib entities already pick
 * their model — so this class carries no variant field.
 *
 * <p>Rotation needs no code here either: {@code GeoBlockRenderer} auto-detects
 * {@code BlockStateProperties.HORIZONTAL_FACING} (the same property {@link AbstractTentBlock} exposes as
 * {@link AbstractTentBlock#FACING}) and captures it into the render state itself.
 *
 * <p>The render-bounds inflation (the tent is 2-3 blocks across on a single-block hitbox) is NOT here —
 * {@code IBlockEntityRendererExtension.getRenderBoundingBox(T)} is a renderer-side default method, not a
 * {@link BlockEntity} one, in this NeoForge version. See {@code GeoRendererHelper.simpleBlock}.
 */
public final class TentBlockEntity extends BlockEntity implements GeoBlockEntity {

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);

    private @Nullable UUID tentId;
    /** False for a tent from before it had other blocks around it. */
    private boolean raised;
    private boolean leaveNothing;
    private boolean claimed;

    public TentBlockEntity(BlockEntityType<?> type, @NonNull BlockPos pos, @NonNull BlockState state) {
        super(type, pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, TentBlockEntity tent) {
        if (level instanceof ServerLevel server) {
            Direction facing = state.getValue(AbstractTentBlock.FACING);
            if (!tent.raised) {
                TentCanvasBlock.raise(server, pos, facing);
                tent.raised = true;
                tent.setChanged();
            }
            if (!tent.claimed) {
                tent.claim(server, pos);
            }
            TentService.tickTent(server, tent.tentId(), pos, facing);
        }
    }

    /** Two tents never share a room: a copy of a tent that still stands elsewhere gets one of its own. */
    private void claim(ServerLevel level, BlockPos pos) {
        claimed = true;
        TentRecord known = TentRegistryData.get(level).byId(tentId());
        if (known == null || known.pos().equals(pos) && known.dimension().equals(level.dimension())) {
            return;
        }
        ServerLevel there = level.getServer().getLevel(known.dimension());
        if (there != null && there.getBlockEntity(known.pos()) instanceof TentBlockEntity other && known.id().equals(other.tentId)) {
            tentId = UUID.randomUUID();
            setChanged();
        } else {
            // Whoever is still inside comes out here from now on.
            TentRegistryData.get(level).stands(known.id(), level, pos, getBlockState().getValue(AbstractTentBlock.FACING));
        }
    }

    public UUID tentId() {
        if (tentId == null) {
            tentId = UUID.randomUUID();
            setChanged();
        }
        return tentId;
    }

    /** Broken in creative: no tent to pick up. */
    void leaveNothing() {
        leaveNothing = true;
    }

    @Override
    public void preRemoveSideEffects(@NonNull BlockPos pos, @NonNull BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !leaveNothing && state.is(ModBlocks.TENT_CANVAS.get())) {
            ItemStack packed = new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
            packed.set(ModDataComponents.TENT_ID.get(), tentId());
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, packed);
        }
    }

    @Override
    protected void loadAdditional(@NonNull ValueInput input) {
        super.loadAdditional(input);
        tentId = input.read("Tent", UUIDUtil.CODEC).orElse(null);
        raised = input.getBooleanOr("Raised", false);
    }

    @Override
    protected void saveAdditional(@NonNull ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("Tent", UUIDUtil.CODEC, tentId);
        output.putBoolean("Raised", raised);
    }

    @Override
    protected void applyImplicitComponents(@NonNull DataComponentGetter components) {
        super.applyImplicitComponents(components);
        tentId = components.get(ModDataComponents.TENT_ID.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.@NonNull Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModDataComponents.TENT_ID.get(), tentId);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Only "idle" is wired. "flap_open" exists in the .animation.json so the rig supports flap
        // actuation later, but nothing here ever fires it (no trigger logic in this prompt, §4).
        String name = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(getType()).getPath();
        RawAnimation idle = RawAnimation.begin().thenLoop("animation." + name + ".idle");
        controllers.add(new AnimationController<>(name + "_idle", 5, state -> state.setAndContinue(idle)));
    }

    @Override
    public @NonNull AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }
}
