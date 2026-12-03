package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.ability.AnimagusForms;
import at.koopro.wizardsandbeasts.ability.AnimagusTransformService;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.Stage;
import at.koopro.wizardsandbeasts.animagus.ritual.RitualPhialBlock.Contents;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Animagus ritual, step by step (CANON_ANIMAGUS.md §1; heritage remake P5a). Every touch of a ritual item or the
 * phial and every clock check lands here, and every restart goes through {@link #restart}.
 *
 * <p>Canon restarts: the leaf swallowed or taken out (eating or drinking anything, dying), a cloudy full-moon night.
 * Game-tier ones, named as such: the full moon passing with the leaf still in the mouth, daylight on the sealed
 * phial, the phial broken. A disturbed phial is not a restart (canon names no consequence): it brews murky.
 */
@NullMarked
public final class AnimagusRitualService {

    private static final String OWNER_KEY = "animagus_owner";

    private AnimagusRitualService() {}

    public static AnimagusRitual get(ServerPlayer player) {
        return player.getData(ModAttachments.ANIMAGUS_RITUAL.get());
    }

    public static void set(ServerPlayer player, AnimagusRitual ritual) {
        player.setData(ModAttachments.ANIMAGUS_RITUAL.get(), ritual);
    }

    /**
     * What the ritual reads of the sky: the overworld's clock and weather (vanilla weather is world-wide, and the moon
     * is the overworld's).
     */
    public record Sky(long now, boolean cloudy, boolean thundering) {
        public static Sky of(MinecraftServer server) {
            ServerLevel overworld = server.overworld();
            return new Sky(overworld.getDayTime(), overworld.isRaining(), overworld.isThundering());
        }
    }

    /**
     * GameTests share one world, so they cannot move its clock or weather without stepping on each other. A test
     * gives its own player a sky instead; nothing else writes here.
     */
    private static final Map<UUID, Sky> TEST_SKY = new java.util.concurrent.ConcurrentHashMap<>();

    public static void testSky(ServerPlayer player, @Nullable Sky sky) {
        if (sky == null) {
            TEST_SKY.remove(player.getUUID());
        } else {
            TEST_SKY.put(player.getUUID(), sky);
        }
    }

    static Sky sky(ServerPlayer player) {
        Sky sky = TEST_SKY.get(player.getUUID());
        return sky != null ? sky : Sky.of(player.level().getServer());
    }

    private static long now(ServerPlayer player) {
        return sky(player).now();
    }

    // ── step 1: the leaf ────────────────────────────────────────────────

    /** The leaf goes under the tongue. Returns whether it did (and the item is spent). */
    public static boolean tuckLeaf(ServerPlayer player) {
        if (!ModuleManager.isEnabled(Module.PLAYER_ABILITIES)) {
            say(player, "module_off");
            return false;
        }
        if (PlayerAbilityHelper.isAnimagusUnlocked(player)) {
            say(player, "already_animagus");
            return false;
        }
        if (!AnimagusTransformService.hasAnimagusSkill(player)) {
            say(player, "not_studied");
            return false;
        }
        AnimagusRitual ritual = get(player);
        switch (ritual.stage()) {
            case LEAF -> {
                say(player, "leaf_already");
                return false;
            }
            case BREWING, STORED, BREWED -> {
                say(player, "phial_waits");
                return false;
            }
            default -> { }
        }
        long now = now(player);
        if (!AnimagusRitualRules.fullMoonNight(now)) {
            say(player, "leaf_needs_full_moon");
            return false;
        }
        set(player, ritual.withLeaf(AnimagusRitualRules.day(now)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS,
                0.5f, 0.7f);
        PlayerFeedback.toast(player, NoticeKind.DISCOVERY,
                Component.translatable("animagus.wizards_and_beasts.ritual.leaf.title"),
                Component.translatable("animagus.wizards_and_beasts.ritual.leaf.body",
                        AnimagusRitualRules.LUNAR_DAYS));
        return true;
    }

    /** Anything eaten or drunk with the leaf in the mouth swallows it (canon: restart). */
    public static void ateOrDrank(ServerPlayer player) {
        if (get(player).stage() == Stage.LEAF) {
            restart(player, "swallowed");
        }
    }

    public static void died(ServerPlayer player) {
        if (get(player).stage() == Stage.LEAF) {
            restart(player, "died");
        }
    }

    // ── steps 2-3: the phial ────────────────────────────────────────────

    /** Crouch-use of a crystal phial on a block top: stands a ritual phial there. */
    public static boolean placePhial(ServerPlayer player, BlockPos clicked, Direction face, ItemStack phial) {
        if (face != Direction.UP || !phial.is(BrewIngredientRegistry.CRYSTAL_PHIAL.get())) {
            return false;
        }
        ServerLevel level = player.level();
        BlockPos at = clicked.above();
        BlockState state = RitualItems.RITUAL_PHIAL.get().defaultBlockState();
        if (!level.getBlockState(at).canBeReplaced() || !state.canSurvive(level, at)
                || !level.mayInteract(player, at)) {
            return false;
        }
        level.setBlockAndUpdate(at, state);
        level.playSound(null, at, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8f, 1.4f);
        phial.consume(1, player);
        return true;
    }

    public static boolean isRitualIngredient(ItemStack stack) {
        return stack.is(RitualItems.DEW_TEASPOON.get()) || stack.is(RitualItems.DEATHS_HEAD_CHRYSALIS.get());
    }

    /** Any touch of a ritual phial, empty-handed or with dew or chrysalis. */
    public static InteractionResult usePhial(ServerPlayer player, BlockPos pos, BlockState state, ItemStack stack) {
        GlobalPos here = GlobalPos.of(player.level().dimension(), pos);
        AnimagusRitual ritual = get(player);
        boolean mine = ritual.phial().map(here::equals).orElse(false);
        if (!mine) {
            @Nullable ServerPlayer owner = ownerOf(player.level().getServer(), here);
            if (owner != null) {
                disturbed(owner);
                say(player, "not_your_phial");
                return InteractionResult.SUCCESS;
            }
            if (state.getValue(RitualPhialBlock.CONTENTS) == Contents.EMPTY && ritual.stage() == Stage.LEAF
                    && stack.isEmpty()) {
                return seal(player, ritual, here);
            }
            say(player, ritual.stage() == Stage.LEAF ? "phial_hint_leaf" : "phial_empty");
            return InteractionResult.SUCCESS;
        }
        return switch (ritual.stage()) {
            case BREWING -> addIngredient(player, ritual, here, stack);
            case STORED -> {
                say(player, AnimagusRitualRules.heartbeat(ritual.recitals()) ? "stored_heartbeat" : "stored_wait");
                yield InteractionResult.SUCCESS;
            }
            case BREWED -> stack.isEmpty() ? pour(player, ritual, here) : InteractionResult.PASS;
            default -> InteractionResult.PASS;
        };
    }

    /** Step 2: the leaf into the phial, under the full moon's open sky. A cloudy night spends it. */
    private static InteractionResult seal(ServerPlayer player, AnimagusRitual ritual, GlobalPos here) {
        long now = now(player);
        if (!AnimagusRitualRules.leafReady(ritual.leafDay(), now)) {
            player.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual.leaf_days",
                    AnimagusRitualRules.leafDaysLeft(ritual.leafDay(), now)).withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = player.level();
        if (sky(player).cloudy()) {
            restart(player, "cloudy");
            return InteractionResult.SUCCESS;
        }
        if (!openSky(level, here.pos())) {
            say(player, "phial_no_moon");
            return InteractionResult.SUCCESS;
        }
        set(player, ritual.sealed(here, AnimagusRitualRules.day(now)));
        show(level, here.pos(), Contents.LEAF);
        level.playSound(null, here.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.2f);
        PlayerFeedback.toast(player, NoticeKind.SUCCESS,
                Component.translatable("animagus.wizards_and_beasts.ritual.sealed.title"),
                Component.translatable("animagus.wizards_and_beasts.ritual.sealed.body"));
        return InteractionResult.SUCCESS;
    }

    /** Step 3: hair (empty hand, crouching), dew, chrysalis, in any order. */
    private static InteractionResult addIngredient(ServerPlayer player, AnimagusRitual ritual, GlobalPos here,
                                                   ItemStack stack) {
        AnimagusRitual next;
        if (stack.is(RitualItems.DEW_TEASPOON.get()) && !ritual.dew()) {
            next = ritual.withDew();
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(new ItemStack(RitualItems.SILVER_TEASPOON.get()));
        } else if (stack.is(RitualItems.DEATHS_HEAD_CHRYSALIS.get()) && !ritual.chrysalis()) {
            next = ritual.withChrysalis();
            stack.consume(1, player);
        } else if (stack.isEmpty() && player.isShiftKeyDown() && !ritual.hair()) {
            next = ritual.withHair();
            player.level().playSound(null, player.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS,
                    0.4f, 1.6f);
        } else {
            say(player, missingKey(ritual));
            return InteractionResult.SUCCESS;
        }
        set(player, next);
        player.level().playSound(null, here.pos(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6f, 1.3f);
        if (next.full()) {
            show(player.level(), here.pos(), Contents.FULL);
            PlayerFeedback.toast(player, NoticeKind.SUCCESS,
                    Component.translatable("animagus.wizards_and_beasts.ritual.stored.title"),
                    Component.translatable("animagus.wizards_and_beasts.ritual.stored.body"));
        } else {
            say(player, missingKey(next));
        }
        return InteractionResult.SUCCESS;
    }

    private static String missingKey(AnimagusRitual ritual) {
        if (!ritual.hair()) return "needs_hair";
        if (!ritual.dew()) return "needs_dew";
        return "needs_chrysalis";
    }

    /** Step 6: the mouthful out of the phial, into the hand. */
    private static InteractionResult pour(ServerPlayer player, AnimagusRitual ritual, GlobalPos here) {
        ItemStack draught = draughtFor(player, ritual.tainted());
        set(player, ritual.poured());
        show(player.level(), here.pos(), Contents.EMPTY);
        player.getInventory().placeItemBackInInventory(draught);
        player.level().playSound(null, here.pos(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 0.8f);
        say(player, ritual.tainted() ? "poured_murky" : "poured_red");
        return InteractionResult.SUCCESS;
    }

    /** A mouthful bound to its brewer. */
    public static ItemStack draughtFor(ServerPlayer brewer, boolean murky) {
        ItemStack draught = new ItemStack(murky
                ? RitualItems.MURKY_ANIMAGUS_DRAUGHT.get() : RitualItems.ANIMAGUS_DRAUGHT.get());
        CompoundTag tag = new CompoundTag();
        tag.putString(OWNER_KEY, brewer.getUUID().toString());
        draught.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return draught;
    }

    /** Someone else touched a sealed phial. Canon names no consequence; ours is that it brews murky. */
    private static void disturbed(ServerPlayer owner) {
        AnimagusRitual ritual = get(owner);
        if (ritual.tainted() || ritual.stage() == Stage.BREWED) {
            return;
        }
        set(owner, ritual.taint());
        owner.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual.disturbed")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), false);
    }

    /** The phial block was broken. Its owner's brew is lost. */
    public static void phialBroken(MinecraftServer server, GlobalPos at) {
        @Nullable ServerPlayer owner = ownerOf(server, at);
        if (owner != null) {
            restart(owner, "phial_broken");
        }
    }

    // ── step 4-5: dew ──────────────────────────────────────────────────

    /** The teaspoon on a block: mark a shaded spot, or take the dew from the marked one. */
    public static InteractionResult useTeaspoon(ServerPlayer player, BlockPos clicked, InteractionHand hand) {
        ServerLevel level = player.level();
        GlobalPos spot = GlobalPos.of(level.dimension(), clicked);
        AnimagusRitual ritual = get(player);
        long now = now(player);
        boolean shaded = level.getBrightness(LightLayer.SKY, clicked.above()) == 0;
        if (ritual.dewSpot().map(spot::equals).orElse(false)) {
            if (!shaded) {
                set(player, ritual.withDewSpot(Optional.of(spot), now));
                say(player, "dew_sunlit");
                return InteractionResult.SUCCESS;
            }
            if (!AnimagusRitualRules.dewReady(ritual.dewSince(), now)) {
                player.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual.dew_days",
                        AnimagusRitualRules.dewDaysLeft(ritual.dewSince(), now)).withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.SUCCESS;
            }
            set(player, ritual.withDewSpot(Optional.empty(), 0L));
            player.setItemInHand(hand, new ItemStack(RitualItems.DEW_TEASPOON.get()));
            level.playSound(null, clicked, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.5f, 1.8f);
            say(player, "dew_taken");
            return InteractionResult.SUCCESS;
        }
        if (!shaded || !level.getBlockState(clicked.above()).isAir()) {
            say(player, "dew_needs_shade");
            return InteractionResult.SUCCESS;
        }
        set(player, ritual.withDewSpot(Optional.of(spot), now));
        say(player, "dew_marked");
        return InteractionResult.SUCCESS;
    }

    /** Someone stood on a dew spot: seven days again. */
    public static void dewTrodden(ServerPlayer owner) {
        AnimagusRitual ritual = get(owner);
        if (ritual.dewSpot().isEmpty()) {
            return;
        }
        long now = now(owner);
        boolean fresh = now - ritual.dewSince() > 200L;   // one word per trampling, not one per step
        set(owner, ritual.withDewSpot(ritual.dewSpot(), now));
        if (fresh) {
            say(owner, "dew_trodden");
        }
    }

    // ── step 5: recital ────────────────────────────────────────────────

    /**
     * Wand to the heart at sunrise or sundown: "Amato Animo Animato Animagus". Returns whether this was a recital
     * (so the wand does not also cast).
     */
    public static boolean recite(ServerPlayer player) {
        AnimagusRitual ritual = get(player);
        if (ritual.stage() != Stage.STORED) {
            return false;
        }
        long window = AnimagusRitualRules.recitalWindow(now(player));
        if (window < 0) {
            say(player, "recite_not_now");
            return true;
        }
        if (window == ritual.lastWindow()) {
            say(player, "recite_done");
            return true;
        }
        AnimagusRitual next = ritual.recited(window);
        set(player, next);
        player.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual.incantation")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
        if (AnimagusRitualRules.heartbeat(next.recitals())) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                    1.0f, 1.0f);
            if (!AnimagusRitualRules.heartbeat(ritual.recitals())) {
                PlayerFeedback.toast(player, NoticeKind.DISCOVERY,
                        Component.translatable("animagus.wizards_and_beasts.ritual.heartbeat.title"),
                        Component.translatable("animagus.wizards_and_beasts.ritual.heartbeat.body"));
            }
        }
        return true;
    }

    // ── the clock ──────────────────────────────────────────────────────

    /** Every few seconds per player: the moon, the sun on the phial, the storm. */
    public static void tick(ServerPlayer player) {
        AnimagusRitual ritual = get(player);
        if (ritual.stage() == Stage.NONE || ritual.stage() == Stage.DRAUGHT) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        long now = now(player);
        if (ritual.stage() == Stage.LEAF) {
            if (AnimagusRitualRules.leafOverdue(ritual.leafDay(), now)) {
                restart(player, "moon_passed");
            } else if (AnimagusRitualRules.leafReady(ritual.leafDay(), now) && sky(player).cloudy()) {
                restart(player, "cloudy");
            }
            return;
        }
        GlobalPos at = ritual.phial().orElse(null);
        if (at == null) {
            restart(player, "phial_broken");
            return;
        }
        ServerLevel level = server.getLevel(at.dimension());
        if (level == null || !level.isLoaded(at.pos())) {
            return;
        }
        if (!level.getBlockState(at.pos()).is(RitualItems.RITUAL_PHIAL.get())) {
            restart(player, "phial_broken");
            return;
        }
        if (ritual.stage() == Stage.BREWED) {
            return;
        }
        if (AnimagusRitualRules.daylightSpoils(ritual.sealedDay(), now, openSky(level, at.pos()))) {
            restart(player, "sunlight");
            return;
        }
        if (ritual.stage() == Stage.STORED && AnimagusRitualRules.heartbeat(ritual.recitals())
                && sky(player).thundering()) {
            set(player, ritual.at(Stage.BREWED));
            show(level, at.pos(), ritual.tainted() ? Contents.MURKY : Contents.RED);
            player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                    1.0f, 1.2f);
            PlayerFeedback.toast(player, NoticeKind.UNLOCK,
                    Component.translatable("animagus.wizards_and_beasts.ritual.storm.title"),
                    Component.translatable("animagus.wizards_and_beasts.ritual.storm.body"));
        }
    }

    // ── steps 6-9: the drink ───────────────────────────────────────────

    /** Checked as the drink starts: their own brew, and a wand in the other hand to hold to the heart. */
    /** When each drinker was last warned off a murky mouthful (game time). Drinking again soon after is a choice. */
    private static final Map<UUID, Long> MURKY_WARNED = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long MURKY_CHOICE_TICKS = 200L;

    public static boolean mayDrink(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        if (!isOwner(player, stack)) {
            say(player, "not_your_draught");
            return false;
        }
        if (at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.has(player)) {
            say(player, "already_mishap");
            return false;
        }
        if (stack.getItem() instanceof AnimagusDraughtItem draught && draught.murky()) {
            long now = player.level().getGameTime();
            Long warned = MURKY_WARNED.get(player.getUUID());
            if (warned == null || now - warned > MURKY_CHOICE_TICKS) {
                MURKY_WARNED.put(player.getUUID(), now);
                player.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual.murky_warning")
                        .withStyle(ChatFormatting.RED), true);
                return false;
            }
        }
        if (PlayerAbilityHelper.isAnimagusUnlocked(player)) {
            say(player, "already_animagus");
            return false;
        }
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (!WandHelper.isWand(player.getItemInHand(other))) {
            say(player, "drink_needs_wand");
            return false;
        }
        return true;
    }

    /**
     * The mouthful is drunk. Red: the vision ({@link AnimagusVision}) and the first change into the animal they are.
     * Murky: P5e makes that a botched change; until then it is poured away and the rite starts over.
     */
    public static void drink(ServerPlayer player, ItemStack stack, boolean murky) {
        if (!isOwner(player, stack)) {
            return;
        }
        stack.consume(1, player);
        if (murky) {
            if (get(player).stage() == Stage.DRAUGHT) {
                // Drunk anyway, after the warning: the change goes wrong and stays wrong (P5e).
                MURKY_WARNED.remove(player.getUUID());
                set(player, get(player).finished());
                if (PlayerAbilityHelper.getAnimagusFormId(player) == null) {
                    PlayerAbilityHelper.setAnimagusFormId(player, drawForm(player));
                }
                at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.befall(player,
                        PlayerAbilityHelper.getAnimagusFormId(player), AnimagusVision.coatFor(player, -1));
            } else {
                // An old mouthful from an earlier attempt: spat out, the attempt under way is not touched.
                say(player, "poured_murky");
            }
            return;
        }
        set(player, get(player).finished());
        PlayerAbilityHelper.setAnimagusUnlocked(player, true);
        if (PlayerAbilityHelper.getAnimagusFormId(player) == null) {
            // Not chosen: the rite shows the animal the wizard already is (CANON_ANIMAGUS.md §3.1, WBD04).
            PlayerAbilityHelper.setAnimagusFormId(player, drawForm(player));
        }
        AnimagusVision.begin(player, PlayerAbilityHelper.getAnimagusFormId(player));
    }

    /**
     * The animal for this person, among the forms that have a body, pulled toward their Patronus. A Patronus not yet
     * cast is still theirs: the same determiner the charm uses names it.
     */
    public static String drawForm(ServerPlayer player) {
        java.util.List<String> pool = AnimagusForms.IDS.stream()
                .filter(id -> at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(
                                at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, id)) != null)
                .toList();
        if (pool.isEmpty()) {
            return AnimagusForms.innateFormId(player.getUUID());
        }
        String patronus = player.getData(ModAttachments.PATRONUS_FORM.get());
        if (patronus == null || patronus.isBlank()) {
            patronus = at.koopro.wizardsandbeasts.spell.patronus.PatronusFormDeterminer.determine(player.getUUID())
                    .toString();
        }
        return AnimagusFormDraw.draw(player.getUUID(), patronus, pool);
    }

    private static boolean isOwner(ServerPlayer player, ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && player.getUUID().toString().equals(data.copyTag().getStringOr(OWNER_KEY, ""));
    }

    // ── shared ─────────────────────────────────────────────────────────

    /** Back to nothing, with the reason. The phial (if loaded) empties; the crystal stays for another try. */
    public static void restart(ServerPlayer player, String reason) {
        AnimagusRitual ritual = get(player);
        ritual.phial().ifPresent(at -> {
            ServerLevel level = player.level().getServer().getLevel(at.dimension());
            if (level != null && level.isLoaded(at.pos())
                    && level.getBlockState(at.pos()).is(RitualItems.RITUAL_PHIAL.get())) {
                show(level, at.pos(), Contents.EMPTY);
            }
        });
        set(player, ritual.restart());
        PlayerFeedback.toast(player, NoticeKind.FAIL,
                Component.translatable("animagus.wizards_and_beasts.ritual.restart.title"),
                Component.translatable("animagus.wizards_and_beasts.ritual.restart." + reason));
    }

    /**
     * Nothing stands over the phial: the moon's (or the sun's) rays reach it. By heightmap, not sky light, so a roof put
     * on is a roof at once.
     */
    static boolean openSky(ServerLevel level, BlockPos phial) {
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                phial.getX(), phial.getZ()) <= phial.getY() + 1;
    }

    private static void show(ServerLevel level, BlockPos pos, Contents contents) {
        BlockState state = level.getBlockState(pos);
        if (state.is(RitualItems.RITUAL_PHIAL.get())) {
            level.setBlockAndUpdate(pos, state.setValue(RitualPhialBlock.CONTENTS, contents));
        }
    }

    /** The online player whose sealed phial stands at {@code at}. */
    public static @Nullable ServerPlayer ownerOf(MinecraftServer server, GlobalPos at) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (get(p).phial().map(at::equals).orElse(false)) {
                return p;
            }
        }
        return null;
    }

    /** Dew spots of everyone online, for the feet check. */
    public static Map<GlobalPos, UUID> dewSpots(MinecraftServer server) {
        Map<GlobalPos, UUID> spots = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            get(p).dewSpot().ifPresent(spot -> spots.put(spot, p.getUUID()));
        }
        return spots;
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("animagus.wizards_and_beasts.ritual." + key)
                .withStyle(ChatFormatting.GRAY), true);
    }
}
