/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.api.util;

import team.unnamed.mocha.parser.MolangParser;
import team.unnamed.mocha.parser.ast.AccessExpression;
import team.unnamed.mocha.parser.ast.ArrayAccessExpression;
import team.unnamed.mocha.parser.ast.BinaryExpression;
import team.unnamed.mocha.parser.ast.CallExpression;
import team.unnamed.mocha.parser.ast.ExecutionScopeExpression;
import team.unnamed.mocha.parser.ast.Expression;
import team.unnamed.mocha.parser.ast.ExpressionVisitor;
import team.unnamed.mocha.parser.ast.TernaryConditionalExpression;
import team.unnamed.mocha.parser.ast.UnaryExpression;
import team.unnamed.mocha.runtime.ExpressionInterpreter;
import team.unnamed.mocha.runtime.Scope;
import team.unnamed.mocha.runtime.value.MutableObjectBinding;
import team.unnamed.mocha.runtime.value.NumberValue;
import team.unnamed.mocha.runtime.value.Value;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("UnstableApiUsage")
public final class MoLangEngine {

    public static Value eval(final Scope scope, final String expression) throws IOException {
        return eval(scope, parse(expression));
    }

    public static Value eval(final Scope scope, final List<Expression> expressions) {
        final Scope localScope = scope.copy();
        final MutableObjectBinding tempBinding = new MutableObjectBinding();
        localScope.set("temp", tempBinding);
        localScope.set("t", tempBinding);
        localScope.readOnly(true);

        final ExpressionInterpreter<Void> evaluator = new ExpressionInterpreter<>(null, localScope);
        evaluator.warnOnReflectiveFunctionUsage(false);

        Value lastResult = NumberValue.zero();
        for (Expression expression : expressions) {
            lastResult = expression.visit(evaluator);
            final Value returnValue = evaluator.popReturnValue();
            if (returnValue != null) {
                lastResult = returnValue;
                break;
            }
        }

        return lastResult;
    }

    public static List<Expression> parse(final String expression) throws IOException {
        try (StringReader reader = new StringReader(expression)) {
            return parse(reader);
        }
    }

    public static List<Expression> parse(final Reader reader) throws IOException {
        return new ArrayList<>(MolangParser.parser(reader).parseAll()).stream().map(MoLangEngine::compareText).toList();
    }

    /** The interpreter compares everything as numbers, which makes any two texts equal. */
    private static Expression compareText(final Expression expression) {
        if (expression instanceof BinaryExpression binary) {
            binary.left(compareText(binary.left()));
            binary.right(compareText(binary.right()));
            return binary.op() == BinaryExpression.Op.EQ || binary.op() == BinaryExpression.Op.NEQ ? new Comparison(binary) : binary;
        } else if (expression instanceof UnaryExpression unary) {
            unary.expression(compareText(unary.expression()));
        } else if (expression instanceof TernaryConditionalExpression ternary) {
            ternary.condition(compareText(ternary.condition()));
            ternary.trueExpression(compareText(ternary.trueExpression()));
            ternary.falseExpression(compareText(ternary.falseExpression()));
        } else if (expression instanceof AccessExpression access) {
            access.object(compareText(access.object()));
        } else if (expression instanceof ArrayAccessExpression access) {
            access.array(compareText(access.array()));
            access.index(compareText(access.index()));
        } else if (expression instanceof CallExpression call) {
            if (call.function() instanceof UnaryExpression unary) { // the parser reads !f(x) as (!f)(x)
                return compareText(new UnaryExpression(unary.op(), new CallExpression(unary.expression(), call.arguments())));
            }
            return new CallExpression(compareText(call.function()), call.arguments().stream().map(MoLangEngine::compareText).toList());
        } else if (expression instanceof ExecutionScopeExpression scope) {
            return new ExecutionScopeExpression(scope.expressions().stream().map(MoLangEngine::compareText).toList());
        }
        return expression;
    }

    private record Comparison(BinaryExpression expression) implements Expression {

        @Override
        @SuppressWarnings("unchecked")
        public <R> R visit(final ExpressionVisitor<R> visitor) {
            if (this.expression.left().visit(visitor) instanceof Value left && this.expression.right().visit(visitor) instanceof Value right) {
                final boolean equal = left.isString() || right.isString()
                    ? left.isString() && right.isString() && left.getAsString().equals(right.getAsString())
                    : left.getAsNumber() == right.getAsNumber();
                return (R) Value.of(equal == (this.expression.op() == BinaryExpression.Op.EQ));
            }
            return this.expression.visit(visitor);
        }

    }

    private MoLangEngine() {
    }

}
