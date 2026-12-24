import { CompiledELContext } from "java:io.micronaut.el";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { Inject } from "java:jakarta.inject";
import { Boolean } from "java:java.lang";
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
    theExpressionsCarryTheExpectedType(): void {
        const condition = ELManager.getExpressionFactory().createValueExpression(new CompiledELContext(),
            "#{ fn:adult(customer.age) && fn:inEurope(customer.country) }", Boolean); // <3>
        Assertions.assertEquals(Boolean, condition.getExpectedType());
    }
}
