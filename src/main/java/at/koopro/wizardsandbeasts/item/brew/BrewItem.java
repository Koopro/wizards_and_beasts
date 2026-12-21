package at.koopro.wizardsandbeasts.item.brew;

import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.BrewNaming;
import at.koopro.wizardsandbeasts.brew.BrewQuality;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffectContext;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffectEntry;
import at.koopro.wizardsandbeasts.item.consumable.ConsumedItem;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * The single, generic potion item produced by the brewing pillar. The
 * specific brew it carries is stored in the {@link ModDataComponents#BREW_ID}
 * data component as a fully-qualified {@link Brew} id; consumption resolves
 * the brew, scales effect durations by the quality its brewer put in the bottle
 * (via {@link BrewQuality}), and applies them.
 *
 * <p>Why one item instead of one item per brew: the registry of brewable
 * potions is dynamic (datapack-driven) so we can't know the full set at
 * registry-build time. Anchoring on a single item keeps recipes, models,
 * and creative-tab listing simple, and matches how vanilla potions work.
 */
public class BrewItem extends ConsumedItem {

    public BrewItem(Properties properties) {
        super(properties, 32, ItemUseAnimation.DRINK);
    }

    /**
     * The bottle is named for what is in it, not for the item it is.
     *
     * <p>Without this every potion in the game read "Brew" — fourteen distinct brews, one name, even
     * though each one has carried a {@code displayName} key since the pillar was written. The key comes
     * from {@link BrewNaming} rather than from the {@link Brew} itself because this runs on both sides
     * and the catalogue is datapack content the client only knows about through a packet; see that
     * class for why the derivation is the safe read.
     *
     * <p>An unbottled stack keeps the generic item name, and a brew with no lang entry falls back to a
     * readable form of its own id — a raw translation key sitting in the hotbar looks like a crash.
     */
    @Override
    public Component getName(ItemStack stack) {
        String brewId = stack.get(ModDataComponents.BREW_ID.get());
        if (brewId == null || brewId.isBlank()) {
            return super.getName(stack);
        }
        return Component.translatableWithFallback(BrewNaming.nameKey(brewId), prettify(brewId));
    }

    /** The flavour line, when the brew has one. */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        String brewId = stack.get(ModDataComponents.BREW_ID.get());
        if (brewId == null || brewId.isBlank()) {
            return;
        }
        // Language is common, not client-only, so the check costs nothing and needs no side guard.
        // Asking first is what keeps a datapack brew with no description from showing a blank line.
        String descKey = BrewNaming.descKey(brewId);
        if (Language.getInstance().has(descKey)) {
            tooltipAdder.accept(Component.translatable(descKey)
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.is(brewId)) {
            at.koopro.wizardsandbeasts.brew.polyjuice.PolyjuiceSample sample =
                    at.koopro.wizardsandbeasts.brew.polyjuice.PolyjuiceSample.read(stack);
            tooltipAdder.accept((sample.isPresent()
                    ? Component.translatable("brew.wizards_and_beasts.amortentia.aimed", sample.name())
                    : Component.translatable("brew.wizards_and_beasts.amortentia.unaimed"))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        Integer quality = stack.get(ModDataComponents.BREW_QUALITY.get());
        if (quality != null) {
            int q = BrewQuality.of(stack);
            String band = q >= 120 ? "fine" : q >= 105 ? "good" : q >= BrewQuality.PLAIN ? "sound" : "thin";
            tooltipAdder.accept(Component.translatable("brew.wizards_and_beasts.quality." + band, q)
                    .withStyle(q >= 105 ? ChatFormatting.GOLD : q >= BrewQuality.PLAIN ? ChatFormatting.GRAY
                            : ChatFormatting.DARK_GRAY));
        }
    }

    /** {@code wizards_and_beasts:felix_felicis} → {@code Felix Felicis}. Last resort only. */
    private static String prettify(String brewId) {
        String path = brewId.substring(brewId.indexOf(':') + 1);
        StringBuilder out = new StringBuilder(path.length());
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.isEmpty() ? path : out.toString();
    }

    /** Amortentia is sniffed, not only drunk (C1): use it while sneaking to smell what draws you. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()
                && at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.is(stack.get(ModDataComponents.BREW_ID.get()))) {
            if (player instanceof ServerPlayer sniffer) {
                at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.sniff(sniffer);
            }
            return InteractionResult.SUCCESS;
        }
        return super.use(level, player, hand);
    }

    /** Convenience: build a stack of a specific brew. */
    public static ItemStack of(Brew brew) {
        ItemStack stack = new ItemStack(at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry.BREW.get());
        stack.set(ModDataComponents.BREW_ID.get(), brew.id());
        return stack;
    }

    /** The brew whose bottle takes a hair from the person it is pressed against. */
    public static final String POLYJUICE = "wizards_and_beasts:polyjuice_potion";
    /** The brew that is poured over a petrified person rather than drunk by them. */
    public static final String MANDRAKE_RESTORATION = "wizards_and_beasts:mandrake_restoration_draught";

    /**
     * Two brews are used on another person. A Polyjuice bottle pressed to someone takes one of their hairs (a
     * bottle of a stack is split off for it); a Mandrake Restorative Draught is poured over someone petrified, who
     * cannot lift a bottle themselves. Both answer on the client too, so the click is not also taken as a drink.
     */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        String brewId = stack.get(ModDataComponents.BREW_ID.get());
        boolean amortentia = at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.is(brewId);
        if (!(target instanceof Player other) || other == player
                || !(POLYJUICE.equals(brewId) || MANDRAKE_RESTORATION.equals(brewId) || amortentia)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer user && other instanceof ServerPlayer patient) {
            if (POLYJUICE.equals(brewId) || amortentia) {
                // Amortentia is aimed the same way (C1): a hair of the one it is meant for.
                takeHair(stack, user, patient, amortentia ? "brew.wizards_and_beasts.amortentia.took_hair"
                        : "brew.wizards_and_beasts.polyjuice.took_hair");
            } else {
                pourOver(stack, user, patient);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void takeHair(ItemStack stack, ServerPlayer user, ServerPlayer target, String tookKey) {
        if (at.koopro.wizardsandbeasts.brew.polyjuice.PolyjuiceSample.read(stack).isPresent()) {
            user.displayClientMessage(Component.translatable("brew.wizards_and_beasts.polyjuice.has_hair"), true);
            return;
        }
        ItemStack bottle = stack.getCount() > 1 ? stack.split(1) : stack;
        at.koopro.wizardsandbeasts.brew.polyjuice.PolyjuiceSample.write(bottle, target.getUUID(), target.getName().getString());
        if (bottle != stack) {
            at.koopro.wizardsandbeasts.util.InventoryHandover.giveOrDrop(user, bottle);
        }
        user.displayClientMessage(Component.translatable(tookKey, target.getDisplayName()), true);
        // Not who: a hair goes missing unnoticed, but not unfelt.
        target.displayClientMessage(Component.translatable("brew.wizards_and_beasts.polyjuice.hair_taken")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
        user.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.SHEEP_SHEAR, user.getSoundSource(), 0.4f, 1.6f);
        if (POLYJUICE.equals(bottle.get(ModDataComponents.BREW_ID.get()))) {
            froth(user, bottle);
        }
    }

    /**
     * The hair goes in, and the potion froths and turns (CS12). Shown at the bottle in the colour it turned, so the
     * taker sees what they got and anybody watching sees a bottle change colour. No name is shown: the colour is the
     * only clue to whose hair it is (owner 2026-12-05).
     */
    private static void froth(ServerPlayer user, ItemStack bottle) {
        if (!(user.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        int rgb = at.koopro.wizardsandbeasts.brew.polyjuice.PolyjuiceEssence.liquidColour(bottle, POLYJUICE, 0);
        net.minecraft.world.phys.Vec3 at = user.getEyePosition()
                .add(user.getLookAngle().scale(0.5)).subtract(0, 0.35, 0);
        level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFF000000 | rgb, 0.8f),
                at.x, at.y, at.z, 12, 0.08, 0.08, 0.08, 0.01);
        level.playSound(null, user.getX(), user.getY(), user.getZ(),
                SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, user.getSoundSource(), 0.6f, 1.2f);
    }

    private static void pourOver(ItemStack stack, ServerPlayer user, ServerPlayer target) {
        if (!at.koopro.wizardsandbeasts.spell.petrify.PetrifyServerLogic.isPetrified(target)) {
            user.displayClientMessage(Component.translatable("brew.wizards_and_beasts.restoration.not_petrified",
                    target.getDisplayName()), true);
            return;
        }
        if (!at.koopro.wizardsandbeasts.brew.tuning.BrewTuning.enabled(MANDRAKE_RESTORATION)) {
            user.displayClientMessage(Component.translatable("brew.wizards_and_beasts.brew_disabled"), true);
            return;
        }
        at.koopro.wizardsandbeasts.spell.petrify.PetrifyServerLogic.cure((net.minecraft.server.level.ServerLevel)
                target.level(), target);
        if (!user.getAbilities().instabuild) {
            stack.shrink(1);
            at.koopro.wizardsandbeasts.util.InventoryHandover.giveOrDrop(user,
                    new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
        }
        user.displayClientMessage(Component.translatable("brew.wizards_and_beasts.restoration.restored",
                target.getDisplayName()), true);
        target.displayClientMessage(Component.translatable("brew.wizards_and_beasts.restoration.restored_by",
                user.getDisplayName()), true);
        user.awardStat(Stats.ITEM_USED.get(stack.getItem()));
    }

    @Override
    protected void onConsumed(ItemStack stack, Level level, Player player) {
        String brewId = stack.get(ModDataComponents.BREW_ID.get());
        Brew brew = Brews.byId(brewId);
        if (brew == null) {
            player.displayClientMessage(
                    Component.translatable("brew.wizards_and_beasts.bottle_empty"), true);
            return;
        }
        // A brew an administrator disabled does nothing when drunk, and the bottle is kept: disabling a brew
        // withdraws it, it does not destroy what players already hold. Checked on the server's registry side.
        if (!level.isClientSide() && !at.koopro.wizardsandbeasts.brew.tuning.BrewTuning.enabled(brew.id())) {
            player.displayClientMessage(Component.translatable("brew.wizards_and_beasts.brew_disabled"), true);
            return;
        }

        // The bottle's quality, set by whoever brewed it: the drinker's own skill does not matter.
        float potency = BrewQuality.multiplier(stack);

        // Components, not the effect list. Every brew has at least one by the time it reaches here:
        // BrewDefinition wraps a legacy effects list in an apply_effects component at load, so this
        // single path covers both authored styles and there is no second application route to keep
        // in step.
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            // The stack goes through: a Polyjuice bottle is defined by whose hair is in it, which
            // is a property of this bottle and not of the brew every bottle shares.
            BrewEffectEntry.run(brew.components(),
                    BrewEffectContext.onDrink(brew, player, serverLevel, potency, stack));
            if (at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.is(brew.id())) {
                at.koopro.wizardsandbeasts.brew.amortentia.Amortentia.onDrunk(player, stack);
            }
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GENERIC_DRINK.value(), player.getSoundSource(), 1.0f, 1.0f);
        stack.consume(1, player);
        // The bottle comes back, as a vanilla potion's does.
        if (!level.isClientSide() && !player.getAbilities().instabuild) {
            at.koopro.wizardsandbeasts.util.InventoryHandover.giveOrDrop(player,
                    new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
        }
        player.getCooldowns().addCooldown(stack, 20);
        if (player instanceof ServerPlayer sp) {
            sp.awardStat(Stats.ITEM_USED.get(this));
        }
    }
}
