import { ELEnvironment, ELExpression, ELFunctions, ELVariable } from "java:io.micronaut.el.annotation";
import { Double, Math, String } from "java:java.lang";
import { List } from "java:java.util";
import { Book } from "./Book";
import { TextFunctions } from "./TextFunctions";

@ELEnvironment({
    variables: [
        ELVariable({ name: "book", type: Book }),
        ELVariable({ name: "books", type: List }) // <1>
    ],
    imports: Math, // <2>
    functions: ELFunctions({ value: TextFunctions, prefix: "text" }) // <3>
})
@ELExpression({ value: "${text:shout(book.title)}", expectedType: String, name: "SHOUTED" }) // <4>
@ELExpression({ value: "${text:initials(book.title)}", expectedType: String, name: "INITIALS" })
@ELExpression({ value: "${Math.max(book.unitPrice, 25.0)}", expectedType: Double, name: "FLOOR_PRICE" }) // <5>
@ELExpression({
    value: "${books.stream().filter(b -> b.unitPrice > 10).map(b -> b.title).toList()}", // <6>
    expectedType: List,
    name: "EXPENSIVE_TITLES"
})
@ELExpression({ expression: "${(price -> price * 2)(book.unitPrice)}", expectedType: Double, name: "DOUBLED" }) // <7>
@ELExpression({
    expression: "${discount = (price, percent) -> price * (100 - percent) / 100; discount(book.unitPrice, 25)}", // <8>
    expectedType: Double,
    name: "DISCOUNTED"
})
@ELExpression({
    expression: "${books.stream().sorted((a, b) -> a.unitPrice - b.unitPrice).map(b -> b.title).toList()}", // <9>
    expectedType: List,
    name: "BY_PRICE"
})
export class CatalogExpressions {
}
