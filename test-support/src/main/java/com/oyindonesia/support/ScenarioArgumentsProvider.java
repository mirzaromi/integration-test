package com.oyindonesia.support;

import com.oyindonesia.support.scenario.ScenarioDefinition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.support.AnnotationConsumer;

import java.io.File;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * JUnit 5 ArgumentsProvider that scans the "scenarios/" directory on the test
 * classpath and loads every *.json file as a {@link ScenarioDefinition}.
 *
 * Each scenario is wrapped with {@link org.junit.jupiter.params.provider.Arguments#of}
 * so JUnit displays the scenario's "description" field as the individual test name.
 */
public class ScenarioArgumentsProvider implements ArgumentsProvider {

    private static final String SCENARIOS_DIR = "scenarios";

    @Override
    public Stream<? extends Arguments> provideArguments(ExtensionContext context) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        String targetDir = SCENARIOS_DIR;
        Class<?> testClass = context.getTestClass().orElse(null);
        if (testClass != null) {
            String classSpecificDir = SCENARIOS_DIR + "/" + testClass.getSimpleName();
            if (cl.getResource(classSpecificDir) != null) {
                targetDir = classSpecificDir;
            }
        }

        URL dirUrl = cl.getResource(targetDir);
        if (dirUrl == null) {
            return Stream.empty();
        }

        File scenariosDir;
        try {
            scenariosDir = new File(dirUrl.toURI());
        } catch (Exception e) {
            throw new RuntimeException("Cannot resolve scenarios directory: " + dirUrl, e);
        }

        File[] jsonFiles = scenariosDir.listFiles((dir, name) -> name.endsWith(".json"));
        if (jsonFiles == null || jsonFiles.length == 0) {
            return Stream.empty();
        }

        // Sort alphabetically for stable test ordering
        List<File> sorted = Arrays.asList(jsonFiles);
        Collections.sort(sorted);

        final String relativeDir = targetDir;
        return sorted.stream()
                .map(f -> relativeDir + "/" + f.getName())
                .map(ScenarioLoader::load)
                .map(Arguments::of);
    }
}
