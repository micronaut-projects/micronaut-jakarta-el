import { Executable } from "java:io.micronaut.context.annotation";
import { Introspected } from "java:io.micronaut.core.annotation";

@Introspected // <1>
export class Book {

    constructor(readonly title: string, // <2>
                readonly category: string,
                readonly unitPrice: number) {
    }

    @Executable // <3>
    discounted(percent: number): number {
        return this.unitPrice * (100 - percent) / 100;
    }
}
