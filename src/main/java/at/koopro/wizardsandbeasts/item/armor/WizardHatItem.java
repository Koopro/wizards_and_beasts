package at.koopro.wizardsandbeasts.item.armor;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.equipment.ArmorType;
import org.jspecify.annotations.Nullable;

/** Neutral pointed hat. Head slot, house-agnostic, and barely armour at all. */
public class WizardHatItem extends WizardArmorItem {

    public WizardHatItem(Properties properties) {
        super(properties, WizardArmorMaterials.WIZARD_HAT, ArmorType.HELMET, Wear.CURIO);
    }

    @Override
    protected String rendererClassName() {
        return "at.koopro.wizardsandbeasts.client.armor.WizardHatRenderer";
    }

    @Override
    public @Nullable Identifier defaultLivery() {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hat_black");
    }
}
