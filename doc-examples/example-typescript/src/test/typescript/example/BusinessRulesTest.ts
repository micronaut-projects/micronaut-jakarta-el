import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { BusinessRules } from "./BusinessRules";
import { Customer } from "./Customer";
import { NotEligibleException } from "./NotEligibleException";

@MicronautTest
export class BusinessRulesTest {

    @Inject
    private rules!: BusinessRules;

    @Test
    theRulesGuardTheMethods(): void {
        Assertions.assertEquals("registered Ann", this.rules.register(new Customer("Ann", 34, "CZ")));
        const rejected = Assertions.assertThrows(NotEligibleException, () => {
            this.rules.register(new Customer("Bob", 15, "CZ"));
        });
        Assertions.assertEquals("Bob must be an adult in Europe", rejected.message);

        Assertions.assertEquals("deposited 101", this.rules.deposit(101));
        const tooSmall = Assertions.assertThrows(NotEligibleException, () => { this.rules.deposit(100); });
        Assertions.assertEquals("Must be greater than 100", tooSmall.message);
    }
}
