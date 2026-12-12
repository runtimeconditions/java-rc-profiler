package io.runtimeconditions.profiler;

import static io.runtimeconditions.profiler.TestSupport.copy;
import static io.runtimeconditions.profiler.TestSupport.generate;
import static io.runtimeconditions.profiler.TestSupport.packages;
import static io.runtimeconditions.profiler.TestSupport.workload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.runtimeconditions.profiler.TestSupport.Result;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A name resolves to the nearest declaration, as in Java: a local variable or parameter hides a field. */
class ShadowedNameTest {
    private static final String OWNED = "owned-kind-interface";
    private static final String DECLARE = "Bindings.service(new Http(URL), new Region(\"eu\"))";

    private static Result run(Path temp, String members) throws IOException {
        Path project = temp.resolve("project");
        copy(workload("owned"), project);
        Files.writeString(project.resolve("src/main/java/w/W.java"), """
                package w;

                import example.conformance.ownedkindinterface.Bindings;
                import example.conformance.ownedkindinterface.Http;
                import example.conformance.ownedkindinterface.Region;

                final class W {
                    static final String URL = "https://field.example.com";

                %s
                }
                """.formatted(members));
        return generate(project, packages(OWNED), "owned");
    }

    @ParameterizedTest(name = "a {0} hides the field and cannot be read statically")
    @CsvSource(delimiter = '|', value = {
            "parameter|static Object make(String URL) { return " + DECLARE + "; }",
            "local variable that is not final|static Object make() { String URL = System.getenv(\"ENDPOINT\"); return " + DECLARE + "; }",
            "final local variable without a value|static Object make(String v) { final String URL; URL = v; return " + DECLARE + "; }",
            "lambda parameter|static final java.util.function.Function<String, Object> MAKE = URL -> " + DECLARE + ";",
            "for-each variable|static void make(java.util.List<String> all) { for (String URL : all) { Object o = " + DECLARE + "; } }",
    })
    void aNameThatHidesTheFieldIsNotAConstant(String what, String members, @TempDir Path temp) throws IOException {
        Result result = run(temp, members);
        assertEquals(1, result.code(), what + ": " + result.out());
        assertEquals("", result.out());
        assertTrue(result.err().contains("this value cannot be determined statically"), result.err());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a final local variable with a value is used instead of the field|static Object make() { final String URL = \"https://local.example.com\"; return " + DECLARE + "; }|https://local.example.com",
            "the field is used when nothing hides it|static Object make() { return " + DECLARE + "; }|https://field.example.com",
            "a local variable declared after the use does not hide the field|static Object make() { Object o = " + DECLARE + "; String URL = \"later\"; return o; }|https://field.example.com",
    })
    void aNameThatResolvesToAConstantIsStillRead(String what, String members, String endpoint, @TempDir Path temp) throws IOException {
        Result result = run(temp, members);
        assertEquals(0, result.code(), result.err());
        assertTrue(result.out().contains("endpoint: " + endpoint), result.out());
    }
}
