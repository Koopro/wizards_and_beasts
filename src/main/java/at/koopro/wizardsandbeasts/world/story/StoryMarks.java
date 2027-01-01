package at.koopro.wizardsandbeasts.world.story;

import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.network.story.OldTraceS2CPayload;
import at.koopro.wizardsandbeasts.registry.DarkArtefactItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The two spells that read a place.
 *
 * <ul>
 *   <li><b>Aparecium</b> shows what was written in invisible ink (<i>Chamber of Secrets</i> ch. 13): on a wall near the
 *       caster, in the book in their other hand, or in the one on the lectern they look at. Riddle's diary shows
 *       nothing, as it showed Hermione nothing.</li>
 *   <li><b>Appare Vestigium</b> shows in gold who was here and where they went (<i>The Crimes of Grindelwald</i>, Newt
 *       in Paris). Everyone close by sees it.</li>
 * </ul>
 */
@NullMarked
public final class StoryMarks {

    public static final double INK_RADIUS = 8.0;
    public static final double TRACE_RADIUS = 20.0;
    private static final double SEEN_FROM = 48.0;
    private static final double READING_REACH = 5.0;

    private StoryMarks() {}

    public static boolean aparecium(ServerLevel level, ServerPlayer caster, Spell spell) {
        boolean diary = caster.getOffhandItem().is(DarkArtefactItemRegistry.RIDDLES_DIARY.get());
        int shown = 0;
        if (develop(caster.getOffhandItem())) {
            caster.inventoryMenu.broadcastChanges();
            shown++;
        }
        if (lecternInView(level, caster) instanceof LecternBlockEntity lectern) {
            ItemStack book = lectern.getBook().copy();
            if (develop(book)) {
                lectern.setBook(book);
                lectern.setChanged();
                shown++;
            }
        }
        for (StoryMarkBlockEntity mark : near(level, caster.position(), INK_RADIUS, StoryMarkBlockEntity.Kind.WRITING)) {
            BlockPos pos = mark.getBlockPos();
            if (!inSight(level, caster, Vec3.atCenterOf(pos))) {
                continue;
            }
            level.setBlock(pos, mark.getBlockState().setValue(StoryMarkBlock.SHOWN, true), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, mark.getBlockState().getBlock(), StoryMarkBlock.READABLE_TICKS);
            shown++;
        }
        if (shown == 0) {
            PlayerFeedback.actionBar(caster, Component.translatable(diary
                    ? "spell.wizards_and_beasts.aparecium.diary" : "spell.wizards_and_beasts.aparecium.nothing"));
            return false;
        }
        level.playSound(null, caster.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
        PlayerFeedback.actionBar(caster, Component.translatable("spell.wizards_and_beasts.aparecium.shown"));
        return true;
    }

    /** Brings the hidden pages of {@code book} out behind its plain ones, for good. */
    public static boolean develop(ItemStack book) {
        List<Component> hidden = book.get(ModDataComponents.HIDDEN_INK.get());
        WrittenBookContent content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (hidden == null || content == null) {
            return false;
        }
        List<Filterable<Component>> pages = new ArrayList<>(content.pages());
        hidden.forEach(page -> pages.add(Filterable.passThrough(page)));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(content.title(), content.author(),
                content.generation(), List.copyOf(pages), content.resolved()));
        book.remove(ModDataComponents.HIDDEN_INK.get());
        return true;
    }

    /** Shows the old traces about {@code caster}. Returns whether there were any. */
    public static boolean showTraces(ServerLevel level, ServerPlayer caster) {
        boolean any = false;
        for (StoryMarkBlockEntity mark : near(level, caster.position(), TRACE_RADIUS, StoryMarkBlockEntity.Kind.TRACE)) {
            OldTrace trace = OldTraces.get(mark.story());
            if (trace == null) {
                continue;
            }
            Vec3 at = Vec3.atBottomCenterOf(mark.getBlockPos());
            PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, SEEN_FROM,
                    new OldTraceS2CPayload(mark.getBlockPos(), mark.getBlockState().getValue(StoryMarkBlock.FACING), trace));
            any = true;
        }
        return any;
    }

    /** Whether a Boggart was put into the cupboard at {@code pos}, which may be one or two high. */
    public static boolean boggartKept(ServerLevel level, BlockPos pos) {
        return boggartMark(level, pos) != null;
    }

    public static void boggartLeft(ServerLevel level, BlockPos pos) {
        BlockPos mark = boggartMark(level, pos);
        if (mark != null) {
            level.removeBlock(mark, false);
        }
    }

    private static @Nullable BlockPos boggartMark(ServerLevel level, BlockPos pos) {
        for (int up = 1; up <= 2; up++) {
            if (level.getBlockEntity(pos.above(up)) instanceof StoryMarkBlockEntity mark
                    && mark.kind() == StoryMarkBlockEntity.Kind.BOGGART) {
                return pos.above(up);
            }
        }
        return null;
    }

    static List<StoryMarkBlockEntity> near(ServerLevel level, Vec3 at, double radius, StoryMarkBlockEntity.Kind kind) {
        List<StoryMarkBlockEntity> found = new ArrayList<>();
        int reach = (int) Math.ceil(radius);
        BlockPos centre = BlockPos.containing(at);
        for (int cx = SectionPos.blockToSectionCoord(centre.getX() - reach); cx <= SectionPos.blockToSectionCoord(centre.getX() + reach); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(centre.getZ() - reach); cz <= SectionPos.blockToSectionCoord(centre.getZ() + reach); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof StoryMarkBlockEntity mark && mark.kind() == kind
                            && Vec3.atCenterOf(mark.getBlockPos()).distanceToSqr(at) <= radius * radius) {
                        found.add(mark);
                    }
                }
            }
        }
        return found;
    }

    private static boolean inSight(ServerLevel level, ServerPlayer caster, Vec3 to) {
        return level.clip(new ClipContext(caster.getEyePosition(), to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, caster))
                .getType() == HitResult.Type.MISS;
    }

    private static @Nullable BlockEntity lecternInView(ServerLevel level, ServerPlayer caster) {
        Vec3 eye = caster.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(caster.getLookAngle().scale(READING_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
        return hit.getType() == HitResult.Type.BLOCK ? level.getBlockEntity(hit.getBlockPos()) : null;
    }
}
