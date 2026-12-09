package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.ability.AnimagusTransformService;
import at.koopro.wizardsandbeasts.animagus.AnimagusFormSource;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * From the drink to the first change (CANON_ANIMAGUS.md §1.2 steps 7-9; PP via Wizarding World): fiery pain and a
 * double heartbeat, then the shape of the animal in the mind, and the warning to show no fear, "too late to escape
 * the change you have willed". Then the change itself.
 *
 * <p>The look is vanilla's own: Darkness for the closing dark, the Warden's heartbeat doubled, the animal named in
 * the title. Fear is moving once the animal is shown; it lets the animal mind take hold until dawn.
 */
@NullMarked
public final class AnimagusVision {

    /** Ticks of pain and heartbeat before the animal appears. */
    public static final int SHOW_AT = 40;
    /** Ticks from the drink to the change. */
    public static final int CHANGE_AT = 100;
    /** How far the body may sway before it counts as flight. */
    private static final double FEAR_DISTANCE = 0.75;

    private record Watch(String form, long start, @Nullable Vec3 anchor, boolean panicked) {}

    private static final Map<UUID, Watch> WATCHING = new ConcurrentHashMap<>();
    /** Hair colours the drinkers' clients reported, kept until the change. */
    private static final Map<UUID, Integer> HAIR = new ConcurrentHashMap<>();

    private AnimagusVision() {}

    public static void begin(ServerPlayer player, String form) {
        WATCHING.put(player.getUUID(), new Watch(form, player.level().getGameTime(), null, false));
        HAIR.remove(player.getUUID());
        // The coat follows the hair (P5c): the drinker's client reads it from their own skin.
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new at.koopro.wizardsandbeasts.network.animagus.AnimagusHairPayloads.Request());
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, CHANGE_AT + 30, 0, false, false, false));
        player.hurtServer(player.level(), player.damageSources().magic(), 4.0f);
        titles(player, Component.empty(),
                Component.translatable("animagus.wizards_and_beasts.vision.pain").withStyle(ChatFormatting.DARK_RED));
    }

    public static boolean watching(ServerPlayer player) {
        return WATCHING.containsKey(player.getUUID());
    }

    public static void stop(UUID player) {
        WATCHING.remove(player);
        HAIR.remove(player);
    }

    /** The drinker's client answered: their hair colour (RGB, or -1). Only while their vision runs. */
    public static void hairAnswered(ServerPlayer player, int rgb) {
        if (WATCHING.containsKey(player.getUUID())) {
            HAIR.put(player.getUUID(), rgb);
        }
    }

    /**
     * The coat the person carries into the animal, fixed now and for good: the plain coat nearest their hair, and the
     * spectacle rings when they wear spectacles (McGonagall, PS ch. 1; CANON_ANIMAGUS.md §7).
     */
    static void fixCoat(ServerPlayer player, int hairRgb) {
        String coat = coatFor(player, hairRgb);
        if (coat.isEmpty()) {
            return;
        }
        var type = ModAttachments.ANIMAGUS_MASTERY.get();
        player.setData(type, player.getData(type).withCoat(coat));
    }

    /** The coat this person's animal takes (empty when the animal has no body definition). */
    public static String coatFor(ServerPlayer player, int hairRgb) {
        var formId = AnimagusFormSource.formOf(player).orElse(null);
        var def = formId == null ? null : at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(formId);
        if (def == null) {
            return "";
        }
        boolean spectacles = at.koopro.wizardsandbeasts.equipment.EquipmentAPI.getEquippedMask(player)
                .is(at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.SPECTACLES.get());
        String fallback = AnimagusFormSource.INSTANCE.variantFor(player, def);
        return AnimagusCoat.choose(def.rig().variants(), hairRgb, spectacles ? "spectacles" : null, fallback);
    }

    /** Every server tick. */
    public static void tick(MinecraftServer server) {
        if (WATCHING.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Watch> entry : WATCHING.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive()) {
                WATCHING.remove(entry.getKey());
                continue;
            }
            Watch watch = entry.getValue();
            boolean panicked = watch.panicked();
            long elapsed = player.level().getGameTime() - watch.start();
            if (elapsed % 20 == 0 || elapsed % 20 == 6) {
                player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT,
                        SoundSource.PLAYERS, elapsed % 20 == 0 ? 1.4f : 1.0f, 1.0f);
            }
            if (elapsed == SHOW_AT) {
                WATCHING.put(entry.getKey(), new Watch(watch.form(), watch.start(), player.position(), false));
                titles(player, animal(watch.form()).withStyle(ChatFormatting.GOLD),
                        Component.translatable("animagus.wizards_and_beasts.vision.no_fear")
                                .withStyle(ChatFormatting.GRAY));
            } else if (watch.anchor() != null && !watch.panicked()
                    && player.position().distanceTo(watch.anchor()) > FEAR_DISTANCE) {
                panic(player);
                panicked = true;
                WATCHING.put(entry.getKey(), new Watch(watch.form(), watch.start(), watch.anchor(), true));
            }
            if (elapsed >= CHANGE_AT) {
                WATCHING.remove(entry.getKey());
                firstChange(player, panicked);
            }
        }
    }

    /** The animal mind takes hold: no way back until sunrise. */
    private static void panic(ServerPlayer player) {
        long dawn = AnimagusMastery.ticksUntilDawn(player.level().getServer().overworld().getDayTime());
        AnimagusMastery mastery = player.getData(ModAttachments.ANIMAGUS_MASTERY.get());
        player.setData(ModAttachments.ANIMAGUS_MASTERY.get(), mastery.seized(player.level().getGameTime() + dawn));
        titles(player, Component.translatable("animagus.wizards_and_beasts.vision.fear").withStyle(ChatFormatting.DARK_RED),
                Component.translatable("animagus.wizards_and_beasts.vision.fear_sub").withStyle(ChatFormatting.GRAY));
    }

    private static void firstChange(ServerPlayer player, boolean panicked) {
        Integer hair = HAIR.remove(player.getUUID());
        fixCoat(player, hair == null ? -1 : hair);
        // The wand does not change with you (PP via WW: "pick up your wand and hide it").
        boolean dropped = false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (WandHelper.isWand(held)) {
                player.drop(held.copy(), false, true);
                player.setItemInHand(hand, ItemStack.EMPTY);
                dropped = true;
            }
        }
        if (AnimagusTransformService.onController(player)) {
            AnimagusFormSource.formOf(player).ifPresent(form -> FormController.enter(player, form,
                    FormState.Cause.WILL).refusal().ifPresent(why -> player.displayClientMessage(why, true)));
        } else {
            AnimagusTransformService.toggleTransform(player);
        }
        PlayerFeedback.toast(player, NoticeKind.UNLOCK,
                Component.translatable("animagus.wizards_and_beasts.achieved.title"),
                Component.translatable(panicked
                        ? "animagus.wizards_and_beasts.vision.mind_body"
                        : dropped ? "animagus.wizards_and_beasts.vision.wand_body"
                        : "animagus.wizards_and_beasts.achieved.body"));
    }

    /** "a tabby cat", "a stag": the animal as the vision names it. */
    public static net.minecraft.network.chat.MutableComponent animal(String form) {
        String key = form.startsWith("animagus_") ? form.substring("animagus_".length()) : form;
        return Component.translatable("animagus.wizards_and_beasts.animal." + key);
    }

    private static void titles(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
