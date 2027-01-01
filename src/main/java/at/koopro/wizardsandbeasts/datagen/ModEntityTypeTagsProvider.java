package at.koopro.wizardsandbeasts.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.heritage.veela.VeelaAllure;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleTags;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Declares which module owns each entity type. The mod had no entity-type tag provider before this; the
 * one hand-authored entity tag ({@code dementors}) stays where it is in {@code src/main/resources}.
 *
 * <p>Only mobs are tagged. Spell projectiles, the Patronus and the Protego shield are deliberately left
 * untagged: they are transient effects a live cast owns, already gated at the cast site, and suppressing
 * their tick from a second place would only give a spell two ways to half-die.
 */
public class ModEntityTypeTagsProvider extends EntityTypeTagsProvider {

    public ModEntityTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, WizardsAndBeastsMod.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider lookupProvider) {
        var creatures = tag(ModuleTags.entityTypes(Module.CREATURES));
        for (var entity : ModCreatures.ENTITIES.values()) {
            creatures.add(entity.get());
        }
        creatures.add(
                ModEntities.GOBLIN_TELLER.get(), ModEntities.NIFFLER.get(), ModEntities.BABY_NIFFLER.get(),
                ModEntities.BOWTRUCKLE.get(), ModEntities.CORNISH_PIXIE.get(), ModEntities.THESTRAL.get(),
                ModEntities.PHOENIX.get(), ModEntities.AUGUREY.get(), ModEntities.MOONCALF.get(),
                ModEntities.STREELER.get(), ModEntities.RUNESPOOR.get(), ModEntities.HIDEBEHIND.get(),
                ModEntities.INFERIUS.get());

        tag(ModuleTags.entityTypes(Module.AZKABAN)).add(ModEntities.DEMENTOR.get());
        tag(ModuleTags.entityTypes(Module.SETTLEMENTS)).add(ModEntities.SETTLEMENT_NPC.get());
        tag(ModuleTags.entityTypes(Module.BROOM_FLIGHT)).add(ModEntities.BROOM.get());

        // People a Veela's allure reaches (VeelaAllure): those with a mind to lose. Beasts, the undead and
        // constructs are left out on purpose, and so are the mod's goblins, who have seen it all before.
        tag(VeelaAllure.SUSCEPTIBLE).add(
                EntityType.VILLAGER, EntityType.WANDERING_TRADER, EntityType.PILLAGER, EntityType.VINDICATOR,
                EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.WITCH, EntityType.PIGLIN, EntityType.PIGLIN_BRUTE);

        // Folk with a home, a post or a part in a case. In a jar or a spawner from another mod they would be lost to it.
        var folk = List.of(ModEntities.SETTLEMENT_NPC.get(), ModEntities.GOBLIN_TELLER.get(), ModEntities.OBLIVIATOR.get(),
                ModEntities.AUROR.get(), ModEntities.DARK_WIZARD.get(), ModEntities.SNATCHER.get(), ModEntities.POACHER.get(),
                ModEntities.WAGER_WARLOCK.get(), ModEntities.DEMENTOR.get());
        // And what a spell or a block puts there for as long as it lasts.
        var props = List.of(ModEntities.PATRONUS.get(), ModEntities.PROTEGO_SHIELD.get(), ModEntities.SPELL_CLASH.get(),
                ModEntities.BEAM.get(), ModEntities.FIENDFYRE.get(), ModEntities.KNIGHT_BUS.get(),
                ModEntities.FLYING_BOOK.get(), ModEntities.TURNING_STAIRCASE.get(), ModEntities.SEAT.get());
        for (EntityType<?> type : folk) {
            tag(Tags.EntityTypes.CAPTURING_NOT_SUPPORTED).add(type);
        }
        for (EntityType<?> type : props) {
            tag(Tags.EntityTypes.CAPTURING_NOT_SUPPORTED).add(type);
            tag(Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED).add(type);
        }
        for (var boats : at.koopro.wizardsandbeasts.registry.WoodBoats.ALL) {
            tag(EntityTypeTags.BOAT).add(boats.boat().get());
        }
    }
}
