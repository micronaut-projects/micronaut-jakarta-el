import { Eligible, MinAmount } from "java:io.micronaut.el.example.eligible";
import { Singleton } from "java:jakarta.inject";
import type { long } from "micronaut";
import { Customer } from "./Customer";

@Singleton
export class RegistrationService {

    @Eligible({
        value: "#{ fn:adult(customer.age) && fn:inEurope(customer.country) }", // <1>
        otherwise: "#{ customer.name += ' must be an adult in Europe' }", // <2>
        name: "REGISTER" // <3>
    })
    register(customer: Customer): string {
        return `registered ${customer.name}`;
    }

    @Eligible("${ customer.country == Locale.GERMANY.country }") // <4>
    deposit(customer: Customer,
            @MinAmount({
                value: 100, inclusive: true,
                message: "Must be greater than ${inclusive == true ? 'or equal to ' : ''}{value}" // <5>
            }) amount: long): string {
        return `deposited ${amount} for ${customer.name}`;
    }
}
