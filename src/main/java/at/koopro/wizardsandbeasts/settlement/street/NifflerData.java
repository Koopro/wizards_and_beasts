package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;

/** The shift a Niffler last got out of Gringotts in, so that a restart does not let it out twice in one day. */
@NullMarked
final class NifflerData extends SavedData {

    static final SavedDataType<NifflerData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_loose_niffler",
            NifflerData::new,
            RecordCodecBuilder.create(i -> i.group(
                    Codec.LONG.optionalFieldOf("shift", Long.MIN_VALUE).forGetter(data -> data.shift)
            ).apply(i, NifflerData::new)));

    private long shift;

    NifflerData() {
        this(Long.MIN_VALUE);
    }

    private NifflerData(long shift) {
        this.shift = shift;
    }

    static NifflerData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    boolean done(long now) {
        return shift == now;
    }

    void done(long now, boolean out) {
        if (out && shift != now) {
            shift = now;
            setDirty();
        }
    }
}
