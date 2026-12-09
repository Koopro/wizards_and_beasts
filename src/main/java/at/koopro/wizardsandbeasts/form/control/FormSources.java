package at.koopro.wizardsandbeasts.form.control;

import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Every {@link FormSource}, registered once at mod construction ({@code WizardsAndBeastsMod}).
 *
 * <p>A form no source owns cannot be entered except by force (admin); {@code FormSourceCoverageTest} proves every
 * shipped form has exactly one owner.
 */
@NullMarked
public final class FormSources {

    private static final List<FormSource> SOURCES = new CopyOnWriteArrayList<>();

    private FormSources() {}

    public static void register(FormSource source) {
        for (FormSource existing : SOURCES) {
            if (existing.id().equals(source.id())) {
                throw new IllegalStateException("form source '" + source.id() + "' registered twice");
            }
        }
        SOURCES.add(source);
    }

    /** The source that owns {@code form}, or null when none does. */
    public static @Nullable FormSource ownerOf(Identifier form, FormDefinition definition) {
        for (FormSource source : SOURCES) {
            if (source.owns(form, definition)) {
                return source;
            }
        }
        return null;
    }

    public static List<FormSource> all() {
        return List.copyOf(SOURCES);
    }
}
