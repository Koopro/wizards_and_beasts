package at.koopro.wizardsandbeasts.wand.command;

import at.koopro.wizardsandbeasts.item.wand.WandBlankItem;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.WoodSet;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the wand blank's block-to-wood mapping headlessly, so a dedicated server can prove which logs
 * resolve to each wood without a human at a keyboard.
 *
 * <p>It exists because the failure it now guards was invisible from the outside: {@code
 * WandBlankItem.wandWoodFromLogBlock} enumerated vanilla log tags only, so every one of the mod's own
 * nine wandwood species returned {@code null} and clicking a blackthorn log simply did nothing. No
 * exception, no log line — "not a wand wood log" is the correct answer for almost every block in the
 * game, so the bug looked exactly like normal operation.
 *
 * <p>Each species is checked through the same registry/tag lookup used by carving. The block is placed
 * and removed per species so the command leaves the world as it found it.
 */
public final class BlankShapingSelfTest {

    private BlankShapingSelfTest() {}

    /** Vanilla families that shape a blank as a fallback, and the wood each is expected to yield. */
    private static final Map<Block, String> VANILLA_DONORS = new LinkedHashMap<>();

    static {
        VANILLA_DONORS.put(Blocks.OAK_LOG, "rowan");
        VANILLA_DONORS.put(Blocks.SPRUCE_LOG, "holly");
        VANILLA_DONORS.put(Blocks.BIRCH_LOG, "hawthorn");
        VANILLA_DONORS.put(Blocks.JUNGLE_LOG, "walnut");
        VANILLA_DONORS.put(Blocks.ACACIA_LOG, "ash");
        VANILLA_DONORS.put(Blocks.DARK_OAK_LOG, "yew");
        VANILLA_DONORS.put(Blocks.MANGROVE_LOG, "willow");
        VANILLA_DONORS.put(Blocks.CHERRY_LOG, "blackthorn");
        VANILLA_DONORS.put(Blocks.CRIMSON_STEM, "elder");
        VANILLA_DONORS.put(Blocks.WARPED_STEM, "vine");
    }

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("blank_test").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition()).above(3);
        BlockState restore = level.getBlockState(pos);
        List<String> failures = new ArrayList<>();

        say(source, "--- mod wandwood logs (all four pillar variants) ---");
        for (WoodSet set : ModBlocks.ALL_WOOD_SETS) {
            for (Block variant : List.of(set.log().get(), set.strippedLog().get(),
                    set.wood().get(), set.strippedWood().get())) {
                check(source, level, pos, variant, set.name(), failures);
            }
        }

        say(source, "--- vanilla donor fallbacks ---");
        for (Map.Entry<Block, String> donor : VANILLA_DONORS.entrySet()) {
            check(source, level, pos, donor.getKey(), donor.getValue(), failures);
        }

        say(source, "--- a block that must NOT shape ---");
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        Identifier stone = mapWood(level, pos);
        if (stone != null) {
            failures.add("stone shaped to " + stone);
        }
        say(source, "stone -> " + stone + (stone == null ? "  OK" : "  FAIL"));

        level.setBlock(pos, restore, 3);
        if (failures.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[blanktest] RESULT: every wandwood maps correctly")
                    .withStyle(ChatFormatting.GREEN), false);
        } else {
            for (String failure : failures) {
                source.sendSuccess(() -> Component.literal("[blanktest] FAIL " + failure)
                        .withStyle(ChatFormatting.RED), false);
            }
        }
        return failures.isEmpty() ? 1 : 0;
    }

    /** Place the block, resolve its configured wood, and report the mapping. */
    private static void check(CommandSourceStack source, ServerLevel level, BlockPos pos,
                              Block block, String expected, List<String> failures) {
        level.setBlock(pos, block.defaultBlockState(), 3);
        Identifier got = mapWood(level, pos);
        boolean ok = got != null && got.getPath().equals(expected);
        if (!ok) {
            failures.add(blockName(block) + " -> " + got + " (expected " + expected + ")");
        }
        say(source, blockName(block) + " -> " + got + (ok ? "  OK" : "  FAIL, expected " + expected));
    }

    private static Identifier mapWood(ServerLevel level, BlockPos pos) {
        return WandBlankItem.wandWoodFromLogBlock(level.getBlockState(pos), level.registryAccess());
    }

    private static String blockName(Block block) {
        return String.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block));
    }

    private static void say(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal("[blanktest] " + line).withStyle(ChatFormatting.YELLOW), false);
    }
}
