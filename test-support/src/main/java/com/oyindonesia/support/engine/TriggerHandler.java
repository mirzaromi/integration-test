package com.oyindonesia.support.engine;

import com.oyindonesia.support.scenario.StepDefinition;

/**
 * Performs the action a step is testing — the one thing every step must do.
 *
 * <p>The handler's {@link #type()} is matched against {@code step.type}. Unlike
 * seeds and assertions, a trigger reads its configuration from the step itself
 * rather than from a same-named key, because the existing vocabulary puts an HTTP
 * trigger's details in {@code step.request} and an event trigger's in
 * {@code step.publish}. A new trigger is free to claim its own key.</p>
 */
public interface TriggerHandler {

    /** The {@code step.type} value this handler is responsible for. */
    String type();

    /**
     * Executes the step's action.
     *
     * @param step      the whole step, so the handler can read whichever section it owns
     * @param stepIndex position in the scenario, used to key any captured response
     * @param context   connections, configuration and prior step responses
     */
    void trigger(StepDefinition step, int stepIndex, ExecutionContext context) throws Exception;
}
