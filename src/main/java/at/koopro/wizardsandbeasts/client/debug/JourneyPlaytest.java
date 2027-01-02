package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.StreamSupport;

/**
 * Lets a survival world be played from outside, one order at a time, with a player's means only: keys, the mouse and
 * the open screen. Nothing here reaches the server, gives an item or runs a command, and the world is made without
 * cheats, so what a run achieves a player can achieve.
 *
 * <p>{@code info} and {@code find} read what this client already holds, which can be more than is in view. A report on
 * a run must say where they were used to find the way.
 *
 * <p>Development only, inert unless {@code WB_JOURNEY} names a directory. Orders are the lines of {@code play.cmd}
 * there, the first line a number that changes each time; the answers go to {@code play.ack} under the same number.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class JourneyPlaytest {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String DIR = FMLEnvironment.isProduction() ? null : System.getenv("WB_JOURNEY");

    private static boolean started;
    private static volatile long clientTicks;
    private static volatile CountDownLatch frame;
    private static volatile Path frameFile;

    private JourneyPlaytest() {}

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    // -- plumbing ----------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (DIR == null || started || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        started = true;
        mc().options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc().getWindow().handle(), 1280, 720);
        Thread thread = new Thread(JourneyPlaytest::listen, "wb-journey");
        thread.setDaemon(true);
        thread.start();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        clientTicks++;
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        CountDownLatch written = frame;
        if (written == null) {
            return;
        }
        frame = null;
        Path file = frameFile;
        Screenshot.takeScreenshot(mc().getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Journey: cannot write {}", file, e);
            } finally {
                written.countDown();
            }
        }));
    }

    private static void listen() {
        Path dir = Path.of(DIR);
        Path orders = dir.resolve("play.cmd");
        String last = "";
        while (true) {
            sleep(50);
            List<String> lines;
            try {
                if (!Files.exists(orders)) {
                    continue;
                }
                lines = Files.readAllLines(orders, StandardCharsets.UTF_8);
            } catch (IOException e) {
                continue;
            }
            if (lines.isEmpty() || lines.getFirst().equals(last)) {
                continue;
            }
            last = lines.getFirst();
            StringBuilder answer = new StringBuilder(last).append('\n');
            for (String line : lines.subList(1, lines.size())) {
                if (line.isBlank()) {
                    continue;
                }
                answer.append("> ").append(line).append('\n');
                try {
                    answer.append(obey(line.trim())).append('\n');
                } catch (Exception e) {
                    answer.append("ERROR ").append(e).append('\n');
                    LOGGER.error("Journey: {} failed", line, e);
                    break;
                }
            }
            try {
                Path temporary = dir.resolve("play.ack.tmp");
                Files.writeString(temporary, answer, StandardCharsets.UTF_8);
                Files.move(temporary, dir.resolve("play.ack"), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                LOGGER.error("Journey: cannot answer", e);
            }
        }
    }

    private static <T> T client(Callable<T> job) {
        CompletableFuture<T> done = new CompletableFuture<>();
        mc().execute(() -> {
            try {
                done.complete(job.call());
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        try {
            return done.get(300, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void ticks(int count) {
        long until = clientTicks + count;
        long giveUp = System.currentTimeMillis() + 50L * count + 60_000L;
        while (clientTicks < until && System.currentTimeMillis() < giveUp) {
            sleep(10);
        }
    }

    // -- orders ------------------------------------------------------------------------------------------

    private static String obey(String line) throws Exception {
        String[] w = line.split(" ");
        switch (w[0]) {
            case "world" -> {
                return world(w[1], Long.parseLong(w[2]));
            }
            case "wait" -> ticks(Integer.parseInt(w[1]));
            case "shot" -> shot(w[1]);
            case "info" -> {
                return client(JourneyPlaytest::info);
            }
            case "beasts" -> {
                return client(() -> beasts(Double.parseDouble(w[1])));
            }
            case "find" -> {
                return client(() -> find(w[1], Integer.parseInt(w[2])));
            }
            case "look" -> look(Float.parseFloat(w[1]), Float.parseFloat(w[2]));
            case "aim" -> aim(new Vec3(Double.parseDouble(w[1]), Double.parseDouble(w[2]), Double.parseDouble(w[3])));
            case "hot" -> tap(mc().options.keyHotbarSlots[Integer.parseInt(w[1]) - 1]);
            case "tap" -> tap(key(w[1]));
            case "hold" -> hold(Integer.parseInt(w[1]), java.util.Arrays.stream(w).skip(2).map(JourneyPlaytest::key).toList());
            case "goto" -> {
                return walk(Double.parseDouble(w[1]), Double.parseDouble(w[2]), w.length > 3 ? Integer.parseInt(w[3]) : 600);
            }
            case "way" -> {
                return way(new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])));
            }
            case "speak" -> {
                return speak(line.substring(6));
            }
            case "mine" -> {
                return mine(new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])));
            }
            case "click" -> click(Double.parseDouble(w[1]), Double.parseDouble(w[2]), w.length > 3 ? Integer.parseInt(w[3]) : 0,
                    w.length > 4 ? Integer.parseInt(w[4]) : 0);
            case "slot" -> {
                return slot(Integer.parseInt(w[1]), w.length > 2 ? Integer.parseInt(w[2]) : 0, w.length > 3 ? Integer.parseInt(w[3]) : 0);
            }
            case "drag" -> drag(java.util.Arrays.stream(w).skip(1).mapToDouble(Double::parseDouble).toArray());
            case "scroll" -> client(() -> mc().screen.mouseScrolled(Double.parseDouble(w[1]), Double.parseDouble(w[2]), 0,
                    Double.parseDouble(w[3])));
            case "key" -> client(() -> mc().screen.keyPressed(new KeyEvent(Integer.parseInt(w[1]), 0, 0)));
            case "type" -> {
                for (char c : line.substring(5).toCharArray()) {
                    client(() -> mc().screen.charTyped(new CharacterEvent(c, 0)));
                }
            }
            case "esc" -> client(() -> {
                if (mc().screen != null) {
                    mc().screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0));
                }
                return null;
            });
            case "quit" -> client(() -> {
                mc().stop();
                return null;
            });
            default -> {
                return "unknown";
            }
        }
        ticks(2);
        return "ok";
    }

    private static String world(String name, long seed) {
        mc().execute(() -> {
            if (mc().getLevelSource().levelExists(name)) {
                mc().createWorldOpenFlows().openWorld(name, () -> LOGGER.error("Journey: the world would not open"));
            } else {
                mc().createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.SURVIVAL, false,
                        Difficulty.NORMAL, false, new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()),
                        WorldDataConfiguration.DEFAULT), new WorldOptions(seed, true, false),
                        WorldPresets::createNormalWorldDimensions, new TitleScreen());
            }
        });
        for (int i = 0; i < 700; i++) {
            sleep(100);
            if (client(() -> mc().player != null && mc().level != null)) {
                ticks(100);
                return client(JourneyPlaytest::info);
            }
            client(() -> {
                Screen screen = mc().screen;
                if (screen != null && !(screen instanceof TitleScreen)) {
                    for (GuiEventListener child : screen.children()) {
                        if (child instanceof Button button && button.getMessage().getString()
                                .matches("(?i).*(proceed|continue|yes|don't back|without backup|know what).*")) {
                            button.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                            break;
                        }
                    }
                }
                return null;
            });
        }
        return "no world, screen " + client(() -> mc().screen == null ? "none" : mc().screen.getClass().getSimpleName()
                + " " + mc().screen.getTitle().getString());
    }

    /** Everything alive within {@code reach}, as the client knows it: for measuring a fight, not for winning it. */
    private static String beasts(double reach) {
        StringBuilder out = new StringBuilder(String.format("own health %.1f", mc().player.getHealth()));
        for (net.minecraft.world.entity.LivingEntity beast : mc().level.getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, mc().player.getBoundingBox().inflate(reach),
                beast -> beast != mc().player)) {
            out.append(String.format("%n%s at %.1f %.1f %.1f, health %.1f of %.1f, width %.1f, facing %.0f, %.1f away",
                    beast.getName().getString(), beast.getX(), beast.getY(), beast.getZ(), beast.getHealth(),
                    beast.getMaxHealth(), beast.getBbWidth(), beast.getYHeadRot(), beast.distanceTo(mc().player)));
            net.minecraft.world.entity.Entity there = mc().getSingleplayerServer() == null ? null
                    : mc().getSingleplayerServer().getLevel(mc().level.dimension()).getEntity(beast.getUUID());
            if (there != null) {
                out.append(String.format(", server has it at %.1f %.1f %.1f", there.getX(), there.getY(), there.getZ()));
            }
        }
        return out.toString();
    }

    private static void shot(String name) {
        sleep(250);
        CountDownLatch written = new CountDownLatch(1);
        frameFile = Path.of(DIR, "shots", name + ".png");
        frame = written;
        try {
            written.await(60, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyMapping key(String name) {
        for (KeyMapping mapping : mc().options.keyMappings) {
            if (mapping.getName().equals(name) || mapping.getName().endsWith("." + name)) {
                return mapping;
            }
        }
        throw new IllegalArgumentException("no key " + name);
    }

    /** The window is on a desktop nobody sees, so the game never takes the mouse; held attack is ignored without it. */
    private static void grab() throws ReflectiveOperationException {
        Field field = mc().mouseHandler.getClass().getDeclaredField("mouseGrabbed");
        field.setAccessible(true);
        field.set(mc().mouseHandler, mc().screen == null);
    }

    private static void tap(KeyMapping mapping) {
        client(() -> {
            grab();
            KeyMapping.click(mapping.getKey());
            return null;
        });
        ticks(3);
    }

    private static void hold(int count, List<KeyMapping> mappings) {
        client(() -> {
            grab();
            for (KeyMapping mapping : mappings) {
                mapping.setDown(true);
                KeyMapping.click(mapping.getKey());
            }
            return null;
        });
        ticks(count);
        client(() -> {
            mappings.forEach(mapping -> mapping.setDown(false));
            return null;
        });
    }

    private static void look(float yaw, float pitch) {
        client(() -> {
            mc().player.setYRot(yaw);
            mc().player.setYHeadRot(yaw);
            mc().player.setXRot(pitch);
            return null;
        });
        ticks(3);
    }

    private static void aim(Vec3 at) {
        Vec3 eye = client(() -> mc().player.getEyePosition());
        double dx = at.x - eye.x;
        double dz = at.z - eye.z;
        look((float) Math.toDegrees(Math.atan2(-dx, dz)),
                (float) -Math.toDegrees(Math.atan2(at.y - eye.y, Math.sqrt(dx * dx + dz * dz))));
    }

    /** Straight towards a place, jumping where it is stuck or swimming. It knows no way round anything. */
    private static String walk(double x, double z, int most) {
        return walk(x, z, most, 1.0);
    }

    private static String walk(double x, double z, int most, double near) {
        long end = clientTicks + most;
        Vec3 before = client(() -> mc().player.position());
        boolean there = false;
        boolean jump = false;
        while (clientTicks < end && client(() -> mc().screen == null && mc().player.isAlive())) {
            Vec3 at = client(() -> mc().player.position());
            double dx = x - at.x;
            double dz = z - at.z;
            if (dx * dx + dz * dz < near) {
                there = true;
                break;
            }
            boolean up = jump;
            boolean sprint = dx * dx + dz * dz > 25.0;
            client(() -> {
                mc().player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                mc().player.setXRot(10.0f);
                mc().options.keyUp.setDown(true);
                mc().options.keySprint.setDown(sprint);
                mc().options.keyJump.setDown(up || mc().player.isInWater());
                return null;
            });
            ticks(near < 1.0 ? 1 : 4);
            jump = client(() -> mc().player.position()).distanceToSqr(at) < (near < 1.0 ? 0.002 : 0.15);
        }
        client(() -> {
            mc().options.keyUp.setDown(false);
            mc().options.keySprint.setDown(false);
            mc().options.keyJump.setDown(false);
            return null;
        });
        ticks(near < 1.0 ? 0 : 4);
        Vec3 now = client(() -> mc().player.position());
        return (there ? "there " : "stopped ") + String.format("%.1f %.1f %.1f, %.1f from the start", now.x, now.y, now.z,
                now.distanceTo(before));
    }

    /** On foot to {@code goal} or as near as the loaded ground allows, round what is in the way. Shut doors stop it. */
    private static String way(BlockPos goal) {
        List<BlockPos> path = client(() -> route(mc().player.blockPosition(), goal));
        String last = "";
        for (int i = 0; i < path.size(); i++) {
            BlockPos next = path.get(i);
            last = walk(next.getX() + 0.5, next.getZ() + 0.5, 50, 0.16);
            if (last.startsWith("stopped")) {
                return "stuck before " + next.toShortString() + ", " + (path.size() - i) + " steps left, " + last;
            }
        }
        return path.isEmpty() ? "no way" : last;
    }

    private static List<BlockPos> route(BlockPos from, BlockPos goal) {
        java.util.Map<BlockPos, BlockPos> cameFrom = new java.util.HashMap<>();
        java.util.Map<BlockPos, Integer> cost = new java.util.HashMap<>();
        record Node(BlockPos pos, double rank) {}
        var open = new java.util.PriorityQueue<Node>(Comparator.comparingDouble(Node::rank));
        open.add(new Node(from, 0));
        cost.put(from, 0);
        BlockPos best = from;
        for (int looked = 0; !open.isEmpty() && looked < 60_000; looked++) {
            BlockPos at = open.poll().pos();
            if (at.distSqr(goal) < best.distSqr(goal)) {
                best = at;
            }
            if (at.equals(goal)) {
                break;
            }
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -3; up--) {
                    BlockPos to = at.relative(side).above(up);
                    if (!standable(to) || up == 1 && !clear(at.above(2)) || up < 0 && !clear(at.relative(side).above())) {
                        continue;
                    }
                    int price = cost.get(at) + 1 + Math.abs(up);
                    if (price < cost.getOrDefault(to, Integer.MAX_VALUE)) {
                        cost.put(to, price);
                        cameFrom.put(to, at);
                        open.add(new Node(to, price + Math.sqrt(to.distSqr(goal))));
                    }
                    break;
                }
            }
        }
        java.util.LinkedList<BlockPos> path = new java.util.LinkedList<>();
        for (BlockPos at = best; at != null && !at.equals(from); at = cameFrom.get(at)) {
            path.addFirst(at);
        }
        return path;
    }

    private static boolean clear(BlockPos pos) {
        return mc().level.getBlockState(pos).getCollisionShape(mc().level, pos).isEmpty();
    }

    private static boolean standable(BlockPos pos) {
        return clear(pos) && clear(pos.above()) && !clear(pos.below()) && mc().level.getFluidState(pos).isEmpty()
                && mc().level.getBlockState(pos.below()).getCollisionShape(mc().level, pos.below()).max(net.minecraft.core.Direction.Axis.Y) <= 1.0;
    }

    /** Looks at someone near by, at whatever part of them is in view, and speaks to them. */
    private static String speak(String name) {
        for (int attempt = 0; attempt < 30; attempt++) {
            double height = 0.5 + attempt % 7 * 0.2;
            Entity who = client(() -> StreamSupport.stream(mc().level.entitiesForRendering().spliterator(), false)
                    .filter(e -> e != mc().player && e.getName().getString().contains(name))
                    .min(Comparator.comparingDouble(e -> e.distanceTo(mc().player))).orElse(null));
            if (who == null) {
                return "nobody called " + name;
            }
            aim(who.position().add(0, height, 0));
            if (client(() -> mc().hitResult instanceof EntityHitResult hit && hit.getEntity() == who)) {
                tap(mc().options.keyUse);
                ticks(10);
                return "asked, screen " + client(() -> mc().screen == null ? "none" : mc().screen.getClass().getSimpleName());
            }
        }
        return "cannot get at " + name;
    }

    private static String mine(BlockPos pos) {
        aim(Vec3.atCenterOf(pos));
        String target = client(() -> mc().hitResult instanceof BlockHitResult hit && mc().level.getBlockState(pos).isAir()
                ? "air already" : mc().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(pos) ? "" : "not in reach");
        if (!target.isEmpty()) {
            return target;
        }
        client(() -> {
            grab();
            mc().options.keyAttack.setDown(true);
            KeyMapping.click(mc().options.keyAttack.getKey());
            return null;
        });
        long end = clientTicks + 400;
        boolean gone = false;
        while (clientTicks < end && !gone) {
            ticks(2);
            gone = client(() -> mc().level.getBlockState(pos).isAir());
        }
        client(() -> {
            mc().options.keyAttack.setDown(false);
            return null;
        });
        return gone ? "mined" : "still there";
    }

    // -- the open screen ---------------------------------------------------------------------------------

    private static MouseButtonEvent mouse(double x, double y, int button, int modifiers) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, modifiers));
    }

    private static void click(double x, double y, int button, int modifiers) {
        client(() -> mc().screen.mouseClicked(mouse(x, y, button, modifiers), false));
        ticks(2);
        client(() -> mc().screen != null && mc().screen.mouseReleased(mouse(x, y, button, modifiers)));
        ticks(3);
    }

    private static String slot(int index, int button, int modifiers) {
        double[] at = client(() -> {
            if (!(mc().screen instanceof AbstractContainerScreen<?> screen)) {
                return null;
            }
            Slot slot = screen.getMenu().slots.get(index);
            return new double[] {screen.getGuiLeft() + slot.x + 8, screen.getGuiTop() + slot.y + 8};
        });
        if (at == null) {
            return "no slots";
        }
        click(at[0], at[1], button, modifiers);
        return "ok";
    }

    /** Along the points, a step a tick, with the button held: how a movement is drawn. */
    private static void drag(double[] p) {
        client(() -> mc().screen.mouseClicked(mouse(p[0], p[1], 0, 0), false));
        for (int i = 2; i + 1 < p.length; i += 2) {
            double fromX = p[i - 2];
            double fromY = p[i - 1];
            double dx = p[i] - fromX;
            double dy = p[i + 1] - fromY;
            int steps = Math.max(1, (int) (Math.sqrt(dx * dx + dy * dy) / 3.0));
            for (int s = 1; s <= steps; s++) {
                double x = fromX + dx * s / steps;
                double y = fromY + dy * s / steps;
                client(() -> mc().screen != null
                        && mc().screen.mouseDragged(mouse(x, y, 0, 0), dx / steps, dy / steps));
                ticks(1);
            }
        }
        client(() -> mc().screen != null && mc().screen.mouseReleased(mouse(p[p.length - 2], p[p.length - 1], 0, 0)));
    }

    // -- what the client holds ---------------------------------------------------------------------------

    private static String info() {
        StringBuilder out = new StringBuilder();
        var player = mc().player;
        if (player == null) {
            return "screen " + mc().screen;
        }
        out.append(String.format("at %.1f %.1f %.1f yaw %.0f pitch %.0f, health %.0f food %d xp %d, day %d time %d, %s, fps %d%n",
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), player.getHealth(),
                player.getFoodData().getFoodLevel(), player.experienceLevel, mc().level.getDayTime() / 24000,
                mc().level.getDayTime() % 24000, mc().level.dimension().identifier(), mc().getFps()));
        if (mc().hitResult instanceof EntityHitResult hit) {
            out.append("looking at ").append(hit.getEntity().getName().getString()).append('\n');
        } else if (mc().hitResult instanceof BlockHitResult hit && !mc().level.getBlockState(hit.getBlockPos()).isAir()) {
            out.append("looking at ").append(id(hit.getBlockPos())).append(' ').append(hit.getBlockPos().toShortString()).append('\n');
        }
        out.append("holds ").append(player.getInventory().getSelectedSlot() + 1).append(": ");
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                out.append('[').append(i).append("] ").append(stack.getCount()).append(' ').append(stack.getHoverName().getString()).append("; ");
            }
        }
        out.append('\n');
        StreamSupport.stream(mc().level.entitiesForRendering().spliterator(), false)
                .filter(e -> e != player && e.distanceTo(player) < 24)
                .sorted(Comparator.comparingDouble(e -> e.distanceTo(player))).limit(12)
                .forEach((Entity e) -> out.append(String.format("  %s at %.1f %.1f %.1f%n", e.getName().getString(), e.getX(),
                        e.getY(), e.getZ())));
        Screen screen = mc().screen;
        if (screen != null) {
            out.append("screen ").append(screen.getClass().getSimpleName()).append(" '").append(screen.getTitle().getString())
                    .append("' ").append(screen.width).append('x').append(screen.height).append('\n');
            widgets(screen, out);
            if (screen instanceof AbstractContainerScreen<?> container) {
                for (Slot slot : container.getMenu().slots) {
                    if (slot.hasItem()) {
                        out.append("  slot ").append(slot.index).append(' ').append(slot.getItem().getCount()).append(' ')
                                .append(slot.getItem().getHoverName().getString()).append('\n');
                    }
                }
            }
        }
        return out.toString().stripTrailing();
    }

    private static void widgets(ContainerEventHandler parent, StringBuilder out) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                out.append("  ").append(widget.active ? "" : "(off) ").append(widget.getClass().getSimpleName()).append(" '")
                        .append(widget.getMessage().getString()).append("' ").append(widget.getX() + widget.getWidth() / 2)
                        .append(' ').append(widget.getY() + widget.getHeight() / 2).append('\n');
            }
            if (child instanceof ContainerEventHandler inner) {
                widgets(inner, out);
            }
        }
    }

    private static String id(BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(mc().level.getBlockState(pos).getBlock()).toString();
    }

    private static String find(String part, int reach) {
        BlockPos centre = mc().player.blockPosition();
        return StreamSupport.stream(BlockPos.betweenClosed(centre.offset(-reach, -Math.min(reach, 24), -reach),
                        centre.offset(reach, Math.min(reach, 24), reach)).spliterator(), false)
                .filter(pos -> id(pos).contains(part)).map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(centre))).limit(10)
                .map(pos -> id(pos) + " " + pos.toShortString()).reduce((a, b) -> a + "\n" + b).orElse("none");
    }
}
