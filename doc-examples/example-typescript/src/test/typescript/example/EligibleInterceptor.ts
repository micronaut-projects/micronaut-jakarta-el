import { InterceptorBean } from "java:io.micronaut.aop";
import type { MethodInterceptor, MethodInvocationContext } from "java:io.micronaut.aop";
import type { AnnotationValue } from "java:io.micronaut.core.annotation";
import { CompiledELContext } from "java:io.micronaut.el";
import { ConstraintMessages, Eligible, MinAmount } from "java:io.micronaut.el.example.eligible";
import { ELManager } from "java:jakarta.el";
import type { ValueExpression } from "java:jakarta.el";
import { Singleton } from "java:jakarta.inject";
import { Boolean, String } from "java:java.lang";
import type { JavaClassOf } from "micronaut";
import { NotEligibleException } from "./NotEligibleException";

@Singleton
@InterceptorBean(Eligible) // <1>
export class EligibleInterceptor implements MethodInterceptor.Required<any, any> {

    private readonly conditions = new Map<string, ValueExpression>();
    private readonly messages = new Map<string, ValueExpression>();

    intercept(context: MethodInvocationContext<any, any>): any {
        const elContext = new CompiledELContext();
        const parameters = context.getParameterValueMap();
        parameters.forEach((name, value) => { elContext.setBean(name, value); }); // <2>

        for (const argument of context.getArguments()) { // <5>
            const constraint = argument.getAnnotationMetadata().getAnnotation(MinAmount);
            const value = parameters.get(argument.getName());
            if (constraint !== null && typeof value === "number" && !this.satisfies(constraint, value)) {
                throw new NotEligibleException(ConstraintMessages.interpolate(constraint, value)); // <6>
            }
        }

        const condition = context.stringValue(Eligible).orElseThrow(); // <3>
        if (this.expression(this.conditions, elContext, condition, Boolean).getValue(elContext) === true) {
            return context.proceed();
        }
        const otherwise = context.stringValue(Eligible, "otherwise").orElse("");
        throw new NotEligibleException(otherwise
            ? this.expression(this.messages, elContext, otherwise, String).getValue(elContext) as string
            : `${context.getMethodName()} requires ${condition}`);
    }

    private satisfies(constraint: AnnotationValue<any>, amount: number): boolean {
        const minimum = constraint.longValue().orElseThrow();
        return constraint.booleanValue("inclusive").orElse(false) ? amount >= minimum : amount > minimum;
    }

    private expression(expressions: Map<string, ValueExpression>, elContext: CompiledELContext, text: string,
                       expectedType: JavaClassOf<any>): ValueExpression {
        let expression = expressions.get(text);
        if (expression === undefined) {
            expression = ELManager.getExpressionFactory().createValueExpression(elContext, text, expectedType); // <4>
            expressions.set(text, expression);
        }
        return expression;
    }
}
