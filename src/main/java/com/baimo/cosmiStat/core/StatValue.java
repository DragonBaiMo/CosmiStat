package com.baimo.cosmiStat.core;

/**
 * 代表一次映射中的单个属性值。
 * percent 为 true 时，value 表示相对百分比 (如 0.15)；
 * percent 为 false 时，value 表示平值(additive)。
 */
public class StatValue {
    private final double value;
    private final boolean percent;

    public StatValue(double value, boolean percent) {
        this.value = value;
        this.percent = percent;
    }

    public double getValue() {
        return value;
    }

    public boolean isPercent() {
        return percent;
    }
} 