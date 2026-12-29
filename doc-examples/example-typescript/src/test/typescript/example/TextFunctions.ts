import { ELFunction } from "java:io.micronaut.el.annotation";

export class TextFunctions {

    @ELFunction // <1>
    static shout(text: string): string {
        return text.toUpperCase() + "!";
    }

    @ELFunction("initials") // <2>
    static initialsOf(text: string): string {
        return text.split(" ").map(word => word.charAt(0)).join("");
    }
}
