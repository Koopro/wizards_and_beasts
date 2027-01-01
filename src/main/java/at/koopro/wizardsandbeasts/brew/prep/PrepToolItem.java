package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * The potion knife, the mortar and pestle and the silver dagger: hold the tool, the ingredient in the other hand, and
 * hold use. Let go in the beat ({@link PrepBeat}) and one of the ingredient comes back prepared.
 *
 * <p>A plain use makes the rule's first form, a sneaking use its second (ginger sliced or chopped, PS8/GF27). The
 * window opens with a soft tick, so the beat can be heard as well as felt. Nothing is consumed by a use let go too
 * early, and an ingredient that is already prepared is refused.
 *
 * <p>Event or mixin: neither. Item use is the item's own behaviour.
 */
@NullMarked
public class PrepToolItem extends Item {

    private static final int USE_TICKS = 72_000;
    private static final String KEY = "item.wizards_and_beasts.prep.";

    private final PrepTool tool;

    public PrepToolItem(PrepTool tool, Properties properties) {
        super(properties);
        this.tool = tool;
    }

    public PrepTool tool() {
        return tool;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack ingredient = player.getOffhandItem();
        if (ingredient.isEmpty()) {
            if (!level.isClientSide()) {
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "hold_ingredient").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            Optional<Component> refusal = refusal(ingredient, player.isShiftKeyDown());
            if (refusal.isPresent()) {
                PlayerFeedback.actionBar(player, refusal.get().copy().withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /** Why this tool cannot work on {@code ingredient}, or empty when it can. */
    private Optional<Component> refusal(ItemStack ingredient, boolean sneaking) {
        if (PrepStacks.form(ingredient) != PrepForm.RAW) {
            return Optional.of(Component.translatable(KEY + "already",
                    Component.translatable(KEY + "form." + PrepStacks.form(ingredient).getSerializedName())));
        }
        PrepRule rule = PrepRules.of(BuiltInRegistries.ITEM.getKey(ingredient.getItem()));
        if (rule == null || rule.formFor(tool, sneaking).isEmpty()) {
            return Optional.of(Component.translatable(KEY + "wont_take." + tool.getSerializedName(),
                    ingredient.getHoverName()));
        }
        return Optional.empty();
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return;
        int held = USE_TICKS - remainingTicks;
        if (held == tool.windowLo()) {
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.6f, 1.6f);
        }
        if (held % 2 == 0 && held <= tool.windowHi() + 10) {
            PlayerFeedback.actionBar(player, beatBar(held));
        }
    }

    /** A strip of marks: filled up to now, the good window in gold. */
    private Component beatBar(int held) {
        StringBuilder done = new StringBuilder();
        StringBuilder window = new StringBuilder();
        StringBuilder rest = new StringBuilder();
        int end = tool.windowHi() + 8;
        for (int t = 0; t <= end; t += 2) {
            boolean in = t >= tool.windowLo() && t <= tool.windowHi();
            if (t <= held) done.append(in ? '▮' : '▮');
            else if (in) window.append('▯');
            else rest.append('▯');
        }
        boolean inside = held >= tool.windowLo() && held <= tool.windowHi();
        return Component.literal(done.toString()).withStyle(inside ? ChatFormatting.GOLD : ChatFormatting.WHITE)
                .append(Component.literal(window.toString()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(rest.toString()).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return false;
        int held = getUseDuration(stack, entity) - timeLeft;
        ItemStack ingredient = player.getOffhandItem();
        if (ingredient.isEmpty() || refusal(ingredient, player.isShiftKeyDown()).isPresent()) return false;
        PrepRule rule = PrepRules.of(BuiltInRegistries.ITEM.getKey(ingredient.getItem()));
        if (rule == null) return false;
        PrepForm form = rule.formFor(tool, player.isShiftKeyDown()).orElseThrow();
        int quality = PrepBeat.quality(tool, held, form);
        if (quality < 0) {
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "too_quick").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ItemStack prepared = PrepStacks.prepared(ingredient, form, quality);
        if (!player.getAbilities().instabuild) ingredient.shrink(1);
        // Handing it over empties the stack, and an empty stack is called Air.
        Component name = prepared.getHoverName();
        InventoryHandover.giveOrDrop(player, prepared);
        level.playSound(null, player.blockPosition(), sound(), SoundSource.PLAYERS, 0.8f,
                tool == PrepTool.DAGGER ? 1.4f : 1.0f);
        PlayerFeedback.actionBar(player, Component.translatable(KEY + "done",
                Component.translatable(KEY + "form." + form.getSerializedName()), name,
                Component.translatable(KEY + "grade." + grade(quality))).withStyle(ChatFormatting.GRAY));
        return true;
    }

    private SoundEvent sound() {
        return switch (tool) {
            case KNIFE, DAGGER -> SoundEvents.PUMPKIN_CARVE;
            case MORTAR -> SoundEvents.GRINDSTONE_USE;
        };
    }

    /** A word for a quality: fine, fair, rough. */
    public static String grade(int quality) {
        if (quality >= 80) return "fine";
        if (quality >= 50) return "fair";
        return "rough";
    }
}
