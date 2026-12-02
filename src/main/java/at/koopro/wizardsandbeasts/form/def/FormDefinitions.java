package at.koopro.wizardsandbeasts.form.def;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * The loaded form definitions, one map per side.
 *
 * <p>Two maps because the client cannot read the server's: that only works when both run in one JVM. The server
 * map is filled by {@link FormDefinitionLoader} on every datapack load; the client map by
 * {@code SyncFormDefinitionsPayload} on join and on {@code /reload}. Readers say which side they are on by the
 * method they call, so a client reader can never quietly read an empty server map on a dedicated server.
 */
@NullMarked
public final class FormDefinitions {

    private static volatile Map<Identifier, FormDefinition> server = Map.of();
    private static volatile Map<Identifier, FormDefinition> client = Map.of();

    private FormDefinitions() {}

    public static void replaceServer(Map<Identifier, FormDefinition> forms) {
        server = Map.copyOf(forms);
    }

    public static void replaceClient(Map<Identifier, FormDefinition> forms) {
        client = Map.copyOf(forms);
    }

    public static @Nullable FormDefinition get(Identifier id) {
        return server.get(id);
    }

    public static @Nullable FormDefinition clientGet(Identifier id) {
        return client.get(id);
    }

    public static Map<Identifier, FormDefinition> serverSnapshot() {
        return server;
    }

    public static Set<Identifier> ids() {
        return server.keySet();
    }

    public static Set<Identifier> clientIds() {
        return client.keySet();
    }
}
