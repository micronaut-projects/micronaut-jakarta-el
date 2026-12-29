import { CompiledELContext } from "java:io.micronaut.el";
import { CompiledExpression } from "java:io.micronaut.el.runtime";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { Double, String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";

@MicronautTest
export class BookExpressionsTest {

    @Test
    evaluatesTheCompiledExpressions(): void {
        const context = new CompiledELContext() // <1>
            .setBean("book", new Book("Jakarta EL", "reference", 20));
        const factory = ELManager.getExpressionFactory();

        const title = factory.createValueExpression(context, "${book.title}", String); // <2>
        Assertions.assertTrue(title instanceof CompiledExpression); // <3>
        Assertions.assertEquals("Jakarta EL", title.getValue(context));
        Assertions.assertEquals("Book: Jakarta EL at 20.0",
            factory.createValueExpression(context, "Book: ${book.title} at ${book.unitPrice}", String).getValue(context));
        Assertions.assertEquals(18,
            factory.createMethodExpression(context, "${book.discounted(10)}", Double, []).invoke(context, [])); // <4>

        Assertions.assertEquals("expensive",
            factory.createValueExpression(context, "${book.unitPrice > 15 ? 'expensive' : 'cheap'}", String).getValue(context)); // <5>
    }
}
