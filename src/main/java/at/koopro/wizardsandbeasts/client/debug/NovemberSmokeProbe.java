package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ToastAddEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Two real clients on one dedicated server, playing the November 2026 section of {@code ALPHA_SMOKE.md}. Development
 * only; inert unless {@code WB_NOV_SMOKE} is {@code a} or {@code b}, with {@code WB_NOV_SMOKE_ADDR} the server and
 * {@code WB_NOV_SMOKE_PEER} the other client's name.
 *
 * <p>Each role runs a queue of actions, one per tick when ready: commands, waits, waits for a chat line, screenshots
 * and sync tokens the two clients pass through chat. Everything a judge needs is logged on lines starting
 * {@code NovSmoke:}: chat and system lines, sounds from the mod's namespace, screens opening, toasts, and the
 * probe's own checks. Screenshots go to {@code screenshots/nov_<role>_<name>.png}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class NovemberSmokeProbe {

    private static final Logger LOGGER = LogUtils.getLogger();
    static final @Nullable String ROLE = FMLEnvironment.isProduction() ? null : System.getenv("WB_NOV_SMOKE");
    private static final String ADDR = System.getenv().getOrDefault("WB_NOV_SMOKE_ADDR", "127.0.0.1:25611");
    static final String PEER = System.getenv().getOrDefault("WB_NOV_SMOKE_PEER", "");

    private static boolean connecting;
    private static long joinedAt = -1L;
    private static final Deque<Action> QUEUE = new ArrayDeque<>();
    private static @Nullable Action current;
    private static long currentStartedAt;
    private static final List<String> CHAT = new ArrayList<>();
    private static final List<String> SYNCS = new ArrayList<>();
    private static String step = "-";

    private NovemberSmokeProbe() {}

    // --- logging --------------------------------------------------------------------------------------------------

    static void log(String fmt, Object... args) {
        LOGGER.info("NovSmoke: [" + ROLE + "] [" + step + "] " + fmt, args);
    }

    static void check(boolean ok, String what) {
        log("{} {}", ok ? "PASS" : "FAIL", what);
    }

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        if (ROLE == null) {
            return;
        }
        String text = event.getMessage().getString();
        synchronized (CHAT) {
            CHAT.add(text);
        }
        int at = text.indexOf("novsync:");
        if (at >= 0) {
            synchronized (SYNCS) {
                SYNCS.add(text.substring(at + "novsync:".length()).trim());
            }
        }
        log("chat{} {}", event instanceof ClientChatReceivedEvent.System s && s.isOverlay() ? "(bar)" : "", text);
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (ROLE == null || event.getOriginalSound() == null) {
            return;
        }
        Identifier id = event.getOriginalSound().getIdentifier();
        if (id.getNamespace().equals(WizardsAndBeastsMod.MODID) || id.getPath().startsWith("entity.parrot")
                || id.getPath().startsWith("entity.cat") || id.getPath().startsWith("entity.blaze")) {
            log("sound {}", id);
        }
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        if (ROLE != null && event.getNewScreen() != null) {
            log("screen {} \"{}\"", event.getNewScreen().getClass().getSimpleName(),
                    event.getNewScreen().getTitle().getString());
        }
    }

    @SubscribeEvent
    public static void onToast(ToastAddEvent event) {
        if (ROLE != null) {
            StringBuilder text = new StringBuilder();
            // Toasts keep their words in fields; read every Component (or list of them) so the log says what it said.
            for (Class<?> c = event.getToast().getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    try {
                        f.setAccessible(true);
                        Object v = f.get(event.getToast());
                        if (v instanceof net.minecraft.network.chat.Component comp) {
                            text.append(" | ").append(comp.getString());
                        } else if (v instanceof java.util.List<?> list) {
                            for (Object o : list) {
                                if (o instanceof net.minecraft.network.chat.Component comp) {
                                    text.append(" | ").append(comp.getString());
                                } else if (o instanceof net.minecraft.util.FormattedCharSequence seq) {
                                    StringBuilder b = new StringBuilder();
                                    seq.accept((i, style, cp) -> { b.appendCodePoint(cp); return true; });
                                    text.append(" | ").append(b);
                                }
                            }
                        }
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                        // a field we cannot read says nothing
                    }
                }
            }
            String said = text.toString();
            log("toast {}{}", event.getToast().getClass().getSimpleName(), said);
            synchronized (CHAT) {
                CHAT.add("[toast]" + said);
            }
        }
    }

    // --- the queue ------------------------------------------------------------------------------------------------

    /** One thing the script does. {@code ready} is polled each tick; when true, {@code run} fires once. */
    record Action(String label, Predicate<Long> ready, Consumer<Minecraft> run, long timeoutMs) {}

    static void step(String name) {
        QUEUE.add(new Action("step " + name, t -> true, mc -> {
            step = name;
            log("=== step {}", name);
        }, 0));
    }

    static void cmd(String command) {
        QUEUE.add(new Action("cmd " + command, t -> true, mc -> {
            log("> /{}", command);
            mc.player.connection.sendCommand(command);
        }, 0));
    }

    static void chatSay(String text) {
        QUEUE.add(new Action("say " + text, t -> true, mc -> mc.player.connection.sendChat(text), 0));
    }

    static void waitMs(long ms) {
        QUEUE.add(new Action("wait " + ms, t -> t >= ms, mc -> { }, 0));
    }

    static void run(String label, Consumer<Minecraft> body) {
        QUEUE.add(new Action(label, t -> true, mc -> {
            try {
                body.accept(mc);
            } catch (RuntimeException e) {
                log("FAIL {} threw {}", label, e.toString());
            }
        }, 0));
    }

    /** Waits until {@code test} holds (logs PASS) or the timeout passes (logs FAIL). */
    static void waitUntil(String what, long timeoutMs, Predicate<Minecraft> test) {
        QUEUE.add(new Action("until " + what, t -> {
            Minecraft mc = Minecraft.getInstance();
            boolean ok;
            try {
                ok = test.test(mc);
            } catch (RuntimeException e) {
                ok = false;
            }
            if (ok) {
                check(true, what);
                return true;
            }
            if (t >= timeoutMs) {
                check(false, what + " (timed out after " + timeoutMs + " ms)");
                return true;
            }
            return false;
        }, mc -> { }, timeoutMs));
    }

    /** Waits for a chat or system line matching {@code regex}, seen after this action started. */
    static void waitChat(String what, String regex, long timeoutMs) {
        Pattern p = Pattern.compile(regex);
        int[] from = {-1};
        QUEUE.add(new Action("chat " + what, t -> {
            synchronized (CHAT) {
                if (from[0] < 0) {
                    // Look back a little: a line can land while the action before this one is still running.
                    from[0] = Math.max(0, CHAT.size() - 6);
                }
                for (int i = from[0]; i < CHAT.size(); i++) {
                    if (p.matcher(CHAT.get(i)).find()) {
                        check(true, what + " <- \"" + CHAT.get(i) + "\"");
                        return true;
                    }
                }
            }
            if (t >= timeoutMs) {
                check(false, what + " (no line matching /" + regex + "/ in " + timeoutMs + " ms)");
                return true;
            }
            return false;
        }, mc -> { }, timeoutMs));
    }

    /** Tells the other client this one reached {@code token}. */
    static void signal(String token) {
        chatSay("novsync:" + ROLE + ":" + token);
    }

    /** Waits for the other client's {@code token}. */
    static void awaitPeer(String token, long timeoutMs) {
        String peerRole = "a".equals(ROLE) ? "b" : "a";
        String want = peerRole + ":" + token;
        QUEUE.add(new Action("await " + want, t -> {
            synchronized (SYNCS) {
                if (SYNCS.contains(want)) {
                    return true;
                }
            }
            if (t >= timeoutMs) {
                log("FAIL sync {} never came ({} ms)", want, timeoutMs);
                return true;
            }
            return false;
        }, mc -> { }, timeoutMs));
    }

    static void shot(String name) {
        QUEUE.add(new Action("shot " + name, t -> true, mc -> {
            String file = "nov_" + ROLE + "_" + name + ".png";
            Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), 1, c -> { });
            log("shot {}", file);
        }, 0));
    }

    /** The latest chat or system line matching {@code regex}, or null. */
    static @Nullable String lastChat(String regex) {
        Pattern p = Pattern.compile(regex);
        synchronized (CHAT) {
            for (int i = CHAT.size() - 1; i >= 0; i--) {
                if (p.matcher(CHAT.get(i)).find()) {
                    return CHAT.get(i);
                }
            }
        }
        return null;
    }

    // --- tick -----------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (ROLE == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!connecting && mc.screen instanceof TitleScreen) {
            connecting = true;
            ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(ADDR),
                    new ServerData("nov-smoke", ADDR, ServerData.Type.OTHER), false, null);
            log("connecting to {}", ADDR);
            return;
        }
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (mc.player.isDeadOrDying() && mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen) {
            log("FAIL player died; respawning");
            mc.player.respawn();
            mc.setScreen(null);
            return;
        }
        long now = System.currentTimeMillis();
        if (joinedAt < 0) {
            joinedAt = now;
            log("joined as {}", mc.player.getName().getString());
            if ("forms".equals(System.getenv("WB_NOV_SMOKE_SCRIPT"))) {
                FormWatchScript.build("a".equals(ROLE));
            } else {
                NovemberSmokeScript.build("a".equals(ROLE));
            }
            QUEUE.add(new Action("done", t -> true, m -> {
                step = "end";
                log("done");
                m.stop();
            }, 0));
        }
        if (current == null) {
            current = QUEUE.poll();
            currentStartedAt = now;
            if (current == null) {
                return;
            }
        }
        if (current.ready().test(now - currentStartedAt)) {
            Action fired = current;
            current = null;
            fired.run().accept(mc);
        }
    }
}
