import { CompiledELContext, ELSandbox, ELSandboxException } from "java:io.micronaut.el";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";

@MicronautTest
export class SandboxTest {

    @Test
    theSandboxCanBeWidened(): void {
        const context = new CompiledELContext().setBean("book", new Book("Jakarta EL", "reference", 20));
        const expression = ELManager.getExpressionFactory()
            .createValueExpression(context, "${book.class.name}", String); // <1>

        Assertions.assertThrows(ELSandboxException, () => { expression.getValue(context); }); // <2>

        context.putContext(ELSandbox, ELSandbox.UNRESTRICTED); // <3>
        Assertions.assertEquals("example.Book", expression.getValue(context));
    }
}
