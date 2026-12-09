package at.koopro.wizardsandbeasts.form.def;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NullMarked;

/**
 * What kind of body a form is, which decides who may put a player into it.
 *
 * <p>The kind is descriptive, not a switch the controller branches on: every rule about entering and leaving
 * lives in the {@code FormSource} that owns the form. It exists so data, admin views and tests can tell an
 * affliction from a discipline without reading the source code.
 */
@NullMarked
public enum FormKind implements StringRepresentable {

    /** Something that happened to the player and takes them: the werewolf at full moon, the Obscurus. */
    CONDITION("condition"),

    /** A discipline the player learned: their Animagus animal. */
    ANIMAGUS("animagus"),

    /** A people's own change under strong feeling: a full Veela's fury. */
    RAGE("rage");

    public static final Codec<FormKind> CODEC = StringRepresentable.fromEnum(FormKind::values);

    private final String serialized;

    FormKind(String serialized) {
        this.serialized = serialized;
    }

    @Override
    public String getSerializedName() {
        return serialized;
    }
}
