package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.erised.ErisedClues;
import at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.creature.rules.CreatureRules;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** What travellers say, and what is said of them, that depends on how things stand. All of it is so. */
@NullMarked
public final class TravellerTalk {

    private static final String KEY = "traveller.wizards_and_beasts.";
    /** The most travellers an innkeeper bothers to name. */
    private static final int NAMED = 2;
    /** The ways an escaped man does not say what he did. */
    static final int GUILTS = 3;

    private TravellerTalk() {}

    /** A word on the weather or the hour, every other time there is one to say; null for a usual greeting. */
    public static @Nullable Component news(SettlementNpcEntity npc, long seed) {
        if (!Travellers.is(npc) || (seed & 1L) == 0L) {
            return null;
        }
        String role = role(npc);
        if (npc.level().isRainingAt(npc.blockPosition())) {
            return Component.translatable(KEY + "rain." + role);
        }
        return npc.level().dimension() == Level.OVERWORLD && npc.level().isDarkOutside()
                ? Component.translatable(KEY + "night." + role) : null;
    }

    /** The answer to a topic whose reply is not always the same, or null for the one in the role's file. */
    public static @Nullable Component answer(SettlementNpcEntity npc, ServerPlayer player, String topic) {
        return switch (role(npc) + "/" + topic) {
            case "keeper/road" -> onTheRoad(npc);
            case Road.MAGIZOOLOGIST + "/beast" -> beast(npc, player);
            case Road.ESCAPEE + "/guilt" -> Component.translatable(KEY + "escapee.guilt."
                    + Road.random(((ServerLevel) npc.level()).getSeed(), Cell.of(npc.blockPosition()),
                            Shifts.now(player.level().getServer()), 47).nextInt(GUILTS));
            default -> null;
        };
    }

    private static String role(SettlementNpcEntity npc) {
        return npc.roleId().substring(npc.roleId().indexOf(':') + 1);
    }

    /** Somebody on the road, and where from here. */
    record Sighting(String role, Road.Way way, double distance) {}

    /** Everybody in the square {@code here} lies in and the eight about it, nearest first. */
    static List<Sighting> sightings(ServerLevel level, BlockPos here, long shift) {
        List<Sighting> all = new ArrayList<>();
        Cell own = Cell.of(here);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Cell cell = new Cell(own.x() + x, own.z() + z);
                String role = Travellers.due(level, cell, shift);
                if (role != null) {
                    // Not in the world yet, they are somewhere in their square, and may be met anywhere in this one.
                    BlockPos seen = Travellers.whereabouts(cell);
                    BlockPos at = seen != null ? seen : cell.equals(own) ? here : cell.middle();
                    all.add(new Sighting(role, Road.Way.from(here, at), Math.sqrt(at.atY(0).distSqr(here.atY(0)))));
                }
            }
        }
        all.sort(Comparator.comparingDouble(Sighting::distance));
        return all;
    }

    private static Component onTheRoad(SettlementNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return Component.translatable(KEY + "road.indoors");
        }
        List<Sighting> near = sightings(level, npc.blockPosition(), Shifts.now(level.getServer()));
        if (near.isEmpty()) {
            return Component.translatable(KEY + "road.nobody");
        }
        List<Component> named = near.stream().limit(NAMED).<Component>map(one -> Component.translatable(
                KEY + "road.way." + one.way().id(), Component.translatable(KEY + "road.who." + one.role()))).toList();
        return named.size() == 1 ? Component.translatable(KEY + "road.one", named.get(0))
                : Component.translatable(KEY + "road.two", named.get(0), named.get(1));
    }

    /** One creature {@code player} has no page on, and a place it does live in. */
    static Component beast(SettlementNpcEntity npc, ServerPlayer player) {
        List<Component> known = new ArrayList<>();
        if (ModuleManager.isEnabled(Module.CREATURES) && ModuleManager.isEnabled(Module.BESTIARY)) {
            Map<EntityType<?>, Identifier> habitats = ErisedClues.habitats(player.level().getServer().overworld(), false);
            for (BestiaryEntry entry : BestiaryEntryRegistry.getAll()) {
                Identifier type = entry.entityType().orElse(null);
                if (type == null || !type.getNamespace().equals(WizardsAndBeastsMod.MODID)
                        || BestiaryDataHelper.getTier(player, entry.id()) != DiscoveryTier.UNKNOWN
                        || !CreatureRules.naturalSpawn(type.getPath())) {
                    continue;
                }
                Identifier biome = BuiltInRegistries.ENTITY_TYPE.getOptional(type).map(habitats::get).orElse(null);
                if (biome != null) {
                    known.add(Component.translatable(KEY + "beast.lives", Component.translatable(entry.displayNameKey()),
                            Component.translatable(biome.toLanguageKey("biome"))));
                }
            }
        }
        if (known.isEmpty()) {
            return Component.translatable(KEY + "beast.none");
        }
        // The same one all shift, so asking twice is no way through the whole book.
        return known.get(Road.random(player.getUUID().getLeastSignificantBits(), Cell.of(npc.blockPosition()),
                Shifts.now(player.level().getServer()), 42).nextInt(known.size()));
    }
}
