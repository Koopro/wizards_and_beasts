package at.koopro.wizardsandbeasts.spell.impl;

import at.koopro.wizardsandbeasts.spell.core.*;
import at.koopro.wizardsandbeasts.spell.cast.*;
import at.koopro.wizardsandbeasts.spell.lib.*;
import at.koopro.wizardsandbeasts.spell.beam.*;

public class Imperio extends Spell {

    public Imperio() {
        super("imperio", "Imperio", SpellCategory.DARK_ARTS, 260, 0.0f, 0xFF9900FF);
    }

    @Override
    protected SpellProperties buildProperties() {
        return SpellProperties.targeted(7.0f)
                .controlsMob(150)
                .sound(at.koopro.wizardsandbeasts.registry.ModSounds.SPELL_CAST_DARK.get(), 0.6f, 1.2f)
                .build();
    }

    @Override
    protected SpellRequirement buildRequirement() {
        return SpellRequirement.proficiency("stupefy", Proficiency.MASTERED);
    }
}
