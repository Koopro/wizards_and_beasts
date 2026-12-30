package at.koopro.wizardsandbeasts.client.spell;

import at.koopro.wizardsandbeasts.registry.ModParticles;
import at.koopro.wizardsandbeasts.spell.core.SpellFamily;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import at.koopro.wizardsandbeasts.client.vfx.VfxBudget;
import at.koopro.wizardsandbeasts.network.spell.SpellVfxShapeS2CPayload;
import at.koopro.wizardsandbeasts.particle.ShapeLayout;

/**
 * The client-side sink for spell VFX, and the map of where to plug a new one in.
 *
 * <h2>Where per-spell look and sound come from</h2>
 * All four are already data-driven. A new spell that wants its own presentation almost never needs
 * Java — check this list before writing any:
 *
 * <table border="1">
 *   <caption>Plug points</caption>
 *   <tr><th>What</th><th>Where you author it</th><th>What reads it</th></tr>
 *   <tr>
 *     <td><b>Cast sound</b></td>
 *     <td>{@code "sound": { "id": …, "volume": …, "pitch": … }} in the spell JSON
 *         ({@code SpellDefinition.SoundDef}); Java spells set it on {@code SpellProperties.Builder.sound}</td>
 *     <td>{@code Spell.playSound}, called from {@code SpellExecutor.dispatchGeneric} — except for the
 *         two beam cast types, which own their audio for the length of the channel</td>
 *   </tr>
 *   <tr>
 *     <td><b>Trail particles</b></td>
 *     <td>{@code spellFamily} + {@code color} in the spell JSON</td>
 *     <td>{@code SpellProjectileEntity.tick}, tinting {@code ModParticles.tinted(family, argb)}.
 *         Emission rate is throttled by {@code Config.perfProfile}, so do not add an unthrottled
 *         per-tick emitter of your own</td>
 *   </tr>
 *   <tr>
 *     <td><b>Impact burst</b></td>
 *     <td>the same {@code spellFamily} + {@code color}</td>
 *     <td>server sends {@code SpellImpactBurstS2CPayload.sendToTracking(...)}; the client handler
 *         lands on {@link #spawnTintBurst}</td>
 *   </tr>
 *   <tr>
 *     <td><b>Beam look</b></td>
 *     <td>{@code visual.beam.BeamVisualDefaults} (authored), overridden per server from Control Center → Visuals
 *         ({@code BeamVisualService}, synced by {@code BeamVisualSyncS2CPayload}). The {@code client.wand}
 *         {@code BeamStyles}/{@code BeamSettings} cluster only feeds the legacy debug screen.</td>
 *     <td>{@code client.beam}, the only beam renderer</td>
 *   </tr>
 * </table>
 *
 * <h2>When Java really is needed</h2>
 * Write it here, not at the call site. Everything visible or audible about a spell reaches the client
 * through this class or {@code client.beam}, which is what keeps the client-only render types out of
 * {@code SpellClientPayloadHandlers} — that class is loaded <em>server</em>-side when the payload
 * registrar resolves its method references, so a client-only type named in its signatures would fail
 * verification on a dedicated server. Add a static method here and call it from a handler lambda.
 *
 * <p>A genuinely bespoke effect still needs a payload: put a bounded one in {@code network/spell},
 * register it in {@code ModNetworkSpells}, and keep the decision of <em>whether</em> it fires on the
 * server. The client is told what happened; it does not decide that anything did.
 */
public final class SpellVfxClient {

    private SpellVfxClient() {}

    /** Low-pitched bass note — audible cast-denied feedback, no world position. */
    public static void playDeniedFeedback() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5f));
    }

    public static void spawnTintBurst(Vec3 pos, SpellFamily family, int argb, int count, float spread) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        RandomSource rand = mc.level.random;
        // A hit gets one flash in the spell's colour first; a tiny burst (a wand-tip puff, a fizzle) does not.
        // The flash is outside the budget: it is the one particle that says "a hit landed here".
        if (count >= 10) {
            mc.level.addParticle(new at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions(
                    ModParticles.IMPACT_FLASH.get(), argb), pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
        }
        var opts = ModParticles.tinted(family, argb);
        int budgeted = VfxBudget.count(count, Math.min(count, 3), pos);
        for (int i = 0; i < budgeted; i++) {
            double ox = (rand.nextDouble() - 0.5) * spread * 2.0;
            double oy = (rand.nextDouble() - 0.5) * spread * 2.0;
            double oz = (rand.nextDouble() - 0.5) * spread * 2.0;
            mc.level.addParticle(opts, pos.x + ox, pos.y + oy, pos.z + oz, 0.0, 0.02, 0.0);
        }
    }

    /**
     * A flash in the spell's colour at the caster's wand tip as a cast is taken. Most self-cast charms (Episkey,
     * Reparo, Frigora, Arresto Momentum…) showed nothing at all when cast (spell showcase, 2026-11-12). Beams are
     * left out: their beam is the cast's mark, and a flash as the hold ends would read as a second spell.
     */
    public static void releaseFlash(int casterId, String spellId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(casterId) instanceof net.minecraft.world.entity.LivingEntity caster)) {
            return;
        }
        var spell = at.koopro.wizardsandbeasts.spell.core.Spells.byId(spellId);
        if (spell == null || spell.getProperties() == null) {
            return;
        }
        var type = spell.getProperties().getCastType();
        if (type == at.koopro.wizardsandbeasts.spell.core.CastType.BEAM_CHANNEL
                || type == at.koopro.wizardsandbeasts.spell.core.CastType.BEAM_LETHAL) {
            return;
        }
        // The strike payload arrives while the arm is still in the wind-up, so a flash now would sit where the wand was
        // gathered (above the shoulder), not where it points (seen 2026-11-13).
        CastChargeMotes.flashLater(caster.getId(), spell.getColor(),
                at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector.STRIKE_LANDED);
        at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector.release(spell.getId(), caster);
    }

    /** A stage of a spell's sequence, told by the server; the director gives it the spell's look. */
    public static void cue(at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload p) {
        at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector.cue(p.spellId(), p.stage(), p.pos(), p.normal(),
                p.scale(), p.argb(), p.entity());
    }

    /** The small release flash at a caster's current wand tip, now. */
    static void releaseFlashNow(net.minecraft.world.entity.LivingEntity caster, int argb) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 tip = at.koopro.wizardsandbeasts.client.beam.WandTipTracker.resolve(caster, 1.0f);
        mc.level.addParticle(new at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions(
                ModParticles.IMPACT_FLASH.get(), argb), tip.x, tip.y, tip.z, 0.0, 1.0, 0.0);
    }

    public static void spawnTintBeam(Vec3 from, Vec3 to, SpellFamily family, int argb) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        var opts = ModParticles.tinted(family, argb);
        double dist = from.distanceTo(to);
        if (dist < 0.02) {
            return;
        }
        int steps = VfxBudget.count(Math.max(10, (int) (dist * 14.0)), 10, from.lerp(to, 0.5));
        if (steps <= 0) {
            return;
        }
        RandomSource rand = mc.level.random;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            Vec3 p = from.lerp(to, t);
            double jitter = 0.025 + rand.nextDouble() * 0.03;
            double dx = (rand.nextDouble() - 0.5) * jitter;
            double dy = (rand.nextDouble() - 0.5) * jitter;
            double dz = (rand.nextDouble() - 0.5) * jitter;
            mc.level.addParticle(opts, p.x, p.y, p.z, dx, dy, dz);
        }
    }

    /**
     * Lays out a line, ring or shell the server sent as one packet, at as many points as this client's budget allows.
     * A shape keeps a minimum of points so its outline still reads when the budget is tight or the shape far off.
     */
    public static void spawnShape(SpellVfxShapeS2CPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        var level = mc.level;
        RandomSource rand = level.random;
        int min = Math.min(p.points(), Math.max(4, p.points() / 4));
        switch (p.shape()) {
            case LINE -> {
                int n = VfxBudget.count(p.points(), min, p.a().lerp(p.b(), 0.5));
                double j = p.jitter();
                ShapeLayout.line(p.a(), p.b(), n, (x, y, z) -> level.addParticle(p.particle(),
                        x + rand.nextGaussian() * j, y + rand.nextGaussian() * j, z + rand.nextGaussian() * j,
                        0.0, 0.0, 0.0));
            }
            case RING -> {
                int n = VfxBudget.count(p.points(), min, p.a());
                ShapeLayout.ring(p.a(), p.b(), p.radius(), n, p.phase(),
                        (x, y, z) -> level.addParticle(p.particle(), x, y, z, 0.0, 0.0, 0.0));
            }
            case SHELL -> {
                int n = VfxBudget.count(p.points(), min, p.a());
                ShapeLayout.shell(p.a(), p.radius(), n, p.phase(),
                        (x, y, z) -> level.addParticle(p.particle(), x, y, z, 0.0, 0.0, 0.0));
            }
        }
    }
}
