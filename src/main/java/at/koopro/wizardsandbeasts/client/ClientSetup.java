package at.koopro.wizardsandbeasts.client;

import at.koopro.wizardsandbeasts.client.beam.BeamEntityRenderer;
import at.koopro.wizardsandbeasts.client.broom.BroomRenderer;
import at.koopro.wizardsandbeasts.client.entity.ChocolateFrogRenderer;
import at.koopro.wizardsandbeasts.client.dummy.DuellingDummyRenderer;
import at.koopro.wizardsandbeasts.client.entity.DementorRenderer;
import at.koopro.wizardsandbeasts.client.entity.DragonRenderer;
import at.koopro.wizardsandbeasts.client.entity.GoblinRenderer;
import at.koopro.wizardsandbeasts.client.bestiary.niffler.NifflerPocketLayer;
import at.koopro.wizardsandbeasts.client.entity.ProtegoShieldRenderer;
import at.koopro.wizardsandbeasts.client.entity.WandmakerHatLayer;
import at.koopro.wizardsandbeasts.client.spell.PatronusRenderer;
import at.koopro.wizardsandbeasts.client.spell.SpellProjectileRenderer;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public class ClientSetup {

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // Its own model, not the item sprite: a spinning flat icon reads as loot on the floor,
        // and the whole point of this one is that it is getting away. See ChocolateFrogRenderer.
        event.registerEntityRenderer(ModEntities.CHOCOLATE_FROG.get(), ChocolateFrogRenderer::new);
        event.registerEntityRenderer(ModEntities.BROOM.get(), BroomRenderer::new);
        event.registerEntityRenderer(ModEntities.SPELL_PROJECTILE.get(), SpellProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.BEAM.get(), BeamEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.BEAST_HEX_PROJECTILE.get(), ThrownItemRenderer::new);
        // A rock the size of a giant's fist, and a gob small enough to miss.
        event.registerEntityRenderer(ModEntities.THROWN_BOULDER.get(), context -> new ThrownItemRenderer<>(context, 2.6f, false));
        event.registerEntityRenderer(ModEntities.CREATURE_SPIT.get(), context -> new ThrownItemRenderer<>(context, 0.6f, false));
        event.registerEntityRenderer(ModEntities.PATRONUS.get(), PatronusRenderer::new);
        event.registerEntityRenderer(ModEntities.PROTEGO_SHIELD.get(), ProtegoShieldRenderer::new);
        event.registerEntityRenderer(ModEntities.KNIGHT_BUS.get(),
                at.koopro.wizardsandbeasts.client.travel.KnightBusRenderer.provider());
        // Movie-style spell clash: jagged bolts drawn with the beam system's Lightning shape.
        event.registerEntityRenderer(ModEntities.SPELL_CLASH.get(),
                at.koopro.wizardsandbeasts.client.spell.clash.SpellClashRenderer::new);
        // Not `simple`: the goblin picks its geometry and texture from its synced Gringotts role.
        event.registerEntityRenderer(ModEntities.GOBLIN_TELLER.get(), GoblinRenderer.provider("goblin_teller"));
        event.registerEntityRenderer(ModEntities.NIFFLER.get(), at.koopro.wizardsandbeasts.client.entity.NifflerRenderer::new);
        event.registerEntityRenderer(ModEntities.BABY_NIFFLER.get(), at.koopro.wizardsandbeasts.client.entity.NifflerRenderer::baby);
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.PAINTING,
                at.koopro.wizardsandbeasts.client.artefact.portrait.PortraitRenderer::new);
        event.registerEntityRenderer(ModEntities.TURNING_STAIRCASE.get(),
                at.koopro.wizardsandbeasts.client.artefact.staircase.TurningStaircaseRenderer::new);
        event.registerEntityRenderer(ModEntities.FLYING_BOOK.get(), at.koopro.wizardsandbeasts.client.furniture.FlyingBookRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.FIENDFYRE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.OBLIVIATOR.get(),
                at.koopro.wizardsandbeasts.client.settlement.ObliviatorRenderer::new);
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.SETTLEMENT_POST.get(),
                at.koopro.wizardsandbeasts.client.settlement.ShopSignRenderer::new);
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.STORY_MARK.get(),
                at.koopro.wizardsandbeasts.client.story.StoryMarkRenderer::new);
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.FurnitureBlocks.MOVING_PROP.get(),
                context -> new at.koopro.wizardsandbeasts.client.furniture.MovingPropRenderer());
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.FurnitureBlocks.DISPLAY_CASE.get(),
                context -> new at.koopro.wizardsandbeasts.client.furniture.DisplayCaseRenderer());
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_DISPLAY.get(),
                context -> new at.koopro.wizardsandbeasts.client.wand.WandDisplayRenderer());
        event.registerEntityRenderer(ModEntities.DUELLING_DUMMY.get(), DuellingDummyRenderer::new);
        event.registerEntityRenderer(ModEntities.SETTLEMENT_NPC.get(),
                at.koopro.wizardsandbeasts.client.settlement.SettlementNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.AUROR.get(),
                at.koopro.wizardsandbeasts.client.settlement.WizardNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.DARK_WIZARD.get(),
                at.koopro.wizardsandbeasts.client.settlement.WizardNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.SNATCHER.get(),
                at.koopro.wizardsandbeasts.client.settlement.WizardNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.POACHER.get(),
                at.koopro.wizardsandbeasts.client.settlement.WizardNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.WAGER_WARLOCK.get(),
                at.koopro.wizardsandbeasts.client.settlement.WizardNpcRenderer::new);
        event.registerEntityRenderer(ModEntities.WIZARDING_THROWN.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.DEMENTOR.get(), DementorRenderer::new);
        event.registerEntityRenderer(ModEntities.INFERIUS.get(), at.koopro.wizardsandbeasts.client.entity.InferiusRenderer::new);
        event.registerEntityRenderer(ModEntities.BOWTRUCKLE.get(), at.koopro.wizardsandbeasts.client.entity.BowtruckleRenderer::new);
        event.registerEntityRenderer(ModEntities.CORNISH_PIXIE.get(), GeoRendererHelper.simple("cornish_pixie"));
        event.registerEntityRenderer(ModEntities.THESTRAL.get(), at.koopro.wizardsandbeasts.client.entity.ThestralRenderer::new);
        event.registerEntityRenderer(ModEntities.PHOENIX.get(), at.koopro.wizardsandbeasts.client.entity.PhoenixRenderer::new);
        event.registerEntityRenderer(ModEntities.AUGUREY.get(), GeoRendererHelper.simple("augurey"));
        event.registerEntityRenderer(ModEntities.MOONCALF.get(), GeoRendererHelper.simple("mooncalf"));
        event.registerEntityRenderer(ModEntities.STREELER.get(), at.koopro.wizardsandbeasts.client.entity.StreelerRenderer::new);
        event.registerEntityRenderer(ModEntities.RUNESPOOR.get(), GeoRendererHelper.simple("runespoor"));
        event.registerEntityRenderer(ModEntities.HIDEBEHIND.get(), GeoRendererHelper.simple("hidebehind"));

        // Tent preview harness — exterior geometry only, see documentation/AUDIT_PUNCHLIST.md "Tent Models".
        // Margins are generous cubes around the anchor block; grand tent gets more for its turret/flagpole height.
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.TENT_CANVAS.get(),
                GeoRendererHelper.simpleBlock("tent_canvas", 2.5));
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.TENT_GRAND.get(),
                GeoRendererHelper.simpleBlock("tent_grand", 4.0));

        // The cauldron is drawn entirely by its rig — the block is RenderShape.INVISIBLE — with the brew tinted by
        // the pot's last step (brewing remake P4).
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.CAULDRON.get(),
                context -> new at.koopro.wizardsandbeasts.client.brew.CauldronRenderer<>());

        // Diagon Alley's archway: each brick drawn by its renderer so it can fold away (the block is INVISIBLE).
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.DIAGON_ARCHWAY.get(),
                context -> new at.koopro.wizardsandbeasts.client.diagon.DiagonArchwayRenderer());

        // The veil of the Death Chamber: one cloth and its mist over the whole arch (the blocks are INVISIBLE).
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.DEATH_VEIL.get(),
                context -> new at.koopro.wizardsandbeasts.client.ministry.veil.DeathVeilRenderer());

        // House banners are waving cloth rebuilt every frame — the block itself is RenderShape.INVISIBLE.
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.HOUSE_BANNER.get(),
                context -> new at.koopro.wizardsandbeasts.client.banner.HouseBannerRenderer());

        // The two-block bench, drawn whole from its working part; a cramped (solo) bench without its side half.
        event.registerBlockEntityRenderer(
                at.koopro.wizardsandbeasts.registry.ModBlockEntities.WANDMAKERS_BENCH.get(),
                context -> new at.koopro.wizardsandbeasts.client.wand.WandmakersBenchRenderer<>());

        // Trunks and Newt's Case: two rigs and five sheets behind one block entity type, picked per block, as
        // the cauldron's metals are. The block is RenderShape.INVISIBLE; one margin block clears the open lid.
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.TRUNK.get(),
                GeoRendererHelper.simpleBlock(at.koopro.wizardsandbeasts.client.trunk.TrunkGeoModel::new, 1.0));

        // Station rigs (tools/station_rigs.py). The configurator and the cabinet draw the whole block (both are
        // RenderShape.INVISIBLE; the cabinet two blocks tall from its lower half). The Floo roar is an overlay on the
        // baked hearth, empty until a traveller leaves or arrives, and glows.
        // Animated set dressing: one type per block, each drawing its rig with its own sheet.
        at.koopro.wizardsandbeasts.registry.DecoBlocks.TYPES.forEach((id, type) ->
                event.registerBlockEntityRenderer(type.get(), GeoRendererHelper.simpleBlock(GeoRendererHelper.rig(
                        "deco/" + at.koopro.wizardsandbeasts.registry.DecoBlocks.RIGS.get(id), "deco/" + id), 1.0)));
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.POCKET_CONFIGURATOR.get(),
                GeoRendererHelper.simpleBlock(GeoRendererHelper.rig("pocket_configurator", "pocket_configurator_rig"), 1.0));
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.VANISHING_CABINET.get(),
                GeoRendererHelper.simpleBlock(GeoRendererHelper.rig("vanishing_cabinet", "vanishing_cabinet_rig"), 2.0));
        event.registerBlockEntityRenderer(at.koopro.wizardsandbeasts.registry.ModBlockEntities.FLOO_GRATE.get(),
                at.koopro.wizardsandbeasts.client.floo.FlooGrateRenderer::new);

        // Generic data-driven creatures: one simple GeckoLib renderer per creature, keyed by id.
        // The ten dragon breeds get the breed-aware DragonRenderer (render-state scale + flame tint).
        for (at.koopro.wizardsandbeasts.registry.ModCreatures.Spec spec
                : at.koopro.wizardsandbeasts.registry.ModCreatures.MANIFEST) {
            var type = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get(spec.id()).get();
            if (at.koopro.wizardsandbeasts.registry.ModCreatures.DRAGON_IDS.contains(spec.id())) {
                event.registerEntityRenderer(type, DragonRenderer.provider(spec.id()));
            } else if ("hippogriff".equals(spec.id())) {
                event.registerEntityRenderer(type,
                        context -> new at.koopro.wizardsandbeasts.client.entity.HippogriffRenderer<>(context));
            } else if ("basilisk".equals(spec.id())) {
                event.registerEntityRenderer(type, at.koopro.wizardsandbeasts.client.entity.BasiliskRenderer.provider());
            } else if ("boggart".equals(spec.id())) {
                // BoggartDread: drawn as the fear of whoever faces it (a synced Guise), or its own shadow.
                event.registerEntityRenderer(type,
                        at.koopro.wizardsandbeasts.client.entity.GuiseBeastRenderer.provider(spec.id()));
            } else if ("kelpie".equals(spec.id())) {
                // LureDisguise: swaps model + texture between the tame-horse guise and the true form.
                event.registerEntityRenderer(type,
                        context -> new at.koopro.wizardsandbeasts.client.entity.KelpieRenderer<>(context));
            } else {
                // Tint-aware renderer (an opaque white tint = identical to simple).
                event.registerEntityRenderer(type,
                        at.koopro.wizardsandbeasts.client.entity.TintedBeastRenderer.provider(spec.id()));
            }
        }
    }

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        // Ollivander is a vanilla villager wearing a mod profession, so his hat has to be hung on
        // the renderer Minecraft already built — a profession skin can only repaint cubes the
        // villager model already has, and none of them is a cone.
        VillagerRenderer villagerRenderer = event.getRenderer(EntityType.VILLAGER);
        if (villagerRenderer != null) {
            villagerRenderer.addLayer(new WandmakerHatLayer(villagerRenderer));
        }

        for (var skin : event.getSkins()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new NifflerPocketLayer(renderer));
                renderer.addLayer(
                        new at.koopro.wizardsandbeasts.client.gillyweed.GillyweedTintLayer(renderer));
                renderer.addLayer(
                        new at.koopro.wizardsandbeasts.client.floo.FlooFlameTintLayer(renderer));
                renderer.addLayer(new at.koopro.wizardsandbeasts.client.heritage.MetamorphHairLayer(renderer));
                renderer.addLayer(new at.koopro.wizardsandbeasts.client.heritage.AnimagusMishapLayer(renderer));
            }
        }
    }
}
