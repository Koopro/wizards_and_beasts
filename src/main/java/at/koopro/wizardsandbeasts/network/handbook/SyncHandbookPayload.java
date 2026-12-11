package at.koopro.wizardsandbeasts.network.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.handbook.HandbookCategory;
import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import at.koopro.wizardsandbeasts.handbook.HandbookRecipes;
import at.koopro.wizardsandbeasts.network.PayloadBroadcast;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.util.Map;

/**
 * Server → client sync of the whole handbook: its Parts and their entries. Mirrors the Bestiary sync payload pattern,
 * but carries the <em>definitions</em>, with a sketch of each recipe a page shows ({@link HandbookRecipes}); each
 * reader's own progress goes separately in {@link HandbookProgressPayload}.
 */
public record SyncHandbookPayload(HandbookBook book, Map<Identifier, HandbookRecipes.Sketch> recipes)
        implements CustomPacketPayload {
    public static final Type<SyncHandbookPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "sync_handbook"));

    private static final Codec<HandbookBook> BOOK_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            HandbookCategory.CODEC.listOf().fieldOf("categories").forGetter(HandbookBook::categories),
            HandbookEntry.CODEC.listOf().fieldOf("entries").forGetter(HandbookBook::entries)
    ).apply(instance, HandbookBook::new));

    private static final Codec<SyncHandbookPayload> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BOOK_CODEC.fieldOf("book").forGetter(SyncHandbookPayload::book),
            HandbookRecipes.MAP_CODEC.fieldOf("recipes").forGetter(SyncHandbookPayload::recipes)
    ).apply(instance, SyncHandbookPayload::new));

    public static final StreamCodec<ByteBuf, SyncHandbookPayload> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Fires on player join and on {@code /reload} (server datapack sync), pushing the current book. On {@code /reload}
     * {@link OnDatapackSyncEvent#getPlayer()} is {@code null}, so every player is re-synced.
     */
    @EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
    public static final class SyncOnDatapack {
        @SubscribeEvent
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            HandbookBook book = HandbookBook.server();
            Map<Identifier, HandbookRecipes.Sketch> recipes = HandbookRecipes.sketch(event.getPlayerList().getServer(), book);
            PayloadBroadcast.toSyncTarget(event, new SyncHandbookPayload(book, recipes));
        }
    }
}
