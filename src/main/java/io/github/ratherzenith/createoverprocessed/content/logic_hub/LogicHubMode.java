package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import net.minecraft.util.StringRepresentable;

/**
 * The setting of one face of the logic hub.
 */
public enum LogicHubMode implements StringRepresentable, INamedIconOptions {

    NONE("none"),
    INPUT("input"),
    AND("and"),
    OR("or"),
    NAND("nand"),
    NOR("nor");

    private final String name;

    LogicHubMode(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    @Override
    public String getTranslationKey() {
        return "block.createoverprocessed.logic_hub.mode." + name;
    }

    @Override
    public AllIcons getIcon() {
        return LogicHubClientIcons.get(this);
    }

    public boolean isInput() {
        return this == INPUT;
    }

    public boolean isGate() {
        return this == AND || this == OR || this == NAND || this == NOR;
    }

    /**
     * Evaluates this gate against the global input bits. {@code all} is true when every INPUT
     * face is powered, {@code any} is true when at least one INPUT face is powered.
     */
    public boolean evaluate(boolean all, boolean any) {
        return switch (this) {
            case AND -> all;
            case OR -> any;
            case NAND -> !all;
            case NOR -> !any;
            default -> false;
        };
    }

    public static LogicHubMode byOrdinal(int ordinal) {
        LogicHubMode[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
    }
}
