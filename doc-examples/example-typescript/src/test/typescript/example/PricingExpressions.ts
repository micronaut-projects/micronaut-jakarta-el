import { ELEnvironment, ELExpression, ELVariable } from "java:io.micronaut.el.annotation";
import { Double, String } from "java:java.lang";
import { Book } from "./Book";

@ELEnvironment({ variables: [ELVariable({ name: "book", type: Book })] }) // <1>
@ELExpression({ value: "${pricing:quote(book, 3)}", expectedType: Double, name: "QUOTE" }) // <2>
@ELExpression({ value: "${pricing:quote(book, 3) += ' ' += pricing:currency()}", expectedType: String, name: "PRICED" }) // <3>
export class PricingExpressions {
}
