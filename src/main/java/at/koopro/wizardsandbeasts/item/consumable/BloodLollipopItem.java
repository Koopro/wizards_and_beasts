package at.koopro.wizardsandbeasts.item.consumable;

import at.koopro.wizardsandbeasts.heritage.vampire.VampireBloodAPI;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/**
 * A blood-flavoured lollipop, from Honeydukes' shelf of unusual tastes: "for vampires, I expect" (PoA ch. 10). It gives a
 * vampire a very little blood, far less than a bite. Anybody else gets the taste.
 */
@NullMarked
public class BloodLollipopItem extends ConsumedItem {

    /** Blood a vampire takes from one: a sweet, not a meal. */
    public static final float BLOOD = 2.0f;
    private static final int EAT_TICKS = 24;
    private static final int COOLDOWN_TICKS = 20;
    private static final int NAUSEA_TICKS = 80;

    public BloodLollipopItem(Properties properties) {
        super(properties, EAT_TICKS, ItemUseAnimation.EAT);
    }

    @Override
    protected void onConsumed(ItemStack stack, Level level, Player player) {
        if (player instanceof ServerPlayer served && VampireBloodAPI.drinksBlood(served)) {
            VampireBloodAPI.addBlood(served, BLOOD);
        } else {
            player.getFoodData().eat(1, 0.1f);
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, NAUSEA_TICKS, 0, false, false, true));
        }
        stack.consume(1, player);
        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.blood_lollipop.vampire")
                .withStyle(ChatFormatting.DARK_RED));
        tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.blood_lollipop.other")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
