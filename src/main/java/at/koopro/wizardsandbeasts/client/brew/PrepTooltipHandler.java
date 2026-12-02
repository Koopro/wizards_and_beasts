package at.koopro.wizardsandbeasts.client.brew;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.prep.PrepToolItem;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Says how an ingredient was prepared: "Powdered · fine work". Vanilla items (an oxeye daisy chopped for the
 * Shrinking Solution) carry the same component and get the same line, though their icon does not change.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class PrepTooltipHandler {

    private PrepTooltipHandler() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        PrepForm form = PrepStacks.form(stack);
        if (form == PrepForm.RAW) return;
        Component formName = Component.translatable("item.wizards_and_beasts.prep.form." + form.getSerializedName());
        int q = PrepStacks.quality(stack);
        Component line = q < 0 ? formName
                : Component.translatable("item.wizards_and_beasts.prep.tooltip", formName,
                Component.translatable("item.wizards_and_beasts.prep.grade." + PrepToolItem.grade(q)));
        event.getToolTip().add(Math.min(1, event.getToolTip().size()), line.copy().withStyle(ChatFormatting.GRAY));
    }
}
