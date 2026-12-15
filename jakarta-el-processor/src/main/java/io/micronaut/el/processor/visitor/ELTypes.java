/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.el.processor.visitor;

import io.micronaut.core.annotation.AnnotationClassValue;
import io.micronaut.core.annotation.AnnotationValue;
import io.micronaut.core.annotation.Internal;
import io.micronaut.inject.ast.ClassElement;
import io.micronaut.inject.ast.ElementModifier;
import io.micronaut.inject.ast.MethodElement;
import io.micronaut.inject.ast.FieldElement;
import io.micronaut.inject.ast.PrimitiveElement;
import io.micronaut.inject.visitor.VisitorContext;
import io.micronaut.sourcegen.model.ClassTypeDef;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Optional;

/**
 * The resolution of the types referenced by the annotations of the module.
 *
 * @author Denis Stepanov
 * @since 1.0
 */
@Internal
public final class ELTypes {

    private static final String COMPANION = "$Companion";

    private ELTypes() {
    }

    /**
     * @param name    The name of the type
     * @param context The visitor context
     * @return The resolved type
     */
    static ClassElement resolve(String name, VisitorContext context) {
        if (name.startsWith("[")) {
            int dimensions = 0;
            while (name.charAt(dimensions) == '[') {
                dimensions++;
            }
            String component = switch (name.charAt(dimensions)) {
                case 'Z' -> "boolean";
                case 'B' -> "byte";
                case 'S' -> "short";
                case 'I' -> "int";
                case 'J' -> "long";
                case 'C' -> "char";
                case 'F' -> "float";
                case 'D' -> "double";
                case 'L' -> name.substring(dimensions + 1, name.length() - 1).replace('/', '.');
                default -> throw new IllegalStateException("Cannot resolve the type " + name);
            };
            ClassElement type = resolve(component, context);
            for (int i = 0; i < dimensions; i++) {
                type = type.toArray();
            }
            return type;
        }
        if (name.endsWith("[]")) {
            return resolve(name.substring(0, name.length() - 2), context).toArray();
        }
        return switch (name) {
            case "void" -> PrimitiveElement.VOID;
            case "boolean" -> PrimitiveElement.BOOLEAN;
            case "byte" -> PrimitiveElement.BYTE;
            case "short" -> PrimitiveElement.SHORT;
            case "int" -> PrimitiveElement.INT;
            case "long" -> PrimitiveElement.LONG;
            case "char" -> PrimitiveElement.CHAR;
            case "float" -> PrimitiveElement.FLOAT;
            case "double" -> PrimitiveElement.DOUBLE;
            default -> context.getClassElement(name)
                .orElseThrow(() -> new IllegalStateException("Cannot resolve the type " + name));
        };
    }

    /**
     * @param annotation The annotation
     * @param member     The member holding a class value
     * @param context    The visitor context
     * @return The resolved type
     */
    static Optional<ClassElement> resolveMember(AnnotationValue<?> annotation,
                                                String member,
                                                VisitorContext context) {
        return annotation.annotationClassValue(member)
            .map(AnnotationClassValue::getName)
            .map(name -> resolve(name, context));
    }

    /**
     * @param annotation The annotation
     * @param member     The member holding class values
     * @param context    The visitor context
     * @return The resolved types
     */
    static List<ClassElement> resolveMembers(AnnotationValue<?> annotation,
                                             String member,
                                             VisitorContext context) {
        List<ClassElement> types = new ArrayList<>();
        for (AnnotationClassValue<?> value : annotation.annotationClassValues(member)) {
            types.add(resolve(value.getName(), context));
        }
        return types;
    }

    /**
     * @param annotation The annotation
     * @param member     The member holding nested annotations
     * @param type       The type of the nested annotations
     * @param <T>        The type of the nested annotations
     * @return The nested annotations
     */
    static <T extends Annotation> List<AnnotationValue<T>> nested(AnnotationValue<?> annotation,
                                                                  String member,
                                                                  Class<T> type) {
        return annotation.getAnnotations(member, type);
    }

    /**
     * Whether the method is invoked statically. KSP reports the {@code @JvmStatic} functions of a Kotlin object
     * as instance methods, while the class has the static bridge the JVM invokes.
     *
     * @param method The method
     * @return True if the method is static on the JVM
     */
    public static boolean isStatic(MethodElement method) {
        return method.isStatic() || method.hasAnnotation("kotlin.jvm.JvmStatic");
    }

    /**
     * The class a static function is invoked on. A {@code @JvmStatic} function of a Kotlin companion object is
     * declared on the companion, while the JVM static method it generates belongs to the enclosing class.
     *
     * @param method The method
     * @return The class declaring the static method on the JVM
     */
    public static ClassTypeDef staticOwner(MethodElement method) {
        ClassElement declaring = method.getDeclaringType();
        if (method.hasAnnotation("kotlin.jvm.JvmStatic") && isCompanion(declaring)) {
            String name = declaring.getName();
            return ClassTypeDef.of(name.substring(0, name.length() - COMPANION.length()));
        }
        // the raw class: a static method is named on the class, never on a parameterization of it, which the type of
        // an instance it is invoked through may well be, as an Optional<String> is
        return ClassTypeDef.of(declaring.getName(), declaring.isInterface());
    }

    /**
     * @param type The type
     * @return Whether the type is the companion object of a Kotlin class; KSP names it {@code Outer$Companion}
     */
    public static boolean isCompanion(ClassElement type) {
        return type.getName().endsWith(COMPANION);
    }

    /**
     * The class literals a {@code Class[]} member of a repeatable annotation names, read from the Java
     * mirrors, which is the only place a primitive one survives: the neutral metadata drops it.
     *
     * <p>For a class the Kotlin processor compiles, the metadata names the wrapper of a primitive literal, and
     * the primitive is read from the KSP model instead. Nothing is recovered for a class the Groovy processor
     * compiles, so the annotation has to name the wrapper type there. Reaching a helper at all would load types
     * of the processor of another language, which the compiler does not have on its classpath, so the language
     * is checked first.</p>
     *
     * @param nativeType          The native element carrying the annotation
     * @param annotationName      The name of the annotation
     * @param discriminatorMembers The members telling the declarations apart, since an aliased member is
     *                             recorded under the name that was written
     * @param discriminatorValue  The value identifying the declaration
     * @param nameMember          The member naming the declaration
     * @param nameValue           The name identifying it, empty when it declares none
     * @param member              The member to read
     * @param context             The visitor context
     * @return The types the member names, empty when they cannot be recovered
     */
    static List<ClassElement> resolveDeclaredMemberTypes(Object nativeType,
                                                         String annotationName,
                                                         List<String> discriminatorMembers,
                                                         String discriminatorValue,
                                                         String nameMember,
                                                         String nameValue,
                                                         String member,
                                                         List<ClassElement> recovered,
                                                         VisitorContext context) {
        if (context.getLanguage() == VisitorContext.Language.KOTLIN) {
            // the metadata keeps every literal of a Kotlin source, a primitive as its wrapper: the KSP model
            // tells Int::class from Integer::class
            List<List<ClassElement>> declarations = KotlinAnnotationTypes.resolveRepeatableMemberTypes(nativeType,
                annotationName, discriminatorMembers, discriminatorValue, nameMember, nameValue, member, recovered);
            if (declarations.isEmpty() || declarations.stream().map(ELTypes::names).distinct().count() != 1) {
                return recovered;
            }
            return declarations.get(0);
        }
        if (context.getLanguage() != VisitorContext.Language.JAVA) {
            return recovered;
        }
        List<List<ClassElement>> declarations = JavaAnnotationTypes.resolveRepeatableMemberTypes(nativeType,
            annotationName, discriminatorMembers, discriminatorValue, nameMember, nameValue, member, context);
        if (declarations.size() == 1) {
            // the name identified exactly one declaration, so its types are the declared ones whatever the
            // metadata kept of them
            return declarations.get(0);
        }
        // the discriminator repeats, so the declaration is the one whose types are what the metadata kept
        // once the primitives it drops are removed; anything else would take another declaration's types
        List<ClassElement> match = null;
        for (List<ClassElement> declared : declarations) {
            if (!names(withoutPrimitives(declared)).equals(names(recovered))) {
                continue;
            }
            if (match != null && !names(match).equals(names(declared))) {
                return recovered;
            }
            match = declared;
        }
        return match == null ? recovered : match;
    }

    private static List<ClassElement> withoutPrimitives(List<ClassElement> types) {
        return types.stream().filter(type -> !type.isPrimitive()).toList();
    }

    private static List<String> names(List<ClassElement> types) {
        return types.stream().map(ClassElement::getName).toList();
    }

    /**
     * Whether an interface can be the target of a generated Java lambda. Sealed Java interfaces cannot be
     * implemented by the synthetic lambda class, even when they declare a single abstract method.
     *
     * @param type The interface
     * @param context The visitor context
     * @return True when generated code may use the interface as a lambda target
     */
    public static boolean isFunctionalInterfaceCandidate(ClassElement type, VisitorContext context) {
        return type.isInterface() && (context.getLanguage() != VisitorContext.Language.JAVA
            || JavaAnnotationTypes.isFunctionalInterfaceCandidate(type.getNativeType()));
    }

    /**
     * Whether the field is a public static field of the class. The visibility is read from the modifiers: KSP
     * reports a public field of a Java library class as private through {@code isPublic()} and
     * {@code isPrivate()}, while its modifiers are right.
     *
     * @param field The field
     * @return True if the field is readable statically
     */
    public static boolean isPublicStatic(FieldElement field) {
        Set<ElementModifier> modifiers = field.getModifiers();
        return modifiers.contains(ElementModifier.STATIC) && modifiers.contains(ElementModifier.PUBLIC);
    }
}
