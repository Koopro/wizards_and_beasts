package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.tree.HangingLeavesDecorator;
import at.koopro.wizardsandbeasts.world.tree.SpreadingTrunkPlacer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The tree-building pieces vanilla does not ship, used by the wandwood {@code minecraft:tree}
 * configurations: a trunk placer that throws limbs in every direction, and the willow's hanging
 * curtains.
 */
public final class ModTreeParts {

    public static final DeferredRegister<TrunkPlacerType<?>> TRUNK_PLACERS =
            DeferredRegister.create(Registries.TRUNK_PLACER_TYPE, WizardsAndBeastsMod.MODID);

    public static final DeferredRegister<TreeDecoratorType<?>> TREE_DECORATORS =
            DeferredRegister.create(Registries.TREE_DECORATOR_TYPE, WizardsAndBeastsMod.MODID);

    public static final DeferredHolder<TrunkPlacerType<?>, TrunkPlacerType<SpreadingTrunkPlacer>> SPREADING_TRUNK =
            TRUNK_PLACERS.register("spreading_trunk_placer", () -> new TrunkPlacerType<>(SpreadingTrunkPlacer.CODEC));

    public static final DeferredHolder<TreeDecoratorType<?>, TreeDecoratorType<HangingLeavesDecorator>> HANGING_LEAVES =
            TREE_DECORATORS.register("hanging_leaves", () -> new TreeDecoratorType<>(HangingLeavesDecorator.CODEC));

    private ModTreeParts() {
    }
}
