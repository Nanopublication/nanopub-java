package org.nanopub.templates;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;

import java.util.*;

/**
 * Assigns the triples of one graph of a nanopublication to the statements of a template.
 * <p>
 * The statements of the template are gone through in template order. Each takes, from the
 * triples not yet taken, the first ones that fit, and is not looked at again: a statement
 * takes one set of triples, a repeatable one takes further sets as repetitions until none
 * fits. The triples are tried in the order of their subject, predicate and object.
 * <p>
 * A grouped statement takes one triple for each of its members, and the members have to
 * agree on the values of the placeholders they share. All combinations are tried, and an
 * optional member is left without a triple only if there is no combination that gives it one.
 * <p>
 * A placeholder stands for one value wherever it occurs, with one exception: a placeholder
 * or local resource that occurs in a single top-level statement stands for a value of its
 * own in each repetition of that statement. Its binding has the repetition as a {@code __N}
 * suffix on its key, from the second repetition on.
 * <p>
 * A statement cannot give back a triple that a later statement turns out to need. A statement
 * with a placeholder as predicate can thereby take the triple of a later one whose predicate is
 * fixed. If going through the statements in template order does not give a complete match, or
 * gives one whose values would not give the same triples again, they are therefore gone through
 * once more, with those first that have only fixed predicates. That result is taken if it is
 * better in this respect, and otherwise the one in template order stands.
 * <p>
 * This is not a full search: the triples of a nanopublication that complies with the template
 * can in rare cases still come out as not matching, as when two statements that both have a
 * placeholder as predicate compete for a triple.
 */
public class TemplateMatcher {

    private final Template template;
    private final TemplateStructure structure;

    /**
     * Creates a matcher for a template.
     *
     * @param template the template
     */
    public TemplateMatcher(Template template) {
        this.template = Objects.requireNonNull(template, "template");
        this.structure = new TemplateStructure(template);
    }

    /**
     * @return the template this matcher is for
     */
    public Template getTemplate() {
        return template;
    }

    /**
     * Assigns triples to the statements of the template, binding the values of its
     * placeholders in the given context.
     *
     * @param triples the triples of one graph of the nanopublication
     * @param context the context for the template of this matcher and that nanopublication;
     *                values bound in it already are kept and have to agree with the triples
     * @return the assignment found
     */
    public TemplateMatch match(Collection<Statement> triples, BindingContext context) {
        Objects.requireNonNull(context, "context");
        if (context.getTemplate() != template) throw new IllegalArgumentException("The context is for another template");
        List<IRI> templateOrder = template.getStatementIris();
        int markBefore = context.mark();
        TemplateMatch match = match(triples, context, templateOrder);
        boolean complete = match.isComplete();
        if (complete && givesOnly(triples, match)) return match;
        List<IRI> fixedFirst = new ArrayList<>(templateOrder);
        // The sort is stable, so the template order is kept otherwise.
        fixedFirst.sort(Comparator.comparing(statement -> !hasFixedPredicates(statement)));
        if (fixedFirst.equals(templateOrder)) return match;
        Map<IRI, Value> bindings = context.getBindingsSince(markBefore);
        context.rollback(markBefore);
        TemplateMatch secondMatch = match(triples, context, fixedFirst);
        if (secondMatch.isComplete() && (!complete || givesOnly(triples, secondMatch))) return secondMatch;
        // The first match refers to the context, which has to hold its values again.
        context.rollback(markBefore);
        context.replay(bindings);
        return match;
    }

    private boolean hasFixedPredicates(IRI statement) {
        for (IRI member : getMembers(statement)) {
            // The predicate can be missing or, wrongly, a literal.
            if (getPositions(member)[1] instanceof IRI predicate && template.isPlaceholder(predicate)) return false;
        }
        return true;
    }

    // Whether filling in the template with the values of a complete match gives no other
    // triples than the given ones. It would if a statement was left without a triple although
    // there is a value for each of its placeholders: such a statement is not left out.
    private boolean givesOnly(Collection<Statement> triples, TemplateMatch match) {
        BindingContext context = match.getContext();
        List<List<Value>> given = new ArrayList<>();
        for (IRI statement : match.getUnmatchedStatements()) {
            List<List<Value>> ofStatement = new ArrayList<>();
            boolean leftOut = false;
            for (IRI member : getMembers(statement)) {
                List<Value> triple = resolve(member, 0, context);
                if (triple != null) {
                    ofStatement.add(triple);
                } else if (!isOptionalMember(statement, member)) {
                    leftOut = true;
                }
            }
            if (!leftOut) given.addAll(ofStatement);
        }
        for (TemplateMatch.StatementMatch statementMatch : match.getMatches()) {
            for (IRI member : getMembers(statementMatch.statement())) {
                if (statementMatch.triples().containsKey(member)) continue;
                List<Value> triple = resolve(member, statementMatch.repetition(), context);
                if (triple != null) given.add(triple);
            }
        }
        if (given.isEmpty()) return true;
        Set<List<Value>> present = new HashSet<>();
        for (Statement triple : triples) present.add(List.of(triple.getSubject(), triple.getPredicate(), triple.getObject()));
        return present.containsAll(given);
    }

    // The subject, predicate and object a statement has under the current bindings, or null if
    // one of them has no value.
    private List<Value> resolve(IRI member, int repetition, BindingContext context) {
        List<Value> triple = new ArrayList<>();
        for (Value position : getPositions(member)) {
            Value value = position == null ? null : context.resolve(getKey(position, repetition));
            if (value == null) return null;
            triple.add(value);
        }
        return triple;
    }

    private boolean isOptionalMember(IRI statement, IRI member) {
        return template.isGroupedStatement(statement) && template.isOptionalStatement(member);
    }

    // Goes through the statements of the template once, in the given order.
    private TemplateMatch match(Collection<Statement> triples, BindingContext context, List<IRI> order) {
        List<Statement> available = new ArrayList<>(triples);
        available.sort(Comparator.comparing(TemplateMatcher::getSortKey));
        List<TemplateMatch.StatementMatch> matches = new ArrayList<>();
        List<IRI> unmatched = new ArrayList<>();
        for (IRI statement : order) {
            List<IRI> members = getMembers(statement);
            int repetition = 0;
            while (true) {
                Map<IRI, Statement> assigned = new LinkedHashMap<>();
                int markBefore = context.mark();
                // A match has to take at least one triple: a group whose members are all
                // left out would otherwise match without anything to show for it, any
                // number of times.
                if (!assignMembers(statement, members, 0, repetition, available, context, assigned) || assigned.isEmpty()) {
                    // assignMembers leaves the available triples as they were when it fails,
                    // and takes none when it succeeds with nothing assigned.
                    context.rollback(markBefore);
                    break;
                }
                matches.add(new TemplateMatch.StatementMatch(statement, repetition, assigned));
                repetition++;
                if (!template.isRepeatableStatement(statement)) break;
            }
            if (repetition == 0) unmatched.add(statement);
        }
        List<IRI> templateOrder = template.getStatementIris();
        if (!order.equals(templateOrder)) {
            // The result is in template order, whatever order it was found in.
            matches.sort(Comparator.comparingInt(match -> templateOrder.indexOf(match.statement())));
            unmatched.sort(Comparator.comparingInt(templateOrder::indexOf));
        }
        return new TemplateMatch(context, matches, unmatched, available);
    }

    // Assigns a triple to each member from the given index on, so that the bindings agree.
    // On success the triples are taken out of the available ones and the bindings stay; on
    // failure both are as before.
    private boolean assignMembers(IRI statement, List<IRI> members, int index, int repetition, List<Statement> available,
                                  BindingContext context, Map<IRI, Statement> assigned) {
        if (index == members.size()) return true;
        IRI member = members.get(index);
        Value[] positions = getPositions(member);
        Value subject = getKey(positions[0], repetition);
        Value predicate = getKey(positions[1], repetition);
        Value object = getKey(positions[2], repetition);
        int markBefore = context.mark();
        for (int i = 0; i < available.size(); i++) {
            Statement triple = available.get(i);
            // The predicate first: it is what most often tells a statement apart.
            if (context.bind(predicate, triple.getPredicate()).isBindable()
                    && context.bind(subject, triple.getSubject()).isBindable()
                    && context.bind(object, triple.getObject()).isBindable()) {
                available.remove(i);
                assigned.put(member, triple);
                if (assignMembers(statement, members, index + 1, repetition, available, context, assigned)) return true;
                assigned.remove(member);
                available.add(i, triple);
            }
            context.rollback(markBefore);
        }
        // An optional member of a group that no triple can be given to is left out. Having
        // tried all triples first makes sure a member is only left out when it has to be.
        return isOptionalMember(statement, member) && assignMembers(statement, members, index + 1, repetition, available, context, assigned);
    }

    private List<IRI> getMembers(IRI statement) {
        return structure.getMembers(statement);
    }

    private Value[] getPositions(IRI statement) {
        return structure.getPositions(statement);
    }

    private Value getKey(Value templateValue, int repetition) {
        return structure.getKey(templateValue, repetition);
    }

    private static String getSortKey(Statement triple) {
        return triple.getSubject() + " " + triple.getPredicate() + " " + triple.getObject();
    }

}
