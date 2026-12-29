package gg.essential.vigilance.data;

import java.util.Collections;
import java.util.List;

public final class PropertyAttributesExt {
    public PropertyType getType() {
        return PropertyType.SWITCH;
    }

    public String getName() {
        return "";
    }

    public String getCategory() {
        return "";
    }

    public String getSubcategory() {
        return "";
    }

    public String getDescription() {
        return "";
    }

    public int getMin() {
        return 0;
    }

    public int getMax() {
        return 0;
    }

    public float getMinF() {
        return 0f;
    }

    public float getMaxF() {
        return 0f;
    }

    public int getIncrement() {
        return 1;
    }

    public List<String> getOptions() {
        return Collections.emptyList();
    }

    public boolean getAllowAlpha() {
        return true;
    }

    public String getPlaceholder() {
        return "";
    }

    public boolean getProtected() {
        return false;
    }

    public boolean getHidden() {
        return false;
    }
}
