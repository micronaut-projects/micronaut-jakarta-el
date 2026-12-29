import { ELFunction } from "java:io.micronaut.el.annotation";
import { Singleton } from "java:jakarta.inject";
import type { int } from "micronaut";
import { Book } from "./Book";

@Singleton // <1>
export class PricingService {

    private readonly discount = 0.1;

    @ELFunction({ prefix: "pricing" }) // <2>
    quote(book: Book, quantity: int): number {
        return book.unitPrice * quantity * (1 - this.discount);
    }

    @ELFunction({ prefix: "pricing", name: "currency" }) // <3>
    static currencyCode(): string {
        return "EUR";
    }
}
