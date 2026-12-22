package at.koopro.wizardsandbeasts.client.companion.gui;

import at.koopro.wizardsandbeasts.client.gui.util.Whereabouts;
import at.koopro.wizardsandbeasts.creature.companion.CompanionCommand;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** How a companion is put into words, the same on the board and on the Character Sheet. */
@NullMarked
public final class CompanionText {

    public static final String KEY = "gui.wizards_and_beasts.menagerie.";

    private CompanionText() {}

    public static Component species(CompanionRoster.Entry e) {
        return Component.translatable(BuiltInRegistries.ENTITY_TYPE.getValue(e.species()).getDescriptionId());
    }

    /** Its name, or its species while it has none. */
    public static Component name(CompanionRoster.Entry e) {
        return e.name().isEmpty() ? species(e) : Component.literal(e.name());
    }

    public static Component stage(CompanionRoster.Entry e) {
        return Component.translatable(e.alive() ? e.stage().key() : "companion.wizards_and_beasts.memorial");
    }

    /** The first {@code most} things it takes from the hand, its favourite first. */
    public static Component likes(CompanionRoster.Entry e, int most) {
        List<String> names = new ArrayList<>();
        for (String id : e.likes()) {
            Identifier item = Identifier.tryParse(id);
            if (names.size() < most && item != null && BuiltInRegistries.ITEM.containsKey(item)) {
                names.add(lower(Component.translatable(BuiltInRegistries.ITEM.getValue(item).getDescriptionId())));
            }
        }
        return Component.literal(String.join(", ", names));
    }

    /** Distance and direction in the reader's world; elsewhere, the name of the world it is in. */
    public static Component whereabouts(CompanionRoster.Entry e, @Nullable Player reader) {
        if (reader != null && reader.level().dimension().identifier().toString().equals(e.dimension())) {
            return Whereabouts.of(reader.position(), new Vec3(e.x() + 0.5, e.y(), e.z() + 0.5));
        }
        String path = e.dimension().substring(e.dimension().indexOf(':') + 1);
        return Component.literal(path.replace('_', ' ').replace('/', ' '));
    }

    /** What it is doing, and where when that is not at its owner's side: "waits, 120 blocks, north". */
    public static Component doing(CompanionRoster.Entry e, @Nullable Player reader) {
        if (!e.alive()) {
            return stage(e);
        }
        CompanionCommand mode = e.mode();
        String verb = !e.told() ? "free" : mode.getSerializedName();
        Component doing = Component.translatable(KEY + "doing." + verb);
        return e.told() && mode.keepsToOwner() ? doing
                : Component.translatable(KEY + "doing.at", doing, whereabouts(e, reader));
    }

    public static String lower(Component text) {
        return text.getString().toLowerCase(Locale.ROOT);
    }
}
