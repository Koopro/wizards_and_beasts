package at.koopro.wizardsandbeasts.creature.spawn;

import net.minecraft.world.entity.MobCategory;

/**
 * The spawn budget the mod's beasts share.
 *
 * <p>They used to be {@link MobCategory#CREATURE}, which is one budget of ten for every animal around a player. World
 * generation fills it with cows and sheep, and those never leave, so the game almost never tried to add a beast. World
 * generation did place some, but far from anyone, and the despawn rules deleted those before a player could arrive.
 *
 * <p>With a category of their own the beasts compete only with each other: up to ten around a player, tried every
 * twenty seconds like animals, and never made by world generation. The constant is added to the enum by
 * {@code META-INF/enumextensions.json}.
 */
public final class WildCategory {

    public static final MobCategory WILD = MobCategory.valueOf("WIZARDS_AND_BEASTS_WILD");

    private WildCategory() {}
}
