package com.gathin.tvhome;

import android.content.Context;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

/**
 * One line of text that is never cut: given the same thing said at several lengths, longest first, it shows the longest
 * that fits, a little smaller when that is enough. The width it counts on can be capped (setRoom), so the line does not
 * change its words each time a button beside it opens.
 */
public final class FitLine extends TextView {
    /** The smallest size tried before a shorter wording, as a share of the normal one. */
    private static final float SMALLEST = 0.88f;

    private List<String> choices = Collections.emptyList();
    private float fullSize;
    private int room = Integer.MAX_VALUE;
    private int fittedWidth = -1;

    public FitLine(Context context, AttributeSet attrs) {
        super(context, attrs);
        fullSize = getTextSize();
    }

    void setChoices(List<String> longestFirst) {
        if (longestFirst.equals(choices)) return;
        choices = longestFirst;
        fittedWidth = -1;
        requestLayout();
    }

    /** The normal text size, in pixels. */
    void setFullSize(float px) {
        fullSize = px;
        setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        fittedWidth = -1;
        requestLayout();
    }

    /** The width this line may use at most, in pixels, whatever its layout gives it. */
    void setRoom(int px) {
        if (px == room) return;
        room = px;
        fittedWidth = -1;
        requestLayout();
    }

    /** {index, scale in thousandths}: the first wording that fits, at most shrunk to smallest; else the last, shrunk. */
    static int[] choose(float[] widths, float available, float smallest) {
        for (int i = 0; i < widths.length; i++) {
            if (widths[i] <= available) return new int[] {i, 1000};
            if (widths[i] * smallest <= available) return new int[] {i, (int) (available / widths[i] * 1000)};
        }
        int last = widths.length - 1;
        return new int[] {last, last < 0 || widths[last] <= 0 ? 1000 : Math.max(500, (int) (available / widths[last] * 1000))};
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.min(room, MeasureSpec.getSize(widthSpec)) - getPaddingLeft() - getPaddingRight();
        if (!choices.isEmpty() && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && width > 0 && width != fittedWidth) {
            fittedWidth = width;
            TextPaint paint = new TextPaint(getPaint());
            paint.setTextSize(fullSize);
            float[] widths = new float[choices.size()];
            for (int i = 0; i < widths.length; i++) widths[i] = paint.measureText(choices.get(i)) + 2f;
            int[] best = choose(widths, width, SMALLEST);
            setTextSize(TypedValue.COMPLEX_UNIT_PX, (float) Math.floor(fullSize * best[1] / 1000f));
            String text = choices.get(best[0]);
            if (!text.contentEquals(getText())) setText(text);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
