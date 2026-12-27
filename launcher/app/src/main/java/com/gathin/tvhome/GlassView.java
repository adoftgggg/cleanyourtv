package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * A translucent glass slab: soft sheen fill, bright top specular, crisp rim and a faint outer glow.
 * One instance floats over the grid and is moved with spring animations between tiles.
 */
public class GlassView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specular = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** A dark line just inside the white rim, so the frame still shows around a white tile (Netflix and the like). */
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF ring = new RectF();
    private final float density;
    private float radius;
    /** Glow colour as 0xRRGGBB: white normally, a festival's accent (diya gold) while a festive skin is on. */
    private int glowRgb = 0xFFFFFF;
    /** Glow strength: the white glow stays faint, a coloured one needs more alpha to read as warm light. */
    private int glowAlpha = 0x30;
    /** glass_style rim or halo: no sheen and no fill, only the crisp rim (and, for halo, a lighter outer glow). */
    private boolean flat;
    private boolean halo;
    /** Rim width in dp. The glow carries the app's colour; the rim stays white for contrast on any artwork. */
    private static final float RIM_DP = 3f;
    /** The dark line's width in dp; it sits on the tile's own edge, the white rim just outside it. */
    private static final float EDGE_DP = 2.5f;

    public GlassView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        radius = 20f * density;
        rim.setStyle(Paint.Style.STROKE);
        // A thick, opaque white rim: the focused tile must read at a glance from the sofa.
        rim.setStrokeWidth(RIM_DP * density);
        rim.setColor(0xFFFFFFFF);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(EDGE_DP * density);
        edge.setColor(0xD9000000);
        glow.setStyle(Paint.Style.STROKE);
        // Cache the slab as a texture. The spring only changes translation, so the GPU can
        // move it without replaying clipPath and the glow on every frame. That path is
        // software-rendered on the MT5895 and is what makes the highlight crawl.
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /** Light appearance: the frame takes the app's colour, as a white one is lost on a pale background. */
    private boolean light;

    void setLight(boolean light) {
        this.light = light;
        // A crisp gap in the background's own shade between the tile and the frame, so the frame stands clear of a tile
        // of its colour (white on white in dark, blue on blue in light).
        edge.setColor(light ? 0xFFFFFFFF : 0xFF0B0E14);
        rim.setColor(light ? 0xFF1B2430 : 0xFFFFFFFF);
        invalidate();
    }

    /** Tints the rim and the outer glow; 0 restores the plain white glass. */
    void setAccent(int argb) {
        if (argb == 0) {
            glowRgb = 0xFFFFFF;
            glowAlpha = 0x50;
        } else {
            glowRgb = argb & 0xFFFFFF;
            glowAlpha = 0x90;
        }
        rim.setColor(light ? argb == 0 ? 0xFF1B2430 : BandTone.frame(argb) : 0xFFFFFFFF);
        invalidate();
    }

    /** One of Config's GLASS_* styles. */
    void setStyle(String style) {
        flat = Config.GLASS_RIM.equals(style) || Config.GLASS_HALO.equals(style);
        halo = Config.GLASS_HALO.equals(style);
        rim.setStrokeWidth(RIM_DP * density);
        invalidate();
    }

    void setRadius(float px) {
        radius = px;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fill.setShader(new LinearGradient(0, 0, 0, h, 0x3DFFFFFF, 0x12FFFFFF, Shader.TileMode.CLAMP));
        specular.setShader(new LinearGradient(0, 0, 0, h * 0.45f, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = 6f * density;   // room for the glow
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);

        // Outer glow: thin rings across the inset, each a little fainter, so it fades out smoothly. Three wide
        // strokes left visible bands once the glow took an app's colour at a stronger alpha. The hardware layer
        // caches the result, so the rings cost one draw, not one per frame of the spring.
        if (!flat || halo) {
            int rings = 12;
            float step = inset / rings;
            int alpha = flat ? glowAlpha / 2 : glowAlpha;
            glow.setStrokeWidth(step + 0.5f);
            for (int i = 0; i < rings; i++) {
                float o = step * (i + 0.5f);
                float t = 1f - (float) i / rings;
                glow.setColor(Math.round(alpha * t) << 24 | glowRgb);
                canvas.drawRoundRect(rect.left - o, rect.top - o, rect.right + o, rect.bottom + o, radius + o, radius + o, glow);
            }
        }
        if (flat) {
            drawFrame(canvas);
            return;
        }

        canvas.drawRoundRect(rect, radius, radius, fill);

        // Sheen across the top 45%: clipRect stays on the GPU (clipPath did not on the MT5895) and
        // the round rect under it keeps the top corners rounded with a flat bottom edge.
        canvas.save();
        canvas.clipRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.45f);
        canvas.drawRoundRect(rect, radius, radius, specular);
        canvas.restore();

        drawFrame(canvas);
    }

    /**
     * The focus frame: a dark line on the tile's edge, then the white rim just outside it. White alone vanished
     * around white tiles, dark alone around dark ones; the pair shows on any tile and any background.
     */
    private void drawFrame(Canvas canvas) {
        float e = EDGE_DP * density / 2f;
        ring.set(rect.left + e, rect.top + e, rect.right - e, rect.bottom - e);
        canvas.drawRoundRect(ring, radius - e, radius - e, edge);
        float r = RIM_DP * density / 2f + 0.5f * density;
        ring.set(rect.left - r, rect.top - r, rect.right + r, rect.bottom + r);
        canvas.drawRoundRect(ring, radius + r, radius + r, rim);
    }
}
