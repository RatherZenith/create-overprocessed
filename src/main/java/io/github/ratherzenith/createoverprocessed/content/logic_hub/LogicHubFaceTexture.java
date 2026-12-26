package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import net.minecraft.util.StringRepresentable;

/**
 * The five textures a single face of the logic hub can display.
 */
public enum LogicHubFaceTexture implements StringRepresentable {

    NONE("none"),
    INPUT("input"),
    INPUT_POWERED("input_powered"),
    OUTPUT("output"),
    OUTPUT_POWERED("output_powered");

    private final String name;

    LogicHubFaceTexture(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
