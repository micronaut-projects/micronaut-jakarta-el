import { CompiledELContext } from "java:io.micronaut.el";
import { CompiledExpression } from "java:io.micronaut.el.runtime";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";

@MicronautTest
export class RuntimeExpressionTest {

    @Test
    parsesAnExpressionBuiltAtRuntime(): void {
        const context = new CompiledELContext().setBean("book", new Book("Jakarta EL", "reference", 20));
        const property = "category"; // <1>

        const expression = ELManager.getExpressionFactory()
            .createValueExpression(context, "${book." + property + "}", String); // <2>

        Assertions.assertFalse(expression instanceof CompiledExpression); // <3>
        Assertions.assertEquals("reference", expression.getValue(context));
    }
}
