import { Eligible, MinAmount } from "java:io.micronaut.el.example.eligible";
import { Singleton } from "java:jakarta.inject";
import type { long } from "micronaut";
import { Customer } from "./Customer";

@Singleton
export class BusinessRules {

    // tag::register[]
    @Eligible({
        value: "#{ fn:adult(customer.age) && fn:inEurope(customer.country) }",
        otherwise: "#{ customer.name += ' must be an adult in Europe' }"
    })
    register(customer: Customer): string {
        return `registered ${customer.name}`;
    }
    // end::register[]

    // tag::deposit[]
    @Eligible("#{ amount > 0 }")
    deposit(@MinAmount({ value: 100 }) amount: long): string {
        // its default message: "Must be greater than ${inclusive == true ? 'or equal to ' : ''}{value}"
        return `deposited ${amount}`;
    }
    // end::deposit[]
}
