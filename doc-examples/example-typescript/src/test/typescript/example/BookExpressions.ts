import { ELEnvironment, ELExpression, ELMethodExpression, ELVariable } from "java:io.micronaut.el.annotation";
import { Double, String } from "java:java.lang";
import { Book } from "./Book";

@ELEnvironment({ variables: [ELVariable({ name: "book", type: Book })] }) // <1>
@ELExpression({ value: "${book.title}", expectedType: String, name: "TITLE" }) // <2>
@ELExpression({ value: "Book: ${book.title} at ${book.unitPrice}", expectedType: String, name: "SUMMARY" }) // <3>
@ELExpression({ value: "${book.unitPrice > 15 ? 'expensive' : 'cheap'}", expectedType: String, name: "PRICE_BAND" })
@ELMethodExpression({ value: "${book.discounted(10)}", expectedReturnType: Double, name: "DISCOUNTED" }) // <4>
export class BookExpressions {
}
