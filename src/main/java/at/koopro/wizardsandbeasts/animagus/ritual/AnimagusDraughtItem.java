package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.item.consumable.ConsumedItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/**
 * The mouthful the storm leaves in the phial. Drunk with the wand to the heart (wand in the other hand). Bound to the
 * one whose leaf and hair are in it: nobody brews it for someone else (PP via FW "Animagus potion").
 */
@NullMarked
public class AnimagusDraughtItem extends ConsumedItem {

    private static final int DRINK_TICKS = 40;

    private final boolean murky;

    public AnimagusDraughtItem(Properties properties, boolean murky) {
        super(properties, DRINK_TICKS, ItemUseAnimation.DRINK);
        this.murky = murky;
    }

    public boolean murky() {
        return murky;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp
                && !AnimagusRitualService.mayDrink(sp, player.getItemInHand(hand), hand)) {
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    protected void onConsumed(ItemStack stack, Level level, Player player) {
        if (player instanceof ServerPlayer sp) {
            AnimagusRitualService.drink(sp, stack, murky);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable(murky
                        ? "item.wizards_and_beasts.murky_animagus_draught.hint"
                        : "item.wizards_and_beasts.animagus_draught.hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
