import { CompiledELContext } from "java:io.micronaut.el";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { ELManager } from "java:jakarta.el";
import { Double, String } from "java:java.lang";
import { List } from "java:java.util";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";

@MicronautTest
export class CatalogExpressionsTest {

    @Test
    functionsImportsAndCollections(): void {
        const context = new CompiledELContext()
            .setBean("book", new Book("Jakarta EL", "reference", 20))
            .setBean("books", [new Book("Jakarta EL", "reference", 20), new Book("Leaflet", "marketing", 2)]);
        const factory = ELManager.getExpressionFactory();

        Assertions.assertEquals("JAKARTA EL!", factory.createValueExpression(context, "${text:shout(book.title)}", String).getValue(context));
        Assertions.assertEquals("JE", factory.createValueExpression(context, "${text:initials(book.title)}", String).getValue(context));
        Assertions.assertEquals(25, factory.createValueExpression(context, "${Math.max(book.unitPrice, 25.0)}", Double).getValue(context));
        Assertions.assertEquals("[Jakarta EL]", `${factory.createValueExpression(context,
            "${books.stream().filter(b -> b.unitPrice > 10).map(b -> b.title).toList()}", List).getValue(context)}`);
        Assertions.assertEquals(40, factory.createValueExpression(context, "${(price -> price * 2)(book.unitPrice)}", Double).getValue(context));
        Assertions.assertEquals(15, factory.createValueExpression(context,
            "${discount = (price, percent) -> price * (100 - percent) / 100; discount(book.unitPrice, 25)}", Double).getValue(context));
        Assertions.assertEquals("[Leaflet, Jakarta EL]", `${factory.createValueExpression(context,
            "${books.stream().sorted((a, b) -> a.unitPrice - b.unitPrice).map(b -> b.title).toList()}", List).getValue(context)}`);
    }
}
