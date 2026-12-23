package at.koopro.wizardsandbeasts.item.consumable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/**
 * Ice cream from Florean Fortescue's. A sweet, quickly eaten, that can always be eaten; and somebody on fire who bites
 * into one is put out.
 */
@NullMarked
public class IceCreamItem extends ConsumedItem {

    private static final int EAT_TICKS = 24;

    private final int nutrition;
    private final float saturation;

    public IceCreamItem(Properties properties, int nutrition, float saturation) {
        super(properties, EAT_TICKS, ItemUseAnimation.EAT);
        this.nutrition = nutrition;
        this.saturation = saturation;
    }

    @Override
    protected void onConsumed(ItemStack stack, Level level, Player player) {
        player.getFoodData().eat(nutrition, saturation);
        if (player.isOnFire()) {
            player.clearFire();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.4f, 1.6f);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.ice_cream.cools")
                .withStyle(ChatFormatting.GRAY));
    }
}
