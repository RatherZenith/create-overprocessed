package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import com.simibubi.create.foundation.gui.AllIcons;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

/**
 * Client-side icon instances for the six logic hub modes.
 */
public final class LogicHubClientIcons {

    private static final AllIcons[] ICONS = new AllIcons[LogicHubMode.values().length];

    static {
        ICONS[LogicHubMode.NONE.ordinal()] =
            icon("none");
        ICONS[LogicHubMode.INPUT.ordinal()] =
            icon("input");
        ICONS[LogicHubMode.AND.ordinal()] =
            icon("and");
        ICONS[LogicHubMode.OR.ordinal()] =
            icon("or");
        ICONS[LogicHubMode.NAND.ordinal()] =
            icon("nand");
        ICONS[LogicHubMode.NOR.ordinal()] =
            icon("nor");
    }

    private LogicHubClientIcons() {
    }

    private static AllIcons icon(String name) {
        return new LogicHubIcon(
            CreateOverprocessed.asResource("textures/block/logic_hub/slider/" + name + ".png"));
    }

    public static AllIcons get(LogicHubMode mode) {
        return ICONS[mode.ordinal()];
    }
}
