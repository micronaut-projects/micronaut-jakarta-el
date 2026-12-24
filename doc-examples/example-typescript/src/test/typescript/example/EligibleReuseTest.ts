import { Eligible } from "java:io.micronaut.el.example.eligible";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject, Singleton } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Customer } from "./Customer";
import { NotEligibleException } from "./NotEligibleException";

@Singleton
export class NameService {

    // as a condition the name is a Boolean, which is only true for "true", and as a message it is a String
    @Eligible({ value: "${ customer.name }", otherwise: "${ customer.name }" })
    check(customer: Customer): string {
        return customer.name;
    }
}

@MicronautTest
export class EligibleReuseTest {

    @Inject
    private service!: NameService;

    @Test
    theSameTextIsAConditionAndAMessage(): void {
        const rejected = Assertions.assertThrows(NotEligibleException, () => {
            this.service.check(new Customer("Bob", 15, "CZ"));
        });
        Assertions.assertEquals("Bob", rejected.message);
    }
}
