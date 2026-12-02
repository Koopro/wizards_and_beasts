package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.brew.page.BrewPage;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuningService;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The brewing remake end to end in a real client (P7): a survival player brews a Pepperup Potion at a copper pot on a
 * potion burner bench, every act through the server's own use path ({@code ServerPlayerGameMode.useItemOn/useItem},
 * as a click would): the textbook opened at the pot and the recipe chosen, water, the burner dial turned to high, the
 * ginger sliced with the potion knife in the hand's own timing beat, the blaze powder, four stirs with the ladle, the
 * simmer (waited by moving the pot's log back), three bottles. Then the inventory and the JEI recipe view.
 *
 * <p>Development only, inert unless {@code WB_BREW_RUN=1}; {@code WB_BREW_RUN_WORLD} names the save. Shots go to
 * {@code screenshots/brew_run}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class BrewRunThroughCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = "1".equals(System.getenv("WB_BREW_RUN")) && !FMLEnvironment.isProduction();
    private static final String PEPPERUP = "wizards_and_beasts:pepperup_potion";
    /** Inside the knife's beat window (14-22 ticks): a clean cut. */
    private static final int KNIFE_HOLD = 18;

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server, Consumer<Minecraft> client) {}

    private static final List<Step> SCRIPT = new ArrayList<>();
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;
    private static BlockPos pot = BlockPos.ZERO;

    private BrewRunThroughCapture() {}

    private static Step server(int ticks, Consumer<ServerPlayer> action) {
        return new Step("", ticks, action, mc -> {});
    }

    private static Step client(int ticks, Consumer<Minecraft> action) {
        return new Step("", ticks, p -> {}, action);
    }

    private static Step shot(String name) {
        return new Step(name, 6, p -> {}, mc -> {});
    }

    private static void script() {
        SCRIPT.add(server(80, BrewRunThroughCapture::stage));
        SCRIPT.add(shot("01_the_bench"));
        // the textbook, opened at the pot; the recipe chosen on the page
        SCRIPT.add(server(25, p -> use(p, new ItemStack(CanonItemRegistry.MAGICAL_DRAUGHTS_AND_POTIONS.get()), pot)));
        SCRIPT.add(shot("02_page_choose"));
        SCRIPT.add(server(20, p -> BrewPage.choose(p, pot, 0, PEPPERUP)));
        SCRIPT.add(shot("03_page_chosen"));
        SCRIPT.add(client(10, mc -> mc.setScreen(null)));
        // water, and the burner turned up three stops to high
        SCRIPT.add(server(10, p -> use(p, new ItemStack(Items.WATER_BUCKET), pot)));
        for (int i = 0; i < 3; i++) SCRIPT.add(server(6, p -> use(p, ItemStack.EMPTY, pot.below())));
        SCRIPT.add(server(25, p -> {}));
        SCRIPT.add(shot("04_water_on_high"));
        // the ginger sliced twice with the knife, in the hand's beat
        for (int i = 0; i < 2; i++) {
            SCRIPT.add(server(KNIFE_HOLD, BrewRunThroughCapture::startCut));
            if (i == 0) SCRIPT.add(shot("05_knife_beat"));
            SCRIPT.add(server(6, BrewRunThroughCapture::finishCut));
            SCRIPT.add(server(6, p -> use(p, takePrepared(p), pot)));
        }
        SCRIPT.add(server(6, p -> use(p, new ItemStack(Items.BLAZE_POWDER), pot)));
        for (int i = 0; i < 4; i++) SCRIPT.add(server(6, p -> use(p, new ItemStack(BrewIngredientRegistry.LADLE.get()), pot)));
        SCRIPT.add(server(30, p -> {}));
        SCRIPT.add(shot("06_brewing"));
        SCRIPT.add(server(25, p -> use(p, new ItemStack(CanonItemRegistry.MAGICAL_DRAUGHTS_AND_POTIONS.get()), pot)));
        SCRIPT.add(shot("07_page_brewing"));
        SCRIPT.add(client(10, mc -> mc.setScreen(null)));
        // the simmer, waited
        SCRIPT.add(server(40, BrewRunThroughCapture::simmer));
        SCRIPT.add(shot("08_ready"));
        for (int i = 0; i < 3; i++) SCRIPT.add(server(6, p -> use(p, new ItemStack(Items.GLASS_BOTTLE), pot)));
        SCRIPT.add(server(4, BrewRunThroughCapture::logInventory));
        SCRIPT.add(client(20, mc -> mc.setScreen(new InventoryScreen(mc.player))));
        SCRIPT.add(shot("09_bottled"));
        SCRIPT.add(client(10, mc -> mc.setScreen(null)));
        if (ModList.get().isLoaded("jei")) {
            SCRIPT.add(client(30, mc -> at.koopro.wizardsandbeasts.integration.jei.WizardsAndBeastsJeiPlugin
                    .showCauldronRecipes()));
            SCRIPT.add(shot("10_jei"));
        }
    }

    /** Survival; a copper pot on an unlit burner bench two blocks ahead; the player looking at it. */
    private static void stage(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        ServerLevel level = p.level();
        level.setDayTime(6000);
        BlockPos feet = p.blockPosition();
        // a clean floor and clear air around the bench, whatever the save has there
        for (int x = -3; x <= 3; x++) {
            for (int z = -5; z <= 1; z++) {
                level.setBlockAndUpdate(feet.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
                for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(feet.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
        pot = feet.north(2).above();
        level.setBlockAndUpdate(pot.below(), ModBlocks.POTION_BURNER.get().defaultBlockState()
                .setValue(at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(pot, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pot, ModBlocks.WIZARDING_COPPER_CAULDRON.get().defaultBlockState());
        Vec3 eye = p.getEyePosition();
        Vec3 to = pot.getCenter().add(0, 0.2, 0).subtract(eye);
        float yaw = (float) (Math.toDegrees(Math.atan2(-to.x, to.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
        p.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.<Relative>of(), yaw, pitch, true);
        LOGGER.info("Brew run: pot at {}", pot);
    }

    /** A right-click on {@code at} with {@code stack} in the main hand, through the server's own use path. */
    private static void use(ServerPlayer p, ItemStack stack, BlockPos at) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        var result = p.gameMode.useItemOn(p, p.level(), stack, InteractionHand.MAIN_HAND, hit);
        LOGGER.info("Brew run: {} on {} -> {}  | {}", stack.isEmpty() ? "hand" : stack.getHoverName().getString(),
                p.level().getBlockState(at).getBlock(), result, status(p));
        // a stack the pot handed back (an empty bucket, a filled bottle) is kept, as a player would. Taken out of the
        // hand first: added while still held, it stacks onto the held one and is cleared with it.
        ItemStack back = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!back.isEmpty() && !back.is(stack.getItem())) {
            // into the main inventory (slot 9 on), where the next act in the hand cannot overwrite it
            var inv = p.getInventory();
            for (int i = 9; i < 36; i++) {
                ItemStack there = inv.getItem(i);
                if (there.isEmpty()) {
                    inv.setItem(i, back);
                    break;
                }
                if (ItemStack.isSameItemSameComponents(there, back) && there.getCount() < there.getMaxStackSize()) {
                    there.grow(back.getCount());
                    break;
                }
            }
        }
        StringBuilder held = new StringBuilder();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (!inv.getItem(i).isEmpty()) held.append(i).append('=').append(inv.getItem(i).getHoverName().getString()).append(' ');
        }
        LOGGER.info("Brew run: inventory after: {} (selected {})", held, inv.getSelectedSlot());
    }

    private static void startCut(ServerPlayer p) {
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(BrewIngredientRegistry.ingredients().get("ginger_root").get()));
        ItemStack knife = new ItemStack(BrewIngredientRegistry.POTION_KNIFE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, knife);
        LOGGER.info("Brew run: knife -> {}", p.gameMode.useItem(p, p.level(), knife, InteractionHand.MAIN_HAND));
    }

    private static void finishCut(ServerPlayer p) {
        p.releaseUsingItem();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.has(ModDataComponents.PREP_FORM.get())) {
                LOGGER.info("Brew run: cut -> {} {} q{}", s.getHoverName().getString(),
                        s.get(ModDataComponents.PREP_FORM.get()), s.get(ModDataComponents.PREP_QUALITY.get()));
            }
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** The cut ginger: the knife hands the prepared piece to the inventory and leaves the raw stack in the off hand. */
    private static ItemStack takePrepared(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.has(ModDataComponents.PREP_FORM.get())) return s.split(1);
        }
        return ItemStack.EMPTY;
    }

    private static void logInventory(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) LOGGER.info("Brew run: slot {} = {} x{} q{}", i, s.getHoverName().getString(), s.getCount(),
                    s.get(ModDataComponents.BREW_QUALITY.get()));
        }
    }

    private static void simmer(ServerPlayer p) {
        if (!(p.level().getBlockEntity(pot) instanceof CauldronBlockEntity be)) return;
        BrewProcedure procedure = BrewTuningService.forBrewing(BrewProcedures.byId(PEPPERUP));
        long ticks = CauldronMetal.COPPER.settleTicks() + 5;
        for (BrewStep s : procedure.steps()) {
            if (s.kind() == BrewStep.Kind.SIMMER || s.kind() == BrewStep.Kind.MATURE) ticks += CauldronMetal.COPPER.scaled(s.ticks());
        }
        be.ageBy(ticks);
        LOGGER.info("Brew run: simmered {} ticks | {}", ticks, status(p));
    }

    private static String status(ServerPlayer p) {
        if (!(p.level().getBlockEntity(pot) instanceof CauldronBlockEntity be)) return "no pot";
        return at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock.status(be).getString();
    }

    // -- driving (as SpellBookLookCapture) --------------------------------------------------------

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 80;
        mc.createWorldOpenFlows().openWorld(
                System.getenv().getOrDefault("WB_BREW_RUN_WORLD", "wb_entity_showcase"), () -> stage = 3);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) return;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (captureThisFrame || --wait > 0) return;
        if (stage == 1) {
            stage = 2;
            step = 0;
            script();
            begin(mc, server);
            return;
        }
        if (!SCRIPT.get(step).shot().isEmpty()) {
            GLFW.glfwSetCursorPos(mc.getWindow().handle(), 1.0, 1.0);
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) return;
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "brew_run"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Brew run: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) advance(mc, server);
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            stage = 3;
            LOGGER.info("Brew run: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        if (!current.shot().isEmpty()) return;
        current.client().accept(mc);
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) current.server().accept(player);
        });
    }
}
