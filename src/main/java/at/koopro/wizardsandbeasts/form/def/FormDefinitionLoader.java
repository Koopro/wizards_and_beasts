package at.koopro.wizardsandbeasts.form.def;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

import java.util.Map;

/** Datapack reload listener for {@code data/<ns>/heritage_form/*.json}. */
@NullMarked
public final class FormDefinitionLoader extends SimpleJsonResourceReloadListener<FormDefinition> {

    private static final Logger LOGGER = LogUtils.getLogger();

    public FormDefinitionLoader() {
        super(FormDefinition.CODEC, FileToIdConverter.json(FormDefinition.DIRECTORY));
    }

    @Override
    protected void apply(Map<Identifier, FormDefinition> forms, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        FormDefinitions.replaceServer(forms);
        LOGGER.info("[Forms] loaded {} form definition(s)", forms.size());
    }
}
