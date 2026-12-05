package javevolution.evolution;

import java.util.Locale;

/** What the creature is rewarded for during a trial. */
public enum Goal {
    RUN("run", "lab.goal.run"),
    SPRINT("sprint", "lab.goal.sprint"),
    JUMP("jump", "lab.goal.jump"),
    BALANCE("balance", "lab.goal.balance");

    private final String id;
    private final String labelKey;

    Goal(String id, String labelKey) {
        this.id = id;
        this.labelKey = labelKey;
    }

    public String id() {
        return id;
    }

    public String labelKey() {
        return labelKey;
    }

    public static Goal parse(String value) {
        if (value != null) {
            String lower = value.toLowerCase(Locale.ROOT);
            for (Goal goal : values()) {
                if (goal.id.equals(lower)) {
                    return goal;
                }
            }
        }
        return RUN;
    }
}
