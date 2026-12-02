package at.koopro.wizardsandbeasts.client.brew;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;

import java.util.EnumMap;
import java.util.Map;

/**
 * One rig, one sheet per metal.
 *
 * <p>Every cauldron shares a single {@code BlockEntityType} — deliberate, and documented where it is registered: one
 * type means a recipe or a tooltip can ask "is this a cauldron" without enumerating metals. That leaves the renderer
 * with one geometry and a sheet per {@link CauldronMetal} to choose between, so the choice moves here.
 *
 * <p>It reads the block straight off {@link BlockEntityRenderState#blockState}, a public field vanilla fills for every
 * block entity render state. No data ticket, no extra sync: the block a cauldron is has been known to the client since
 * the chunk loaded.
 */
public class CauldronGeoModel extends DefaultedBlockGeoModel<CauldronBlockEntity> {

    private static final Map<CauldronMetal, Identifier> SHEETS = new EnumMap<>(CauldronMetal.class);

    static {
        for (CauldronMetal metal : CauldronMetal.values()) {
            // Copper's sheet predates the metal enum and kept the block's own name.
            String name = metal == CauldronMetal.COPPER ? "wizarding_copper" : metal.getSerializedName();
            SHEETS.put(metal, Identifier.fromNamespaceAndPath(
                    WizardsAndBeastsMod.MODID, "textures/block/wizarding_cauldron_" + name + ".png"));
        }
    }

    public CauldronGeoModel() {
        super(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wizarding_cauldron"));
    }

    /**
     * Pewter is the fallback, not an arbitrary default: it is the student cauldron, the one a player meets first, so
     * an unrecognised block renders as the humblest pot rather than as brass.
     */
    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        if (renderState instanceof BlockEntityRenderState blockState
                && blockState.blockState.getBlock() instanceof WizardingCauldronBlock pot) {
            return SHEETS.get(pot.metal());
        }
        return SHEETS.get(CauldronMetal.PEWTER);
    }
}
