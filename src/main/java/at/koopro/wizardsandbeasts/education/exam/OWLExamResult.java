package at.koopro.wizardsandbeasts.education.exam;

import at.koopro.wizardsandbeasts.career.Profession;

import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;

/** Transient result of conducting an OWL exam — not persisted. */
public record OWLExamResult(
        @NonNull Map<OWLSubject, OWLGrade> grades,
        @NonNull List<Profession> eligibleProfessions
) {}
