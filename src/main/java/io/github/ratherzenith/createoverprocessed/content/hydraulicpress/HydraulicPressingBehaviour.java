package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import com.simibubi.create.content.kinetics.press.PressingBehaviour;

/**
 * Pressing behaviour whose strokes are paid for with lava: every new stroke consumes 4 buckets, and
 * a stroke only starts while at least that much is stored.
 *
 * <p>Cycle length, head motion and belt processing are entirely the vanilla press behaviour. World
 * and basin modes are refused, matching the machine's design.
 */
public class HydraulicPressingBehaviour extends PressingBehaviour {

    private final HydraulicPressBlockEntity press;

    public HydraulicPressingBehaviour(HydraulicPressBlockEntity press) {
        super(press);
        this.press = press;
    }

    @Override
    public void start(Mode mode) {
        if (mode != Mode.BELT)
            return; // belt processing only
        if (!press.consumePressFuel())
            return; // lava below 4 buckets: no new stroke
        super.start(mode);
    }
}
