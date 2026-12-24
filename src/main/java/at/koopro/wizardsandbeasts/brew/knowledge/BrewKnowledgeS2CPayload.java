package at.koopro.wizardsandbeasts.brew.knowledge;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PayloadBroadcast;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.career.ProfessionEligibility.Requirement;
import at.koopro.wizardsandbeasts.education.QualificationGates;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the client needs to show recipes: the recipes this player knows (basics included) and what each textbook
 * teaches -- so a book's tooltip can list its recipes, and spell out the ingredients of the ones already learned.
 * Sent on join, on every datapack reload, and whenever the player learns something.
 *
 * @param books  textbook item path -> recipe ids
 * @param brewed good batches this player has made
 * @param unschooled recipe id -> the grade this player lacks for it; without it the potion comes out weaker
 */
@NullMarked
public record BrewKnowledgeS2CPayload(List<String> known, Map<String, List<String>> books, List<Line> lines,
                                      int brewed, Map<String, Component> unschooled)
        implements CustomPacketPayload {

    /**
     * One recipe as a tooltip writes it: the brew it makes, the pot it needs, its ingredients as "item*count", and
     * its catalyst as "item@start-end" (fractions of the brew) or empty.
     */
    public record Line(String recipe, String output, String tier, List<String> ingredients, String catalyst) {
        static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::recipe,
                ByteBufCodecs.STRING_UTF8, Line::output,
                ByteBufCodecs.STRING_UTF8, Line::tier,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(BrewProcedure.MAX_ADDITIONS)), Line::ingredients,
                ByteBufCodecs.STRING_UTF8, Line::catalyst,
                Line::new);
    }

    public static final Type<BrewKnowledgeS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "brew_knowledge"));

    private static final StreamCodec<ByteBuf, List<String>> IDS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(BrewProcedure.MAX_RECIPES));

    public static final StreamCodec<ByteBuf, BrewKnowledgeS2CPayload> STREAM_CODEC = StreamCodec.composite(
            IDS, BrewKnowledgeS2CPayload::known,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, IDS, RecipeSources.MAX_BOOKS), BrewKnowledgeS2CPayload::books,
            Line.CODEC.apply(ByteBufCodecs.list(BrewProcedure.MAX_RECIPES)), BrewKnowledgeS2CPayload::lines,
            ByteBufCodecs.VAR_INT, BrewKnowledgeS2CPayload::brewed,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8,
                    ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, BrewProcedure.MAX_RECIPES),
            BrewKnowledgeS2CPayload::unschooled,
            BrewKnowledgeS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendTo(ServerPlayer player) {
        // Old saves may know retired recipes. Keep those IDs on disk, but only sync live recipes.
        var known = new java.util.HashSet<>(RecipeSources.recipes(RecipeSources.BASIC));
        known.addAll(BrewKnowledge.book(player).known());
        Map<String, List<String>> books = new HashMap<>();
        RecipeSources.all().forEach((id, source) -> books.put(id.getPath(), source.recipes()));
        List<Line> lines = new ArrayList<>();
        Map<String, Component> unschooled = new HashMap<>();
        // One line per brewing procedure: what goes in (its add steps) and the pot it needs ("any" unless it names
        // one). The brewing page (remake P5) replaces this summary with the steps themselves.
        for (BrewProcedure recipe : BrewProcedures.all()) {
            List<String> ingredients = recipe.steps().stream()
                    .filter(s -> s.kind() == BrewStep.Kind.ADD)
                    .map(s -> s.item().orElse("?") + "*" + s.count())
                    .toList();
            String pot = recipe.requires().map(m -> m.getSerializedName()).orElse("any");
            Requirement unmet = QualificationGates.firstUnmet(player, QualificationGates.Kind.BREW, recipe.brew());
            if (unmet != null) unschooled.put(recipe.id(), QualificationGates.describe(unmet));
            lines.add(new Line(recipe.id(), recipe.brew(), pot, ingredients, ""));
        }
        List<String> liveKnown = lines.stream().map(Line::recipe).filter(known::contains).toList();
        PacketDistributor.sendToPlayer(player, new BrewKnowledgeS2CPayload(liveKnown, books, lines,
                BrewKnowledge.book(player).brewed(), unschooled));
    }

    public static void broadcast(MinecraftServer server) {
        PayloadBroadcast.toAll(server, BrewKnowledgeS2CPayload::sendTo);
    }

    public static void handle(BrewKnowledgeS2CPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> KnownRecipesView.accept(payload.known(), payload.books(), payload.lines(),
                payload.brewed(), payload.unschooled()));
    }
}
