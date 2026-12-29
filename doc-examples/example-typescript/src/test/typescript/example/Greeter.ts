import { Executable } from "java:io.micronaut.context.annotation";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class Greeter {

    @Executable // <1>
    greet(name: string): string {
        return `Hello ${name}`;
    }
}
