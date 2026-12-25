import { CompiledELContext } from "java:io.micronaut.el";
import { CompiledExpression } from "java:io.micronaut.el.runtime";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { Inject } from "java:jakarta.inject";
import { Boolean, String } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Customer } from "./Customer";
import { NotEligibleException } from "./NotEligibleException";
import { RegistrationService } from "./RegistrationService";

@MicronautTest
export class EligibleTest {

    @Inject
    private service!: RegistrationService;

    @Test
    theConditionGuardsTheMethod(): void {
        Assertions.assertEquals("registered Ann", this.service.register(new Customer("Ann", 34, "CZ"))); // <1>
        const rejected = Assertions.assertThrows(NotEligibleException, () => {
            this.service.register(new Customer("Bob", 15, "CZ"));
        });
        Assertions.assertEquals("Bob must be an adult in Europe", rejected.message); // <2>

        Assertions.assertEquals("deposited 100 for Ann", this.service.deposit(new Customer("Ann", 34, "DE"), 100));
        const tooSmall = Assertions.assertThrows(NotEligibleException, () => {
            this.service.deposit(new Customer("Ann", 34, "DE"), 99);
        });
        Assertions.assertEquals("Must be greater than or equal to 100", tooSmall.message); // <4>
    }

    @Test
    theCompiledExpressionsCarryTheExpectedType(): void {
        const context = new CompiledELContext();
        const factory = ELManager.getExpressionFactory();

        const condition = factory.createValueExpression(context,
            "#{ fn:adult(customer.age) && fn:inEurope(customer.country) }", Boolean); // <3>
        Assertions.assertTrue(condition instanceof CompiledExpression);
        Assertions.assertEquals(Boolean, condition.getExpectedType());

        const otherwise = factory.createValueExpression(context, "#{ customer.name += ' must be an adult in Europe' }", String);
        Assertions.assertTrue(otherwise instanceof CompiledExpression);
        Assertions.assertEquals(String, otherwise.getExpectedType());
    }
}
