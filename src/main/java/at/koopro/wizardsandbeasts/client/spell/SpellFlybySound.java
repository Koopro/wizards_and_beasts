package at.koopro.wizardsandbeasts.client.spell;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A bolt that passes close to you whizzes. The caster never hears it (the cast already spoke for them) and nor does
 * anyone it misses by a wide margin; the person a curse only just missed does, once per bolt.
 *
 * <p>Entirely on this client: the projectile is already tracked here, so the test is one box query around the
 * listener per tick and nothing travels over the network. A bolt that hits you is not a fly-by, and its impact voice
 * plays instead; the sound is skipped when the bolt's path this tick ends within half a block of your eyes.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class SpellFlybySound {

    /** How close a bolt's path must come to the listener's eyes, in blocks. */
    static final double NEAR = 2.5;
    /** Closer than this at the end of the step means the bolt is arriving, not passing. */
    static final double ARRIVING = 0.5;

    private static final IntSet HEARD = new IntOpenHashSet();

    private SpellFlybySound() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            if (mc.level == null) {
                HEARD.clear();
            }
            return;
        }
        Vec3 ear = mc.player.getEyePosition();
        AABB around = new AABB(ear, ear).inflate(NEAR + 4.0);
        IntSet seen = new IntOpenHashSet();
        for (SpellProjectileEntity bolt : mc.level.getEntitiesOfClass(SpellProjectileEntity.class, around)) {
            int id = bolt.getId();
            seen.add(id);
            if (HEARD.contains(id) || bolt.getOwner() == mc.player) {
                continue;
            }
            Vec3 from = new Vec3(bolt.xOld, bolt.yOld, bolt.zOld);
            Vec3 to = bolt.position();
            if (passesBy(from, to, ear)) {
                HEARD.add(id);
                mc.level.playLocalSound(to.x, to.y, to.z, ModSounds.SPELL_FLYBY.get(), SoundSource.PLAYERS,
                        0.8f, 0.9f + mc.level.random.nextFloat() * 0.2f, false);
            }
        }
        HEARD.retainAll(seen);
    }

    /** Whether the step {@code from -> to} comes within {@link #NEAR} of {@code ear} without arriving at it. */
    static boolean passesBy(Vec3 from, Vec3 to, Vec3 ear) {
        if (to.distanceTo(ear) < ARRIVING) {
            return false;
        }
        return closestDistance(from, to, ear) <= NEAR;
    }

    /** Distance from {@code p} to the segment {@code a -> b}. */
    static double closestDistance(Vec3 a, Vec3 b, Vec3 p) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        if (len2 < 1.0e-9) {
            return a.distanceTo(p);
        }
        double t = Math.max(0.0, Math.min(1.0, p.subtract(a).dot(ab) / len2));
        return a.add(ab.scale(t)).distanceTo(p);
    }
}
