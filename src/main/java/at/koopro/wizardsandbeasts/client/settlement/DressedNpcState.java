package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.equipment.EquipmentType;
import at.koopro.wizardsandbeasts.equipment.WearableDefinitions;
import at.koopro.wizardsandbeasts.item.armor.CapeItem;
import at.koopro.wizardsandbeasts.item.armor.RobeHood;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** The humanoid state of somebody who wears the mod's own wardrobe without being a player. */
@NullMarked
public class DressedNpcState extends HumanoidRenderState {

    public List<ItemStack> worn = List.of();
    public @Nullable LivingEntity wearer;
    public boolean hat;
    public boolean cape;
    public boolean hood;

    public void wear(LivingEntity wearer, List<ItemStack> worn) {
        this.wearer = wearer;
        this.worn = worn;
        hat = false;
        cape = false;
        hood = false;
        for (ItemStack stack : worn) {
            hat |= WearableDefinitions.is(stack, EquipmentType.HEADWEAR);
            cape |= stack.getItem() instanceof CapeItem;
            hood |= RobeHood.isUp(stack);
        }
    }

    /** Hair stands half a pixel off the head and would come through a hat or a hood. */
    public boolean showsHair() {
        return !hat && !hood;
    }
}
