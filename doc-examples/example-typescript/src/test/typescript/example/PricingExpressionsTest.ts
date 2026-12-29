import type { ApplicationContext } from "java:io.micronaut.context";
import { CompiledELContext, ELBeanProvider } from "java:io.micronaut.el";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELException, ELManager } from "java:jakarta.el";
import { Inject } from "java:jakarta.inject";
import { Double, String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import type { JavaClassOf } from "micronaut";
import { Book } from "./Book";
import { PricingService } from "./PricingService";

/** Gives the expressions the beans of the application. */
export class ContextBeanProvider implements ELBeanProvider {

    constructor(private readonly context: ApplicationContext) {
    }

    get<T>(type: JavaClassOf<T>): T {
        return this.context.getBean(type) as T;
    }
}

@MicronautTest
export class PricingExpressionsTest {

    private readonly book = new Book("Jakarta EL", "reference", 20);

    private readonly factory = ELManager.getExpressionFactory();

    @Inject
    private applicationContext!: ApplicationContext;

    @Test
    theFunctionIsInvokedOnTheBean(): void {
        const context = new CompiledELContext().setBean("book", this.book);
        context.putContext(ELBeanProvider, new ContextBeanProvider(this.applicationContext)); // <1>

        Assertions.assertEquals(54, this.factory.createValueExpression(context, "${pricing:quote(book, 3)}", Double).getValue(context)); // <2>
        Assertions.assertEquals("54.0 EUR", this.factory
            .createValueExpression(context, "${pricing:quote(book, 3) += ' ' += pricing:currency()}", String).getValue(context));
    }

    @Test
    anInstanceCanBeRegisteredDirectly(): void {
        const context = new CompiledELContext().setBean("book", this.book);
        context.putContext(PricingService, new PricingService()); // <3>

        Assertions.assertEquals(54, this.factory.createValueExpression(context, "${pricing:quote(book, 3)}", Double).getValue(context));
    }

    @Test
    withoutAnInstanceTheEvaluationFails(): void {
        const context = new CompiledELContext().setBean("book", this.book);

        const failure = Assertions.assertThrows(ELException, () => {
            this.factory.createValueExpression(context, "${pricing:quote(book, 3)}", Double).getValue(context); // <4>
        });
        Assertions.assertTrue(failure.getMessage()!.includes("No instance of example.PricingService"));
    }
}
