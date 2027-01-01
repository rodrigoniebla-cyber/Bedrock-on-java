package net.raphimc.viabedrock.api.util;

import org.junit.jupiter.api.Test;
import team.unnamed.mocha.runtime.Scope;
import team.unnamed.mocha.runtime.value.Function;
import team.unnamed.mocha.runtime.value.MutableObjectBinding;
import team.unnamed.mocha.runtime.value.Value;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("UnstableApiUsage")
final class MoLangEngineTest {

    @Test
    void comparesTexts() throws IOException {
        assertFalse(eval("'up' == 'west'"));
        assertTrue(eval("'up' == 'up'"));
        assertTrue(eval("'up' != 'west'"));
        assertFalse(eval("q.block_state('face') == 'west' || q.block_state('face') == 'east'"));
        assertTrue(eval("q.block_state('face') == 'down' || q.block_state('face') == 'up'"));
        assertTrue(eval("!(q.block_state('face') == 'west') && (q.block_state('face') == 'up' ? 1 : 0)"));
        assertFalse(eval("q.block_state('age') == 'up'"));
    }

    @Test
    void negatesTheResultOfAFunction() throws IOException {
        assertTrue(eval("!q.block_state('off')"));
        assertFalse(eval("!q.block_state('age')"));
        assertTrue(eval("!q.block_state('off') && q.block_state('age')"));
    }

    @Test
    void stillComparesNumbers() throws IOException {
        assertTrue(eval("q.block_state('age') == 3"));
        assertFalse(eval("q.block_state('age') == 2"));
        assertTrue(eval("q.block_state('age') >= 2 && 1 == true"));
    }

    private static boolean eval(final String expression) throws IOException {
        final Function<Void> state = (context, arguments) -> switch (arguments.next().eval().getAsString()) {
            case "age" -> Value.of(3D);
            case "off" -> Value.of(0D);
            default -> Value.of("up");
        };
        final MutableObjectBinding query = new MutableObjectBinding();
        query.set("block_state", state);
        final Scope scope = Scope.create();
        scope.set("q", query);
        return MoLangEngine.eval(scope, expression).getAsBoolean();
    }
}
