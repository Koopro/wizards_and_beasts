package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock;
import at.koopro.wizardsandbeasts.brew.page.BrewPage;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.spell.learning.book.SpellBookStacks;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Photographs the brewing page (brewing remake P5): Magical Drafts and Potions opened at a fresh pot (the chooser),
 * the Draught of Peace chosen, the same three steps in, and the Draught of Living Death from the Half-Blood Prince's
 * copy with his notes in the margin.
 *
 * <p>Development only, inert unless {@code WB_BREW_PAGE_LOOK=1}; {@code WB_BREW_PAGE_LOOK_WORLD} names the save. Shots
 * go to {@code screenshots/brew_page_look}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class BrewPageLookCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = "1".equals(System.getenv("WB_BREW_PAGE_LOOK")) && !FMLEnvironment.isProduction();
    private static final String PEACE = "wizards_and_beasts:draught_of_peace";
    private static final String LIVING_DEATH = "wizards_and_beasts:draught_of_living_death";

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server, Consumer<Minecraft> client) {}

    private static final List<Step> SCRIPT = new ArrayList<>();
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;
    private static BlockPos pot = BlockPos.ZERO;

    private BrewPageLookCapture() {}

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
        SCRIPT.add(server(80, BrewPageLookCapture::stage));
        SCRIPT.add(server(30, p -> BrewPage.open(p, pot, InteractionHand.MAIN_HAND)));
        SCRIPT.add(shot("choose"));
        SCRIPT.add(server(20, p -> BrewPage.choose(p, pot, 0, PEACE)));
        SCRIPT.add(shot("peace_start"));
        for (int i = 0; i < 3; i++) {
            int n = i;
            SCRIPT.add(server(20, p -> act(p, PEACE, n)));
        }
        SCRIPT.add(shot("peace_mid"));
        SCRIPT.add(client(10, mc -> mc.setScreen(null)));
        SCRIPT.add(server(20, BrewPageLookCapture::restage));
        SCRIPT.add(server(30, p -> BrewPage.open(p, pot, InteractionHand.MAIN_HAND)));
        SCRIPT.add(server(20, p -> BrewPage.choose(p, pot, 0, LIVING_DEATH)));
        for (int i = 0; i < 3; i++) {
            int n = i;
            SCRIPT.add(server(20, p -> act(p, LIVING_DEATH, n)));
        }
        SCRIPT.add(shot("prince_living_death"));
        SCRIPT.add(client(10, mc -> mc.setScreen(null)));
        SCRIPT.add(shot("world"));
    }

    /** A pewter pot on a burner bench two blocks in front of the player, filled; the textbook in hand. */
    private static void stage(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CanonItemRegistry.MAGICAL_DRAUGHTS_AND_POTIONS.get()));
        ServerLevel level = p.level();
        level.setDayTime(6000);
        Direction facing = p.getDirection();
        pot = p.blockPosition().relative(facing, 2).above();
        level.setBlockAndUpdate(pot.below(), ModBlocks.POTION_BURNER.get().defaultBlockState()
                .setValue(PotionBurnerBlock.FACING, facing.getOpposite()));
        level.setBlockAndUpdate(pot, ModBlocks.PEWTER_CAULDRON.get().defaultBlockState());
        if (level.getBlockEntity(pot) instanceof CauldronBlockEntity be) be.fill();
        LOGGER.info("Brew page look: pot at {}", pot);
    }

    /** A fresh pot, and the Prince's copy in hand. */
    private static void restage(ServerPlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, SpellBookStacks.of(BrewPage.PRINCE_BOOK));
        ServerLevel level = p.level();
        level.setBlockAndUpdate(pot, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pot, ModBlocks.PEWTER_CAULDRON.get().defaultBlockState());
        if (level.getBlockEntity(pot) instanceof CauldronBlockEntity be) be.fill();
    }

    /** Does step {@code index} of {@code id} by the book: the burner dial, prepared ingredients, the ladle. */
    private static void act(ServerPlayer p, String id, int index) {
        ServerLevel level = p.level();
        BrewProcedure procedure = BrewProcedures.byId(id);
        if (procedure == null || !(level.getBlockEntity(pot) instanceof CauldronBlockEntity be)) {
            LOGGER.error("Brew page look: no {} or no pot", id);
            return;
        }
        if (index >= procedure.steps().size()) return;
        {
            BrewStep s = procedure.steps().get(index);
            switch (s.kind()) {
                case HEAT -> level.setBlockAndUpdate(pot.below(), level.getBlockState(pot.below())
                        .setValue(PotionBurnerBlock.HEAT, s.heat().orElse(HeatLevel.MEDIUM)));
                case ADD -> {
                    String item = s.item().orElse("");
                    Identifier itemId = item.startsWith("#") ? null : Identifier.tryParse(item);
                    if (itemId == null) break;
                    ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(itemId));
                    for (int n = 0; n < s.count(); n++) {
                        LOGGER.info("Brew page look: add {} -> {}", item,
                                be.add(PrepStacks.prepared(stack.copy(), s.prep(), 90), p));
                    }
                }
                case STIR -> {
                    for (BrewStep.StirRun run : s.stir()) {
                        for (int n = 0; n < run.count(); n++) be.stir(run.dir(), p);
                    }
                }
                default -> {
                }
            }
        }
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
                System.getenv().getOrDefault("WB_BREW_PAGE_LOOK_WORLD", "wb_entity_showcase"), () -> stage = 3);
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
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "brew_page_look"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Brew page look: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) advance(mc, server);
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            stage = 3;
            LOGGER.info("Brew page look: done");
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
