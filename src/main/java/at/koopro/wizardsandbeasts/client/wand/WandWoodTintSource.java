package at.koopro.wizardsandbeasts.client.wand;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.wand.WandAppearance;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Colours a wand blank by the wood it was carved from, with the same tint the finished wand uses
 * ({@link WandAppearance#woodTint}). The icon is painted in greys for it. A blank with no wood (from before
 * 2026-12-26) shows the plain brown it always had.
 */
public record WandWoodTintSource() implements ItemTintSource {

    /** Registry id; must match the {@code type} written in {@code assets/.../items/wand_blank.json}. */
    public static final Identifier ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wand_wood");

    public static final MapCodec<WandWoodTintSource> MAP_CODEC = MapCodec.unit(new WandWoodTintSource());

    public static void register(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(ID, MAP_CODEC);
    }

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder) {
        return ARGB.opaque(WandAppearance.woodTint(level == null ? null : level.registryAccess(), stack));
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
