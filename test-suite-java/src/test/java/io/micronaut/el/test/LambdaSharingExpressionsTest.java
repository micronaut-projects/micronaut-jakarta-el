package io.micronaut.el.test;

import io.micronaut.el.CompiledELContext;
import io.micronaut.el.CompiledExpressionFactory;
import jakarta.el.ExpressionFactory;
import jakarta.el.LambdaExpression;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.micronaut.el.test.LambdaSharingExpressions$ELExpressions.CALL_SHARED;
import static io.micronaut.el.test.LambdaSharingExpressions$ELExpressions.INCREMENT;
import static io.micronaut.el.test.LambdaSharingExpressions$ELExpressions.SHADOWING;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Asserts what {@code InterpreterRegressionTest} asserts for the interpreted expressions of the same text.
 */
class LambdaSharingExpressionsTest {

    private final ExpressionFactory factory = new CompiledExpressionFactory();

    @Test
    void aSharedLambdaIsInvokedConcurrentlyWithTheContextOfEachEvaluation() throws Exception {
        LambdaExpression shared = (LambdaExpression) INCREMENT.getValue(new CompiledELContext());
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<Object>> results = new ArrayList<>();
            for (int i = 0; i < 2_000; i++) {
                long argument = i;
                results.add(executor.submit(() -> {
                    CompiledELContext own = new CompiledELContext();
                    own.getVariableMapper().setVariable("f", factory.createValueExpression(shared, Object.class));
                    own.getVariableMapper().setVariable("i", factory.createValueExpression(argument, Object.class));
                    return CALL_SHARED.getValue(own);
                }));
            }
            for (int i = 0; i < results.size(); i++) {
                assertEquals(i + 1L, results.get(i).get(1, TimeUnit.MINUTES));
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void aLambdaParameterShadowsAVariableOfTheSameName() {
        CompiledELContext context = new CompiledELContext();
        context.getVariableMapper().setVariable("s", factory.createValueExpression("str", String.class));
        LambdaExpression shadowing = (LambdaExpression) SHADOWING.getValue(context);

        assertEquals("p1", shadowing.invoke(new CompiledELContext(), "p"));
    }
}
