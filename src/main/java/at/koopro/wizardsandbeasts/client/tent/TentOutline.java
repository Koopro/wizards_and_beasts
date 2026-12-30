package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.jspecify.annotations.NullMarked;

/** No outline around a tent's blocks: it would be drawn over the view through the entrance, from the canvas behind it. */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class TentOutline {

    private TentOutline() {}

    @SubscribeEvent
    public static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        BlockState state = event.getBlockState();
        if (state.is(ModBlocks.TENT_PART.get()) || state.is(ModBlocks.TENT_CANVAS.get())) {
            event.setCanceled(true);
        }
    }
}
