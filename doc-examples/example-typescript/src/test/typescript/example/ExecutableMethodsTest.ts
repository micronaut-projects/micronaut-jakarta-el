import { type ApplicationContext, BeanDefinitionRegistry } from "java:io.micronaut.context";
import { CompiledELContext } from "java:io.micronaut.el";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { Inject } from "java:jakarta.inject";
import { String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Greeter } from "./Greeter";

@MicronautTest
export class ExecutableMethodsTest {

    @Inject
    private beanContext!: ApplicationContext;

    @Inject
    private greeter!: Greeter;

    @Test
    anExecutableMethodIsInvokedWithoutReflection(): void {
        const context = new CompiledELContext().setBean("greeter", this.greeter);
        context.putContext(BeanDefinitionRegistry, this.beanContext); // <1>

        Assertions.assertEquals("Hello world", ELManager.getExpressionFactory()
            .createValueExpression(context, "${greeter.greet('world')}", String).getValue(context)); // <2>
    }
}
