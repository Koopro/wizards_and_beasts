package at.koopro.wizardsandbeasts.education.exam.command;

import at.koopro.wizardsandbeasts.command.WizardsAndBeastsCommandPermissions;
import at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData;
import at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData;
import at.koopro.wizardsandbeasts.education.exam.OWLExaminationHandler;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import at.koopro.wizardsandbeasts.util.ChatPalette;
import at.koopro.wizardsandbeasts.util.ChatReport;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

public final class OWLCommands {

    private OWLCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("owls")
                .then(Commands.literal("results")
                        .requires(WizardsAndBeastsCommandPermissions.ADMIN)
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> printResults(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("reset")
                        .requires(WizardsAndBeastsCommandPermissions.ADMIN)
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> resetExam(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("set_profession")
                        .requires(WizardsAndBeastsCommandPermissions.ADMIN)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("profession", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(Profession.values()).map(Enum::name), b))
                                        .executes(ctx -> setProfession(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                StringArgumentType.getString(ctx, "profession"))))))
                .then(Commands.literal("set_grade")
                        .requires(WizardsAndBeastsCommandPermissions.ADMIN)
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("subject", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(OWLSubject.values()).map(Enum::name), b))
                                        .then(Commands.argument("grade", StringArgumentType.word())
                                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                        Arrays.stream(OWLGrade.values()).map(Enum::name), b))
                                                .executes(ctx -> setGrade(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        StringArgumentType.getString(ctx, "subject"),
                                                        StringArgumentType.getString(ctx, "grade")))))));
    }

    private static int printResults(CommandSourceStack source, ServerPlayer player) {
        PlayerOWLData data = player.getData(ModAttachments.OWL_DATA.get());
        PlayerProfessionData profData = player.getData(ModAttachments.PROFESSION_DATA.get());

        if (!data.examTaken()) {
            source.sendSuccess(() -> Component.literal(player.getName().getString() + " has not taken their OWLs.")
                    .withStyle(ChatFormatting.YELLOW), false);
            return 0;
        }

        long examined = Arrays.stream(OWLSubject.values()).filter(OWLSubject::examined).count();
        long passed = Arrays.stream(OWLSubject.values())
                .filter(OWLSubject::examined)
                .filter(subject -> data.grades().getOrDefault(subject, OWLGrade.T).passing)
                .count();

        ChatReport report = ChatReport.of(Component.literal("O.W.L. Results — ")
                        .append(player.getName().copy()))
                .subtitle(passed + " of " + examined + " passed, " + data.sittings() + " sitting(s)");

        for (OWLSubject subject : OWLSubject.values()) {
            if (!subject.examined()) continue;
            OWLGrade grade = data.grades().getOrDefault(subject, OWLGrade.T);
            // A grade is a status rather than a value, so it takes the state colour: passing grades
            // read at a glance against the ones that need retaking.
            report.state(Component.translatable(subject.translationKey()).getString(),
                    grade.name(), grade.passing ? ChatPalette.OK : ChatPalette.MUTED);
        }

        report.divider();
        if (profData.profession() != null) {
            report.row("Profession", Component.translatable(profData.profession().translationKey()));
        } else {
            report.note("No profession chosen yet.");
        }
        report.send(source);

        return 1;
    }

    private static int resetExam(CommandSourceStack source, ServerPlayer player) {
        OWLExaminationHandler.resetExam(player);
        source.sendSuccess(() -> Component.literal("Reset OWL data for ")
                .withStyle(ChatFormatting.GREEN)
                .append(player.getName().copy().withStyle(ChatFormatting.WHITE)), true);
        return 1;
    }

    private static int setProfession(CommandSourceStack source, ServerPlayer player, String profName) {
        Profession profession;
        try {
            profession = Profession.valueOf(profName.toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown profession: " + profName).withStyle(ChatFormatting.RED));
            return 0;
        }
        int sittings = player.getData(ModAttachments.OWL_DATA.get()).sittings();
        long lastPaid = player.getData(ModAttachments.PROFESSION_DATA.get()).lastPaidDay();
        player.setData(ModAttachments.PROFESSION_DATA.get(), new PlayerProfessionData(profession, sittings, lastPaid));
        OWLExaminationHandler.syncToPlayer(player);
        source.sendSuccess(() -> Component.literal("Set profession of ")
                .withStyle(ChatFormatting.GREEN)
                .append(player.getName().copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" to ").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable(profession.translationKey()).withStyle(ChatFormatting.AQUA)), true);
        return 1;
    }

    private static int setGrade(CommandSourceStack source, ServerPlayer player, String subjectName, String gradeName) {
        OWLSubject subject;
        try {
            subject = OWLSubject.valueOf(subjectName.toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown subject: " + subjectName).withStyle(ChatFormatting.RED));
            return 0;
        }
        OWLGrade grade;
        try {
            grade = OWLGrade.valueOf(gradeName.toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Unknown grade: " + gradeName).withStyle(ChatFormatting.RED));
            return 0;
        }

        PlayerOWLData existing = player.getData(ModAttachments.OWL_DATA.get());
        // Keyed by class, then filled: EnumMap's map-copy constructor throws on an empty non-EnumMap, which is what a
        // player who never sat an O.W.L. has, so the command failed for exactly the players it is for.
        Map<OWLSubject, OWLGrade> newGrades = new EnumMap<>(OWLSubject.class);
        newGrades.putAll(existing.grades());
        newGrades.put(subject, grade);
        PlayerOWLData updated = existing.withGrades(java.util.Collections.unmodifiableMap(newGrades));
        player.setData(ModAttachments.OWL_DATA.get(), updated);
        OWLExaminationHandler.syncToPlayer(player);
        at.koopro.wizardsandbeasts.skill.vocation.VocationManager.follow(player);
        at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledgeS2CPayload.sendTo(player); // a grade opens brews

        source.sendSuccess(() -> Component.literal("Set ")
                .withStyle(ChatFormatting.GREEN)
                .append(Component.translatable(subject.translationKey()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" to ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal(grade.name()).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" for ").withStyle(ChatFormatting.GREEN))
                .append(player.getName().copy().withStyle(ChatFormatting.WHITE)), true);
        return 1;
    }
}
