package ru.macstudio.colorpicker.domain.service;

import java.util.ArrayList;
import java.util.List;

import ru.macstudio.colorpicker.domain.model.HighlightState;

/**
 * Сервис выделения палитры и назначения: цепочка политик, свёрнутая через
 * {@link HighlightState#merge(HighlightState)} в порядке списка.
 */
public final class HighlightService {

    private final List<HighlightPolicy> policies;

    public HighlightService() {
        this(List.of(new PaletteHighlightPolicy(), new AssignmentHighlightPolicy()));
    }

    public HighlightService(List<HighlightPolicy> policies) {
        List<HighlightPolicy> copy = new ArrayList<>();
        if (policies != null) {
            for (HighlightPolicy policy : policies) {
                if (policy != null) {
                    copy.add(policy);
                }
            }
        }
        this.policies = List.copyOf(copy);
    }

    public HighlightState state(HighlightPolicy.Context context) {
        HighlightState result = HighlightState.NONE;
        for (HighlightPolicy policy : policies) {
            result = result.merge(policy.highlight(context));
        }
        return result;
    }
}
