package example;

import io.micronaut.context.ApplicationContext;
import io.micronaut.el.CompiledELContext;
import io.micronaut.el.CompiledExpressionFactory;
import io.micronaut.el.example.eligible.Eligible;
import io.micronaut.el.interpreter.InterpretingELExpressionParser;
import jakarta.el.ELContext;
import jakarta.el.ExpressionFactory;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EligibleReuseTest {

    @Test
    void theSameTextIsAConditionAndAMessage() {
        try (ApplicationContext context = ApplicationContext.run()) {
            NameService service = context.getBean(NameService.class);

            NotEligibleException rejected = assertThrows(NotEligibleException.class,
                () -> service.check(new Customer("Bob", 15, "CZ")));
            assertEquals("Bob", rejected.getMessage());
        }
    }

    @Test
    void theSameTextIsInterpretedAsAConditionAndAMessage() {
        ExpressionFactory factory = new CompiledExpressionFactory(List.of(), new InterpretingELExpressionParser());
        ELContext context = new CompiledELContext().setBean("customer", new Customer("Bob", 15, "CZ"));

        assertEquals(false, factory.createValueExpression(context, "${ customer.name }", Boolean.class).getValue(context));
        assertEquals("Bob", factory.createValueExpression(context, "${ customer.name }", String.class).getValue(context));
    }

    @Singleton
    static class NameService {

        // as a condition the name is a Boolean, which is only true for "true", and as a message it is a String
        @Eligible(value = "${ customer.name }", otherwise = "${ customer.name }")
        String check(Customer customer) {
            return customer.name();
        }
    }
}
