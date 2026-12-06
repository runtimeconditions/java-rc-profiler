
package io.runtimeconditions.profiler;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.runtimeconditions.profiler.core.Json;
import io.runtimeconditions.profiler.core.ProfilerException;
import io.runtimeconditions.profiler.profile.ProfileBuilder;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileBuilderTest {

    @Test
    void duplicateConditionNamesAreRejected() {
        ObjectNode profile = Json.object();
        profile.put("apiVersion", "runtimeconditions.io/v1alpha1");
        profile.put("kind", "RuntimeConditionsProfile");
        profile.putObject("metadata").put("name", "duplicate-names");
        profile.putObject("workload").put("uri", "https://example.com/workload");

        profile.putArray("extensions").add("https://runtimeconditions.io/conformance/owned-kind-interface:1.0.0");

        ArrayNode conditions = profile.putArray("conditions");
        conditions.add(condition("region", "eu"));
        conditions.add(condition("region", "us"));

        ProfilerException exception = assertThrows(ProfilerException.class,() -> ProfileBuilder.validate(profile, List.of()));

        assertTrue(exception.getMessage().toLowerCase().contains("duplicate"),exception.getMessage());
    }

    private ObjectNode condition(String name, String region) {
        ObjectNode condition = Json.object();
        condition.put("name", name);
        condition.put("kind", "service");
        condition.putObject("interface").put("type", "http").put("endpoint", "https://example.com");
        condition.put("region", region);
        return condition;
    }
}
