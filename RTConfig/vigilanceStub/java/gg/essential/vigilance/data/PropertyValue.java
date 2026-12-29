package gg.essential.vigilance.data;

import gg.essential.vigilance.Vigilant;

public abstract class PropertyValue {
    public abstract Object getValue(Vigilant instance);

    public abstract void setValue(Object value, Vigilant instance);
}
