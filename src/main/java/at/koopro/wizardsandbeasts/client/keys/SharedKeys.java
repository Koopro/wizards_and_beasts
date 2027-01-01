package at.koopro.wizardsandbeasts.client.keys;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Gets out of the way when another mod uses one of this mod's keys.
 *
 * <p>The game runs every binding on a key, so with Iris installed the skill tree's {@code K} also switches the shaders
 * off, and {@code J} opens the planner and JourneyMap's map on top of each other. Once, when such a pair is first seen
 * and neither side has been changed by the player, this mod's binding moves to Alt and the same key. The player is told
 * in chat, and can change it like any other key.
 *
 * <p>Curios is the exception. It is always installed, its one key opens this mod's wardrobe, and it shares {@code G}
 * with the spell menu: there it is Curios' key that moves.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class SharedKeys {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String OWN = "key." + WizardsAndBeastsMod.MODID + ".";
    private static final String CURIOS = "key.curios.open.desc";
    private static final String MEMORY = WizardsAndBeastsMod.MODID + "-moved-keys.txt";

    private static List<KeyMapping> untold = List.of();

    private SharedKeys() {}

    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> separate(Minecraft.getInstance().options.keyMappings));
    }

    private static void separate(KeyMapping[] mappings) {
        Map<String, KeyMapping> byName = new HashMap<>();
        List<SharedKeyPlan.Binding> bindings = new ArrayList<>();
        Set<String> altTaken = new HashSet<>();
        Set<KeyMapping> vanilla = vanillaKeys();
        for (KeyMapping mapping : mappings) {
            String key = mapping.getKey().getName();
            if (vanilla.contains(mapping) || mapping.isUnbound() || !mapping.getKeyConflictContext().conflicts(KeyConflictContext.IN_GAME)) {
                continue;
            }
            if (mapping.getKeyModifier() == KeyModifier.ALT) {
                altTaken.add(key);
            }
            byName.put(mapping.getName(), mapping);
            bindings.add(new SharedKeyPlan.Binding(mapping.getName(), key, mapping.getName().startsWith(OWN),
                    mapping.isDefault() && mapping.getKeyModifier() == KeyModifier.NONE));
        }
        // Curios' key counts as ours, and the keys of ours it meets as somebody else's.
        List<SharedKeyPlan.Binding> wardrobe = bindings.stream()
                .map(b -> new SharedKeyPlan.Binding(b.name(), b.key(), b.name().equals(CURIOS), b.untouched()))
                .toList();

        Path file = FMLPaths.CONFIGDIR.get().resolve(MEMORY);
        Set<String> settled = new TreeSet<>(read(file));
        List<SharedKeyPlan.Move> moves = new ArrayList<>(SharedKeyPlan.of(wardrobe, settled, altTaken));
        moves.forEach(move -> altTaken.add(move.key()));
        bindings.removeIf(b -> b.name().equals(CURIOS));
        moves.addAll(SharedKeyPlan.of(bindings, settled, altTaken));
        if (moves.isEmpty()) {
            return;
        }

        List<KeyMapping> moved = new ArrayList<>();
        for (SharedKeyPlan.Move move : moves) {
            KeyMapping mapping = byName.get(move.mine());
            InputConstants.Key key = mapping.getKey();
            mapping.setKeyModifierAndCode(KeyModifier.ALT, key);
            moved.add(mapping);
            settled.add(move.memory());
            LOGGER.info("{} shares {} with {}: moved to Alt", move.mine(), move.key(), move.other());
        }
        KeyMapping.resetMapping();
        // Without the note the move would be made again after the player has undone it, so no note, no saved move.
        if (write(file, settled)) {
            Minecraft.getInstance().options.save();
        }
        untold = moved;
    }

    /**
     * The game's own bindings. Most that share a letter with one of ours only work together with F3 or in the creative
     * inventory, and what else there is was known when our keys were chosen.
     */
    private static Set<KeyMapping> vanillaKeys() {
        Set<KeyMapping> keys = new HashSet<>();
        try {
            for (Field field : Options.class.getFields()) {
                switch (field.get(Minecraft.getInstance().options)) {
                    case KeyMapping key -> keys.add(key);
                    case KeyMapping[] several when !field.getName().equals("keyMappings") -> keys.addAll(List.of(several));
                    case null, default -> { }
                }
            }
        } catch (IllegalAccessException e) {
            LOGGER.warn("Cannot tell the game's own keys from those of mods", e);
        }
        return keys;
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (untold.isEmpty()) {
            return;
        }
        MutableComponent list = Component.empty();
        for (KeyMapping mapping : untold) {
            list.append("\n  ").append(Component.translatable(mapping.getName())).append(": ")
                    .append(mapping.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.GOLD));
        }
        event.getPlayer().displayClientMessage(
                Component.translatable("message." + WizardsAndBeastsMod.MODID + ".keys_moved").append(list), false);
        untold = List.of();
    }

    private static List<String> read(Path file) {
        try {
            return Files.exists(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException e) {
            LOGGER.warn("Cannot read {}", file, e);
            return List.of();
        }
    }

    private static boolean write(Path file, Set<String> lines) {
        try {
            Files.write(file, lines);
            return true;
        } catch (IOException e) {
            LOGGER.warn("Cannot write {}", file, e);
            return false;
        }
    }
}
