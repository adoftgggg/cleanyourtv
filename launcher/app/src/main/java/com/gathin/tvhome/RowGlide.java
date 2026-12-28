package com.gathin.tvhome;

import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Moves Home's rows up and down. RecyclerView's own smooth scroll covers a fifth of the way in its first frame and starts again from a standstill
 * at every press; this is a critically damped spring instead: it gathers speed, settles without swinging past, and a press during the move
 * bends it towards the new row at the speed it already has.
 */
final class RowGlide {
    /** The rows are nine tenths of the way there after some 220 ms, and never move more than an eighth of the way in one frame. */
    private static final float STIFFNESS = 324f;

    private final RecyclerView grid;
    private final FloatValueHolder place = new FloatValueHolder(0f);
    private final SpringAnimation spring = new SpringAnimation(place);
    private int done;

    RowGlide(RecyclerView grid) {
        this.grid = grid;
        spring.setSpring(new SpringForce().setStiffness(STIFFNESS).setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY));
        spring.setMinimumVisibleChange(0.5f);
        spring.addUpdateListener((animation, value, velocity) -> {
            int step = Math.round(value) - done;
            if (step == 0) return;
            done += step;
            grid.scrollBy(0, step);
        });
    }

    /** Scrolls by {@code dy} pixels from where the rows are now, whatever move is under way. */
    void by(int dy) {
        if (!spring.isRunning()) {
            grid.stopScroll();
            done = 0;
            place.setValue(0f);
        }
        spring.animateToFinalPosition(done + dy);
    }

    /** Leaves the rows where they are: something else is about to place them. */
    void stop() {
        spring.cancel();
    }
}
