package gg.essential.vigilance.data;

import gg.essential.vigilance.Vigilant;

public abstract class CallablePropertyValue extends PropertyValue {
    @Override
    public Object getValue(Vigilant instance) {
        throw new IllegalStateException();
    }

    @Override
    public void setValue(Object value, Vigilant instance) {
        throw new IllegalStateException();
    }

    public abstract void invoke(Vigilant instance);
}
