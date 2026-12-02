package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

/** Reading and writing an ingredient's preparation on a stack. */
@NullMarked
public final class PrepStacks {

    private PrepStacks() {
    }

    /** The stack's form; {@link PrepForm#RAW} when it carries none. */
    public static PrepForm form(ItemStack stack) {
        PrepForm f = stack.get(ModDataComponents.PREP_FORM.get());
        return f == null ? PrepForm.RAW : f;
    }

    /** The stack's preparation quality, or -1 when it was not prepared by a hand (raw, bought, moon-picked). */
    public static int quality(ItemStack stack) {
        Integer q = stack.get(ModDataComponents.PREP_QUALITY.get());
        return q == null ? -1 : q;
    }

    /** One of {@code source}'s item, prepared. */
    public static ItemStack prepared(ItemStack source, PrepForm form, int quality) {
        ItemStack out = source.copyWithCount(1);
        out.set(ModDataComponents.PREP_FORM.get(), form);
        if (quality >= 0) out.set(ModDataComponents.PREP_QUALITY.get(), quality);
        else out.remove(ModDataComponents.PREP_QUALITY.get());
        return out;
    }
}
