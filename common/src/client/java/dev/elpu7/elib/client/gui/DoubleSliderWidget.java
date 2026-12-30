package dev.elpu7.elib.client.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** A range slider whose label and optional tooltip are supplied by the caller. */
public final class DoubleSliderWidget extends AbstractSliderButton {
    private final double min;
    private final double max;
    private final double step;
    private final DoubleFunction<Component> label;
    private final DoubleFunction<Tooltip> tooltip;
    private final DoubleConsumer onChanged;

    /**
     * Creates a slider for a finite numeric range.
     *
     * @param x left edge of the widget
     * @param y top edge of the widget
     * @param width widget width
     * @param height widget height
     * @param min minimum value, inclusive
     * @param max maximum value, inclusive
     * @param step increment between selectable values, or zero for continuous values
     * @param initialValue initial value, clamped into the range
     * @param label creates the displayed label from the current value
     * @param tooltip creates an optional tooltip, or {@code null}
     * @param onChanged receives user-selected values
     */
    public DoubleSliderWidget(
        int x,
        int y,
        int width,
        int height,
        double min,
        double max,
        double step,
        double initialValue,
        DoubleFunction<Component> label,
        DoubleFunction<Tooltip> tooltip,
        DoubleConsumer onChanged
    ) {
        super(x, y, width, height, Component.empty(), normalize(initialValue, min, max));
        if (!Double.isFinite(step) || step < 0.0D) {
            throw new IllegalArgumentException("step must be finite and non-negative");
        }
        this.min = min;
        this.max = max;
        this.step = step;
        this.label = Objects.requireNonNull(label, "label");
        this.tooltip = tooltip;
        this.onChanged = Objects.requireNonNull(onChanged, "onChanged");
        updateMessage();
    }

    /**
     * Gets the slider's value in the caller's numeric range.
     *
     * @return the selected value after step rounding and range clamping
     */
    public double getActualValue() {
        if (value <= 0.0D) {
            return min;
        }
        if (value >= 1.0D) {
            return max;
        }
        double span = max - min;
        double actual = Double.isFinite(span) ? min + value * span : (1.0D - value) * min + value * max;
        if (step > 0.0D) {
            // Scaling first also works when subtraction would overflow.
            double steps = Double.isFinite(span) ? value * span / step : actual / step - min / step;
            if (steps < 0x1.0p52) {
                actual = Math.fma(Math.floor(steps + 0.5D), step, min);
            }
        }
        return Math.clamp(actual, min, max);
    }

    /**
     * Updates the widget after an external reset without calling {@code onChanged}.
     *
     * @param actualValue replacement value, clamped into the slider's range
     */
    public void syncFromValue(double actualValue) {
        value = normalize(actualValue, min, max);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        if (label == null) {
            return; // AbstractSliderButton may call this from its constructor.
        }
        double actual = getActualValue();
        setMessage(label.apply(actual));
        if (tooltip != null) {
            setTooltip(tooltip.apply(actual));
        }
    }

    @Override
    protected void applyValue() {
        onChanged.accept(getActualValue());
    }

    private static double normalize(double actualValue, double min, double max) {
        if (!Double.isFinite(min) || !Double.isFinite(max) || min >= max) {
            throw new IllegalArgumentException("min and max must be finite and min < max");
        }
        if (!Double.isFinite(actualValue)) {
            return 0.0D;
        }
        if (actualValue <= min) {
            return 0.0D;
        }
        if (actualValue >= max) {
            return 1.0D;
        }
        double span = max - min;
        return Double.isFinite(span) ? (actualValue - min) / span
            : (actualValue * 0.5D - min * 0.5D) / (max * 0.5D - min * 0.5D);
    }
}
