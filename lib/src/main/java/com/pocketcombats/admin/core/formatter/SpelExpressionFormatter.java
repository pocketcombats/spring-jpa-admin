package com.pocketcombats.admin.core.formatter;

import org.jspecify.annotations.Nullable;
import org.springframework.expression.ParseException;
import org.springframework.expression.spel.SpelNode;
import org.springframework.expression.spel.ast.VariableReference;
import org.springframework.expression.spel.standard.SpelExpression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.util.Map;

public class SpelExpressionFormatter implements ValueFormatter {

    private final SpelExpressionContextFactory contextFactory;
    private final SpelExpression expression;

    public SpelExpressionFormatter(
            SpelExpressionContextFactory contextFactory,
            String spelExpression
    ) throws ParseException {
        this.contextFactory = contextFactory;
        this.expression = new SpelExpressionParser().parseRaw(spelExpression);
    }

    @Override
    public @Nullable String format(@Nullable Object entity) {
        return format(entity, Map.of());
    }

    /**
     * Formats {@code root} with additional {@code #variables}.
     * A variable hides a registered function of the same name.
     */
    public @Nullable String format(@Nullable Object root, Map<String, ?> variables) {
        StandardEvaluationContext context = contextFactory.createContext();
        variables.forEach(context::setVariable);
        Object value = expression.getValue(context, root);
        if (value == null) {
            return null;
        } else {
            return value.toString();
        }
    }

    /**
     * Whether the expression refers to the given {@code #variable}.
     */
    public boolean usesVariable(String name) {
        return containsReference(expression.getAST(), "#" + name);
    }

    private static boolean containsReference(SpelNode node, String reference) {
        if (node instanceof VariableReference && node.toStringAST().equals(reference)) {
            return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (containsReference(node.getChild(i), reference)) {
                return true;
            }
        }
        return false;
    }
}
