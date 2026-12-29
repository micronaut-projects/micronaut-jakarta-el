import { Introspected } from "java:io.micronaut.core.annotation";
import type { int } from "micronaut";

@Introspected
export class Customer {

    constructor(readonly name: string, readonly age: int, readonly country: string) {
    }
}
