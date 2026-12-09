package at.koopro.wizardsandbeasts.heritage.body;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.NullMarked;

/**
 * Puts a player into their people's everyday body ({@link PeopleBody}): the SCALE attribute that sizes the box and
 * the model, plus reach, step and knockback. Attributes reach every client by themselves, so nothing else is sent.
 * Called whenever the heritage, lineage or condition changes, and on login, respawn and dimension change (the entity
 * is rebuilt and transient modifiers do not survive).
 *
 * <p>The modifier ids are the ones the old SizeSystemAPI used, so a modifier left on a player by the old path is
 * replaced rather than stacked.
 */
@NullMarked
public final class PeopleBodyService {

    private static final Identifier SCALE_ID = id("size_scale");
    private static final Identifier STEP_ID = id("size_step_height");
    private static final Identifier REACH_BLOCK_ID = id("size_reach_block");
    private static final Identifier REACH_ENTITY_ID = id("size_reach_entity");
    private static final Identifier KNOCKBACK_ID = id("size_knockback_res");

    private PeopleBodyService() {}

    public static PeopleBody bodyOf(ServerPlayer player) {
        return PeopleBody.of(player.getData(ModAttachments.HERITAGE_DATA.get()));
    }

    public static void apply(ServerPlayer player) {
        PeopleBody body = bodyOf(player);
        set(player, Attributes.SCALE, SCALE_ID, body.scaleModifier(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.STEP_HEIGHT, STEP_ID, body.step(), AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK_ID, body.reach(),
                AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY_ID, body.reach(),
                AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, body.knockback(),
                AttributeModifier.Operation.ADD_VALUE);
        player.refreshDimensions();
    }

    /**
     * While in a form on FormController: the box is the form's own (PlayerBoxOverrides), and SCALE follows its height
     * so everything vanilla reads off SCALE agrees with the box, as the old size profiles did. The people's reach and
     * step stay off: they belong to the everyday body.
     */
    public static void applyForm(ServerPlayer player, at.koopro.wizardsandbeasts.form.def.FormDefinition form) {
        set(player, Attributes.SCALE, SCALE_ID, form.body().height() / PeopleBody.PLAYER_HEIGHT - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.STEP_HEIGHT, STEP_ID, 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK_ID, 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY_ID, 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, 0, AttributeModifier.Operation.ADD_VALUE);
        player.refreshDimensions();
    }

    /**
     * The heritage, lineage or condition changed (or was cleared): the everyday body again, unless a form on
     * FormController is worn, which keeps its own body until it ends. Also records the body's id in the legacy
     * ActiveForm mirror, which the Obscurial HUD and rules still read.
     */
    public static void reset(ServerPlayer player) {
        if (at.koopro.wizardsandbeasts.form.control.FormController.state(player).transformed()) {
            return;
        }
        apply(player);
        mirror(player, bodyOf(player).bodyId());
    }

    /** After a rebuilt entity (login, respawn, dimension change): whichever body the player is in, again. */
    public static void reapply(ServerPlayer player) {
        var state = at.koopro.wizardsandbeasts.form.control.FormController.state(player);
        var def = state.form().map(at.koopro.wizardsandbeasts.form.def.FormDefinitions::get).orElse(null);
        if (state.transformed() && def != null) {
            applyForm(player, def);
        } else {
            apply(player);
        }
    }

    /**
     * The legacy ActiveForm mirror: written only here and by FormController, read by the Obscurial rules and HUD and
     * a few debug views. Sent to the player's own client, which keeps its copy in ClientHeritageDataState.
     */
    public static void mirror(ServerPlayer player, String bodyId) {
        var data = player.getData(ModAttachments.HERITAGE_DATA.get());
        if (bodyId.equals(data.getActiveFormId())) {
            return;
        }
        data.setActiveFormId(bodyId);
        at.koopro.wizardsandbeasts.network.heritage.HeritageDataSyncS2CPayload.syncToPlayer(player, false);
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount,
                            AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
