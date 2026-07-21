package com.oyindonesia.support;

import com.oyindonesia.support.scenario.ScenarioDefinition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.support.AnnotationConsumer;

import java.util.stream.Stream;

/**
 * JUnit 5 {@link ArgumentsProvider} that loads scenario JSON declared on
 * {@link ScenarioTest}.
 *
 * <p>The provider receives the annotation via {@link AnnotationConsumer}, reads
 * its {@link ScenarioTest#value()} attribute (a classpath-relative path), and
 * delegates loading to {@link ScenarioLoader#loadAll(String)}.</p>
 *
 * <p>A file may define one scenario or many. Each scenario becomes its own
 * parameterized test invocation and appears separately in the report.</p>
 *
 * <p>No directory scanning is performed. The binding between an IT class and its
 * scenario file is explicit and visible in the source code.</p>
 */
public class ScenarioArgumentsProvider
        implements ArgumentsProvider, AnnotationConsumer<ScenarioTest> {

    private String scenarioFile;

    @Override
    public void accept(ScenarioTest annotation) {
        this.scenarioFile = annotation.value();
    }

    @Override
    public Stream<? extends Arguments> provideArguments(ExtensionContext context) {
        return ScenarioLoader.loadAll(scenarioFile).stream().map(Arguments::of);
    }
}
