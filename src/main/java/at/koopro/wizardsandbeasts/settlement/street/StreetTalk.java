package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.market.MarketGossip;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** What some of the people in the street say that depends on how things stand, in place of one of their greetings. */
@NullMarked
public final class StreetTalk {

    private static final String KEY = "street.wizards_and_beasts.";
    private static final TagKey<EntityType<?>> OFFICIALS = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry_officials"));
    private static final double EARSHOT = 16.0;

    private StreetTalk() {}

    /** What {@code npc} has to say to {@code player} now, or null for one of their usual greetings. */
    public static @Nullable Component news(SettlementNpcEntity npc, ServerPlayer player, long seed) {
        return switch (npc.roleId().substring(npc.roleId().indexOf(':') + 1)) {
            case "street_shopping_witch" -> MarketGossip.about(player, Streets.in(npc.level()).shops(), seed);
            case "street_reporter" -> Interviews.line(player);
            // His patter leaves out what he claims while somebody from the Ministry could hear it.
            case "street_amulet_seller" -> npc.level().getEntities(npc, npc.getBoundingBox().inflate(EARSHOT),
                    entity -> entity.getType().is(OFFICIALS)).isEmpty() ? null : Component.translatable(KEY + "amulet.careful");
            default -> null;
        };
    }
}
