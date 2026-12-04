package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import at.koopro.wizardsandbeasts.form.state.FormState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.PEER;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.awaitPeer;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.check;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.cmd;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.log;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.run;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.shot;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.signal;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.step;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.waitMs;
import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.waitUntil;

/**
 * Heritage remake P1.6: does a second player see a werewolf change, through the server, on their own client?
 * {@code WB_NOV_SMOKE_SCRIPT=forms} on both clients of the November probe.
 *
 * <p>A becomes a bitten wizard under a full moon and is changed by the moon (the admin "transform" verb starts the
 * ordinary MOON change). B stands six blocks away facing A and watches A's synced {@code FormState} and box: shifting
 * in, the wolf, and back to human at dawn.
 */
final class FormWatchScript {

    private FormWatchScript() {}

    static void build(boolean a) {
        if (a) {
            buildA();
        } else {
            buildB();
        }
    }

    private static void common() {
        run("pick wizardkind", mc -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new at.koopro.wizardsandbeasts.network.heritage.HeritageSelectC2SPayload("wizardkind",
                        "half_blood", "")));
        waitMs(2500);
        run("close ceremony", mc -> mc.setScreen(null));
    }

    private static void buildA() {
        step("A setup");
        common();
        cmd("gamerule spawn_monsters false");
        cmd("gamerule keep_inventory true");
        cmd("effect give @s minecraft:slow_falling 6 0 true");
        cmd("tp @s 0 150 0 -90 0");
        waitMs(3000);
        cmd("fill -8 149 -8 16 149 8 minecraft:stone");
        cmd("fill -8 150 -8 16 158 8 minecraft:air");
        cmd("tp @s 0 150 0 -90 0");
        cmd("wandb player heritage condition set " + Minecraft.getInstance().getUser().getName()
                + " lycanthropy/bitten");
        cmd("wandb player heritage werewolf moon");
        waitMs(2000);
        signal("ready");
        awaitPeer("watching", 120_000);

        step("A moon change");
        cmd("wandb player heritage werewolf transform " + Minecraft.getInstance().getUser().getName());
        waitMs(1200);
        run("A own state", mc -> log("A sees itself: {}", ClientFormStates.get(mc.player.getUUID())));
        shot("a_shifting_first_person");
        waitMs(4500);
        run("A settled", mc -> {
            FormState s = ClientFormStates.get(mc.player.getUUID());
            log("A sees itself: {} box {}x{}", s, mc.player.getBbWidth(), mc.player.getBbHeight());
            check(s.phase() == FormState.Phase.IN_FORM, "A's own client shows A in the wolf");
        });
        shot("a_wolf_first_person");
        signal("wolf");
        awaitPeer("seen_wolf", 60_000);

        step("A dawn");
        cmd("time set 1000");
        waitMs(5000);
        run("A human", mc -> check(!ClientFormStates.get(mc.player.getUUID()).transformed(),
                "dawn gave A the human body back"));
        signal("human");
        awaitPeer("seen_human", 60_000);

        // Heritage remake P8: a people's body and an Animagus change, seen from the other client too.
        step("A half-giant");
        String me = Minecraft.getInstance().getUser().getName();
        cmd("wandb player heritage condition clear " + me);
        cmd("wandb player heritage set " + me + " giant half_giant");
        waitMs(2500);
        run("A giant", mc -> log("A is {}x{}", mc.player.getBbWidth(), mc.player.getBbHeight()));
        signal("giant");
        awaitPeer("seen_giant", 60_000);

        step("A Animagus");
        cmd("wandb player heritage set " + me + " wizardkind half_blood");
        cmd("wandb magic animagus set " + me + " cat");
        waitMs(1500);
        cmd("wandb magic animagus transform");
        waitMs(3000);
        run("A cat", mc -> check(ClientFormStates.get(mc.player.getUUID()).form()
                .map(f -> f.getPath().equals("animagus_cat")).orElse(false), "A's own client shows A as the cat"));
        shot("a_cat_first_person");
        signal("cat");
        awaitPeer("seen_cat", 60_000);
    }

    private static void buildB() {
        step("B setup");
        common();
        awaitPeer("ready", 240_000);
        cmd("tp @s 6 150 0 90 8");
        waitMs(2500);
        run("B third person off", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        run("B sees A", mc -> check(peer(mc) != null, "B sees " + PEER));
        signal("watching");

        step("B watches the change");
        waitUntil("A starts shifting", 20_000, mc -> phaseOfPeer(mc) == FormState.Phase.SHIFTING_IN);
        run("B mid-shift", mc -> log("B sees A: {}", stateOfPeer(mc)));
        waitMs(600);
        shot("b_shift_early");
        waitMs(1700);
        shot("b_shift_late");
        waitUntil("A settles in the wolf", 15_000, mc -> phaseOfPeer(mc) == FormState.Phase.IN_FORM);
        waitMs(500);
        run("B wolf", mc -> {
            Player p = peer(mc);
            FormState s = stateOfPeer(mc);
            log("B sees A: {} box {}x{}", s, p == null ? -1 : p.getBbWidth(), p == null ? -1 : p.getBbHeight());
            check(s.form().map(f -> f.getPath().equals("werewolf")).orElse(false), "B's client has A as the werewolf");
            check(p != null && Math.abs(p.getBbHeight() - 2.34f) < 0.05f, "B's client gives A the wolf's box");
        });
        shot("b_wolf");
        awaitPeer("wolf", 30_000);
        signal("seen_wolf");

        step("B watches dawn");
        waitUntil("A back to human", 20_000, mc -> phaseOfPeer(mc) == FormState.Phase.HUMAN);
        waitMs(800);
        run("B human", mc -> {
            Player p = peer(mc);
            // A bitten wizard's human body is the legacy werewolf_human profile (1.89, 5 % taller), not 1.8.
            log("B sees A's human box {}x{}", p == null ? -1 : p.getBbWidth(), p == null ? -1 : p.getBbHeight());
            check(p != null && p.getBbHeight() < 2.0f, "B's client gives A a human box again");
        });
        shot("b_human_again");
        awaitPeer("human", 30_000);
        signal("seen_human");

        step("B watches the half-giant");
        awaitPeer("giant", 60_000);
        waitUntil("A at film height", 15_000, mc -> peer(mc) != null && Math.abs(peer(mc).getBbHeight() - 2.6f) < 0.05f);
        run("B giant", mc -> log("B sees A's box {}x{}", peer(mc).getBbWidth(), peer(mc).getBbHeight()));
        shot("b_half_giant");
        signal("seen_giant");

        step("B watches the Animagus");
        awaitPeer("cat", 60_000);
        waitUntil("A is the cat", 15_000, mc -> stateOfPeer(mc).form()
                .map(f -> f.getPath().equals("animagus_cat")).orElse(false)
                && phaseOfPeer(mc) == FormState.Phase.IN_FORM);
        waitMs(500);
        run("B cat", mc -> {
            Player p = peer(mc);
            log("B sees A: {} box {}x{}", stateOfPeer(mc), p.getBbWidth(), p.getBbHeight());
            check(Math.abs(p.getBbHeight() - 0.7f) < 0.05f, "B's client gives A the cat's box");
        });
        shot("b_cat");
        signal("seen_cat");
    }

    private static @Nullable Player peer(Minecraft mc) {
        if (mc.level == null) {
            return null;
        }
        for (Player p : mc.level.players()) {
            if (p.getName().getString().equals(PEER)) {
                return p;
            }
        }
        return null;
    }

    private static FormState stateOfPeer(Minecraft mc) {
        Player p = peer(mc);
        return p == null ? FormState.HUMAN : ClientFormStates.get(p.getUUID());
    }

    private static FormState.Phase phaseOfPeer(Minecraft mc) {
        return stateOfPeer(mc).phase();
    }
}
